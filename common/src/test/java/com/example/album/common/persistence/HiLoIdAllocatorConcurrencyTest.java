package com.example.album.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * M4 acceptance: 64 threads × 10,000 ids across 3 allocator instances sharing one database, no
 * duplicates, every id inside a block that a {@code nextval} returned to the allocator that handed
 * it out. Repeated ({@code -Philo.repetitions=N}, 20 by default). A stress variant uses blocks of
 * 10, so refills and prefetches race all the time.
 */
class HiLoIdAllocatorConcurrencyTest {

  static final int THREADS = 64;
  static final int ALLOCATORS = 3;
  static final AtomicInteger SEQUENCES = new AtomicInteger();

  static PostgreSQLContainer postgres;
  static HikariDataSource dataSource;
  static JdbcTemplate jdbc;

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
    dataSource = new HikariDataSource(config);
    jdbc = new JdbcTemplate(dataSource);
  }

  @AfterAll
  static void stop() {
    dataSource.close();
    postgres.stop();
  }

  @TestFactory
  Stream<DynamicTest> blocksOf1000() {
    int reps = Integer.getInteger("hilo.repetitions", 20);
    return IntStream.rangeClosed(1, reps)
        .mapToObj(
            r ->
                DynamicTest.dynamicTest(
                    "repetition " + r + " of " + reps, () -> run(1000, 10_000)));
  }

  @TestFactory
  Stream<DynamicTest> blocksOf10Stress() {
    int reps = Math.max(1, Integer.getInteger("hilo.repetitions", 20) / 4);
    return IntStream.rangeClosed(1, reps)
        .mapToObj(
            r -> DynamicTest.dynamicTest("repetition " + r + " of " + reps, () -> run(10, 1_000)));
  }

  static void run(int increment, int idsPerThread) throws Exception {
    String seq = "hilo_test_seq_" + SEQUENCES.incrementAndGet();
    jdbc.execute("CREATE SEQUENCE " + seq + " START WITH 1 INCREMENT BY " + increment);

    List<ConcurrentLinkedQueue<Long>> blockStarts = new ArrayList<>();
    List<HiLoIdAllocator> allocators = new ArrayList<>();
    for (int i = 0; i < ALLOCATORS; i++) {
      // Built like forSequence, but records each block start so blocks can be checked too.
      HiLoIdAllocator probe = HiLoIdAllocator.forSequence(jdbc, seq);
      assertThat(probe.blockSize()).isEqualTo(increment);
      probe.close();
      ConcurrentLinkedQueue<Long> starts = new ConcurrentLinkedQueue<>();
      blockStarts.add(starts);
      allocators.add(
          new HiLoIdAllocator(
              seq + "-" + i,
              () -> {
                Long v = jdbc.queryForObject("SELECT nextval(?::regclass)", Long.class, seq);
                starts.add(v);
                return v;
              },
              increment));
    }

    long[][] ids = new long[THREADS][idsPerThread];
    CountDownLatch go = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    try {
      List<Future<?>> done = new ArrayList<>();
      for (int t = 0; t < THREADS; t++) {
        int thread = t;
        HiLoIdAllocator a = allocators.get(t % ALLOCATORS);
        done.add(
            pool.submit(
                () -> {
                  go.await();
                  for (int i = 0; i < idsPerThread; i++) {
                    ids[thread][i] = a.next();
                  }
                  return null;
                }));
      }
      go.countDown();
      for (Future<?> f : done) {
        f.get(2, TimeUnit.MINUTES);
      }
    } finally {
      pool.shutdownNow();
      allocators.forEach(HiLoIdAllocator::close);
    }

    // No duplicates across all threads and allocators.
    long[] all = Arrays.stream(ids).flatMapToLong(Arrays::stream).sorted().toArray();
    assertThat(all).hasSize(THREADS * idsPerThread);
    for (int i = 1; i < all.length; i++) {
      if (all[i] == all[i - 1]) {
        throw new AssertionError("duplicate id " + all[i]);
      }
    }

    // Every id lies in a block reserved by the allocator that handed it out.
    for (int t = 0; t < THREADS; t++) {
      long[] starts =
          blockStarts.get(t % ALLOCATORS).stream().mapToLong(Long::longValue).sorted().toArray();
      for (long id : ids[t]) {
        int k = Arrays.binarySearch(starts, id);
        int block = k >= 0 ? k : -k - 2;
        if (block < 0 || id >= starts[block] + increment) {
          throw new AssertionError(
              "id " + id + " is outside every block of allocator " + (t % ALLOCATORS));
        }
      }
    }
    // Blocks never overlap: the sequence handed each start to one allocator only.
    long[] allStarts =
        blockStarts.stream().flatMap(q -> q.stream()).mapToLong(Long::longValue).sorted().toArray();
    assertThat(Arrays.stream(allStarts).distinct().count()).isEqualTo(allStarts.length);
  }
}
