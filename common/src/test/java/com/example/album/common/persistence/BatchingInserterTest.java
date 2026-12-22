package com.example.album.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * {@link BatchingInserter} against a real Postgres with {@code reWriteBatchedInserts=true}: flush
 * at the size and time limits, per-row outcomes after an integrity error, no retry after other
 * errors, bounded queue, drain on close, and many concurrent submitters.
 */
class BatchingInserterTest {

  static final String FK = "child_parent_id_fkey";
  static final String SQL = "INSERT INTO child (id, parent_id) VALUES (?, ?)";

  record Child(long id, long parentId) {}

  static final ParameterizedPreparedStatementSetter<Child> BINDER =
      (ps, c) -> {
        ps.setLong(1, c.id());
        ps.setLong(2, c.parentId());
      };

  static PostgreSQLContainer postgres;
  static HikariDataSource dataSource;
  static JdbcTemplate jdbc;
  static final AtomicLong IDS = new AtomicLong();

  /** Records what the inserter reports. */
  static final class Recorder implements BatchingInserter.Listener {
    final ConcurrentLinkedQueue<Integer> batches = new ConcurrentLinkedQueue<>();
    final AtomicInteger fallbackRows = new AtomicInteger();
    final AtomicInteger rejected = new AtomicInteger();

    @Override
    public void batch(int rows) {
      batches.add(rows);
    }

    @Override
    public void fallback(int rows) {
      fallbackRows.addAndGet(rows);
    }

    @Override
    public void rejected() {
      rejected.incrementAndGet();
    }
  }

  Recorder recorder;

  @BeforeAll
  @SuppressWarnings("resource") // closed in afterAll
  static void start() {
    postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16.16"));
    postgres.start();
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(postgres.getJdbcUrl());
    config.setUsername(postgres.getUsername());
    config.setPassword(postgres.getPassword());
    config.setMaximumPoolSize(10);
    config.addDataSourceProperty("reWriteBatchedInserts", "true");
    dataSource = new HikariDataSource(config);
    jdbc = new JdbcTemplate(dataSource);
    jdbc.execute("CREATE TABLE parent (id bigint PRIMARY KEY)");
    jdbc.execute(
        "CREATE TABLE child (id bigint PRIMARY KEY, parent_id bigint NOT NULL REFERENCES parent)");
    jdbc.update("INSERT INTO parent VALUES (1)");
  }

  @AfterAll
  static void stop() {
    dataSource.close();
    postgres.stop();
  }

  @BeforeEach
  void reset() {
    recorder = new Recorder();
  }

  BatchingInserter<Child> inserter(
      int maxBatch, Duration maxDelay, int queueCapacity, int maxInFlight) {
    return inserter(SQL, BINDER, maxBatch, maxDelay, queueCapacity, maxInFlight);
  }

  BatchingInserter<Child> inserter(
      String sql,
      ParameterizedPreparedStatementSetter<Child> binder,
      int maxBatch,
      Duration maxDelay,
      int queueCapacity,
      int maxInFlight) {
    return new BatchingInserter<>(
        "child",
        jdbc,
        sql,
        binder,
        new BatchingInserter.Settings(
            maxBatch, maxDelay, queueCapacity, maxInFlight, Duration.ofSeconds(10)),
        recorder);
  }

  static Child child() {
    return new Child(IDS.incrementAndGet(), 1);
  }

  static boolean exists(long id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM child WHERE id = ?)", Boolean.class, id));
  }

  static Throwable failure(CompletableFuture<Void> f) {
    try {
      f.get(10, TimeUnit.SECONDS);
    } catch (ExecutionException e) {
      return e.getCause();
    } catch (Exception e) {
      throw new AssertionError(e);
    }
    throw new AssertionError("expected the row to fail");
  }

  @Test
  void flushesAtMaxBatchWithoutWaitingForTheDelay() throws Exception {
    try (var batching = inserter(50, Duration.ofSeconds(5), 1000, 1)) {
      List<Child> rows = new ArrayList<>();
      List<CompletableFuture<Void>> done = new ArrayList<>();
      long start = System.nanoTime();
      for (int i = 0; i < 50; i++) {
        Child c = child();
        rows.add(c);
        done.add(batching.submit(c));
      }
      CompletableFuture.allOf(done.toArray(CompletableFuture[]::new)).get(10, TimeUnit.SECONDS);
      // Well under the 5 s delay: the batch went out when it reached 50 rows.
      assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(3));
      assertThat(recorder.batches).containsExactly(50);
      assertThat(rows).allMatch(c -> exists(c.id()));
    }
  }

  @Test
  void aLoneRowFlushesAfterTheDelayAndIsCommittedWhenInsertReturns() {
    try (var batching = inserter(50, Duration.ofMillis(5), 1000, 1)) {
      Child c = child();
      long start = System.nanoTime();
      batching.insert(c);
      Duration took = Duration.ofNanos(System.nanoTime() - start);
      assertThat(exists(c.id())).isTrue();
      assertThat(took)
          .isGreaterThanOrEqualTo(Duration.ofMillis(5))
          .isLessThan(Duration.ofSeconds(1));
      assertThat(recorder.batches).containsExactly(1);
    }
  }

  @Test
  void anIntegrityErrorFailsOnlyItsOwnRow() {
    try (var batching = inserter(10, Duration.ofSeconds(5), 1000, 1)) {
      List<Child> rows = new ArrayList<>();
      List<CompletableFuture<Void>> done = new ArrayList<>();
      for (int i = 0; i < 10; i++) {
        Child c = i == 4 ? new Child(IDS.incrementAndGet(), 999) : child();
        rows.add(c);
        done.add(batching.submit(c));
      }
      Throwable bad = failure(done.get(4));
      assertThat(bad).isInstanceOf(DataIntegrityViolationException.class);
      assertThat(ConstraintViolations.isForeignKeyViolation(bad, FK)).isTrue();
      for (int i = 0; i < 10; i++) {
        if (i != 4) {
          assertThat(done.get(i)).succeedsWithin(Duration.ofSeconds(10));
          assertThat(exists(rows.get(i).id())).isTrue();
        }
      }
      assertThat(exists(rows.get(4).id())).isFalse();
      assertThat(recorder.batches).containsExactly(10);
      assertThat(recorder.fallbackRows).hasValue(10);
    }
  }

  @Test
  void aBatchOfOneReportsTheForeignKeyThroughTheBatchException() {
    try (var batching = inserter(50, Duration.ZERO, 1000, 1)) {
      Child orphan = new Child(IDS.incrementAndGet(), 999);
      assertThatThrownBy(() -> batching.insert(orphan))
          .isInstanceOf(DataIntegrityViolationException.class)
          .satisfies(e -> assertThat(ConstraintViolations.isForeignKeyViolation(e, FK)).isTrue());
      assertThat(recorder.fallbackRows).hasValue(0);
    }
  }

  @Test
  void otherErrorsFailTheWholeBatchWithoutRetrying() {
    try (var batching =
        inserter(
            "INSERT INTO no_such_table (id, parent_id) VALUES (?, ?)",
            BINDER,
            5,
            Duration.ofSeconds(5),
            1000,
            1)) {
      List<CompletableFuture<Void>> done = new ArrayList<>();
      for (int i = 0; i < 5; i++) {
        done.add(batching.submit(child()));
      }
      for (CompletableFuture<Void> f : done) {
        assertThat(failure(f)).isInstanceOf(BadSqlGrammarException.class);
      }
      assertThat(recorder.batches).containsExactly(5);
      assertThat(recorder.fallbackRows).hasValue(0);
    }
  }

  @Test
  void aFullQueueRejectsAtOnce() throws Exception {
    CountDownLatch writing = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ParameterizedPreparedStatementSetter<Child> blocking =
        (ps, c) -> {
          if (c.parentId() == 1 && writing.getCount() == 1) {
            writing.countDown();
            try {
              release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
          }
          BINDER.setValues(ps, c);
        };
    try (var batching = inserter(SQL, blocking, 1, Duration.ZERO, 2, 1)) {
      CompletableFuture<Void> first = batching.submit(child());
      assertThat(writing.await(10, TimeUnit.SECONDS)).isTrue(); // the only slot is busy
      CompletableFuture<Void> second = batching.submit(child());
      CompletableFuture<Void> third = batching.submit(child());
      assertThatThrownBy(() -> batching.submit(child()))
          .isInstanceOf(TransientDataAccessResourceException.class)
          .hasMessageContaining("full");
      assertThat(recorder.rejected).hasValue(1);
      release.countDown();
      CompletableFuture.allOf(first, second, third).get(10, TimeUnit.SECONDS);
    }
  }

  @Test
  void closeWritesQueuedRowsAndThenRejects() {
    var batching = inserter(50, Duration.ofMillis(500), 1000, 1);
    List<Child> rows = List.of(child(), child(), child());
    List<CompletableFuture<Void>> done = rows.stream().map(batching::submit).toList();
    batching.close();
    assertThat(done).allSatisfy(f -> assertThat(f).isCompleted().isNotCompletedExceptionally());
    assertThat(rows).allMatch(c -> exists(c.id()));
    assertThatThrownBy(() -> batching.submit(child()))
        .isInstanceOf(TransientDataAccessResourceException.class)
        .hasMessageContaining("closed");
  }

  @Test
  void manyConcurrentSubmittersLoseAndDuplicateNothing() throws Exception {
    int threads = 64;
    int perThread = 200;
    long before = jdbc.queryForObject("SELECT count(*) FROM child", Long.class);
    try (var batching = inserter(50, Duration.ofMillis(5), 1000, 2)) {
      ExecutorService pool = Executors.newFixedThreadPool(threads);
      CountDownLatch go = new CountDownLatch(1);
      List<Future<?>> workers = new ArrayList<>();
      for (int t = 0; t < threads; t++) {
        workers.add(
            pool.submit(
                () -> {
                  go.await();
                  for (int i = 0; i < perThread; i++) {
                    batching.insert(child());
                  }
                  return null;
                }));
      }
      go.countDown();
      for (Future<?> w : workers) {
        w.get(60, TimeUnit.SECONDS);
      }
      pool.shutdown();
    }
    long after = jdbc.queryForObject("SELECT count(*) FROM child", Long.class);
    assertThat(after - before).isEqualTo((long) threads * perThread);
    assertThat(recorder.batches.stream().mapToInt(Integer::intValue).sum())
        .isEqualTo(threads * perThread);
    assertThat(recorder.batches).allMatch(n -> n >= 1 && n <= 50);
    // 64 threads, each waiting for its own row: batches carry more than one row on average.
    assertThat(recorder.batches.size()).isLessThan(threads * perThread / 2);
    assertThat(recorder.rejected).hasValue(0);
  }

  /**
   * The inserter relies on this: in autocommit mode pgjdbc sends a whole batch, even one rewritten
   * into several multi-row statements (50 rows = 32 + 16 + 2), before a single Sync, so Postgres
   * runs it as one implicit transaction. A failure in the last statement leaves no row from the
   * earlier ones, with no BEGIN/COMMIT round trips.
   */
  @Test
  void anAutocommitBatchIsAtomicAcrossRewrittenStatements() {
    List<Child> rows = new ArrayList<>();
    for (int i = 0; i < 49; i++) {
      rows.add(child());
    }
    rows.add(new Child(IDS.incrementAndGet(), 999)); // row 50: in the last (2-row) statement
    assertThatThrownBy(() -> jdbc.batchUpdate(SQL, rows, rows.size(), BINDER))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(rows).noneMatch(c -> exists(c.id()));
  }

  @Test
  void aFailedBatchAlsoFailsTheRowsQueuedBehindIt() throws Exception {
    CountDownLatch writing = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ParameterizedPreparedStatementSetter<Child> blockingThenBroken =
        (ps, c) -> {
          if (writing.getCount() == 1) {
            writing.countDown();
            try {
              release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
          }
          BINDER.setValues(ps, c);
        };
    try (var batching =
        inserter(
            "INSERT INTO no_such_table (id, parent_id) VALUES (?, ?)",
            blockingThenBroken,
            1,
            Duration.ZERO,
            100,
            1)) {
      CompletableFuture<Void> first = batching.submit(child());
      assertThat(writing.await(10, TimeUnit.SECONDS)).isTrue();
      List<CompletableFuture<Void>> queued = new ArrayList<>();
      for (int i = 0; i < 5; i++) {
        queued.add(batching.submit(child()));
      }
      release.countDown();
      assertThat(failure(first)).isInstanceOf(BadSqlGrammarException.class);
      for (CompletableFuture<Void> f : queued) {
        assertThat(failure(f)).isInstanceOf(BadSqlGrammarException.class);
      }
      // Only the first batch reached the database; the queued rows failed with its error.
      assertThat(recorder.batches).containsExactly(1);
    }
  }
}
