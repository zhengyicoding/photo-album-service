package com.example.album.common.persistence;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;

/**
 * Micro-batches single-row INSERTs from many request threads into one {@code
 * JdbcTemplate.batchUpdate} (SPEC §4.3, {@code insert.batching=on}). With pgjdbc's {@code
 * reWriteBatchedInserts=true} a batch goes to Postgres as multi-row INSERTs in one round trip.
 *
 * <ul>
 *   <li>A batch is flushed at {@link Settings#maxBatch} rows or {@link Settings#maxDelay} after its
 *       first row was queued, whichever comes first.
 *   <li>{@link #insert} blocks until the row's batch has <b>committed</b>, so a 201 still means the
 *       row is durable. It waits at most {@link Settings#waitTimeout}; after that the outcome is
 *       unknown (the batch may still commit), exactly as for a socket timeout on a direct INSERT.
 *   <li>A batch is atomic without an explicit transaction: in autocommit mode pgjdbc sends the
 *       whole batch (even when rewritten into several multi-row statements) before one Sync, so
 *       Postgres runs it as one implicit transaction, with no BEGIN/COMMIT round trips ({@code
 *       BatchingInserterTest.anAutocommitBatchIsAtomicAcrossRewrittenStatements}). If it fails with
 *       a {@link DataIntegrityViolationException}, each of its rows is retried on its own, so one
 *       bad row (e.g. a photo for a deleted album) fails only its own request. Any other failure
 *       (connection, timeout) fails every row in the batch and is not retried, so an outage doesn't
 *       multiply the load.
 *   <li>At most {@link Settings#maxInFlight} batches run at once, each holding one pooled
 *       connection. While all are busy, rows wait in a bounded queue; when it is full, {@link
 *       #insert} fails at once with {@link TransientDataAccessResourceException}.
 * </ul>
 *
 * <p>The SQL must be a single-row {@code INSERT ... VALUES (?, ...)} without {@code RETURNING}:
 * batches return no rows, so callers must know every value (including the id) up front.
 *
 * @param <T> one row
 */
public final class BatchingInserter<T> implements AutoCloseable {

  /**
   * Batching limits.
   *
   * @param maxBatch flush when this many rows are queued
   * @param maxDelay flush this long after the batch's first row was queued, even if not full
   * @param queueCapacity rows that may wait for a free batch slot before {@link #insert} rejects
   * @param maxInFlight batches (and so pooled connections) in flight at once
   * @param waitTimeout how long {@link #insert} waits for its batch to commit
   */
  public record Settings(
      int maxBatch, Duration maxDelay, int queueCapacity, int maxInFlight, Duration waitTimeout) {

    public Settings {
      if (maxBatch < 1 || queueCapacity < 1 || maxInFlight < 1) {
        throw new IllegalArgumentException("maxBatch, queueCapacity and maxInFlight must be >= 1");
      }
      if (maxDelay.isNegative() || waitTimeout.isNegative() || waitTimeout.isZero()) {
        throw new IllegalArgumentException("maxDelay must be >= 0 and waitTimeout > 0");
      }
    }
  }

  /** Observes batches, e.g. for metrics. Called on inserter threads; must not block. */
  public interface Listener {
    /** A batch of {@code rows} rows is about to be written. */
    default void batch(int rows) {}

    /** A batch failed on an integrity error and its {@code rows} rows are retried one by one. */
    default void fallback(int rows) {}

    /** A row was rejected because the queue was full or the inserter closed. */
    default void rejected() {}
  }

  private record Pending<T>(T row, CompletableFuture<Void> done) {}

  private final String name;
  private final JdbcTemplate jdbc;
  private final String sql;
  private final ParameterizedPreparedStatementSetter<T> setter;
  private final Settings settings;
  private final Listener listener;

  private final BlockingQueue<Pending<T>> queue;
  private final Semaphore slots;
  private final ExecutorService writers;
  private final Thread flusher;
  // Read lock: submit (many at once). Write lock: close. No row is queued after close starts.
  private final ReadWriteLock closing = new ReentrantReadWriteLock();
  private volatile boolean closed;

  public BatchingInserter(
      String name,
      JdbcTemplate jdbc,
      String sql,
      ParameterizedPreparedStatementSetter<T> setter,
      Settings settings,
      Listener listener) {
    this.name = name;
    this.jdbc = jdbc;
    this.sql = sql;
    this.setter = setter;
    this.settings = settings;
    this.listener = listener;
    this.queue = new ArrayBlockingQueue<>(settings.queueCapacity());
    this.slots = new Semaphore(settings.maxInFlight());
    this.writers =
        Executors.newFixedThreadPool(
            settings.maxInFlight(),
            Thread.ofPlatform().daemon().name("batch-" + name + "-writer-", 0).factory());
    this.flusher =
        Thread.ofPlatform().daemon().name("batch-" + name + "-flusher").unstarted(this::flushLoop);
    this.flusher.start();
  }

  /**
   * Inserts {@code row} as part of a batch and returns once that batch has committed.
   *
   * @throws TransientDataAccessResourceException if the queue is full or the inserter is closed
   * @throws QueryTimeoutException if the batch did not finish within the wait timeout (the row may
   *     still be committed later)
   * @throws org.springframework.dao.DataAccessException whatever the row's INSERT failed with
   */
  public void insert(T row) {
    CompletableFuture<Void> done = submit(row);
    try {
      done.get(settings.waitTimeout().toNanos(), TimeUnit.NANOSECONDS);
    } catch (ExecutionException e) {
      if (e.getCause() instanceof RuntimeException r) {
        throw r;
      }
      throw new IllegalStateException("Batched insert failed", e.getCause());
    } catch (TimeoutException e) {
      throw new QueryTimeoutException(
          "Batched insert into " + name + " not committed within " + settings.waitTimeout(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new TransientDataAccessResourceException("Interrupted waiting for a batched insert", e);
    }
  }

  /** Queues {@code row}; the future completes when its batch has committed (or failed). */
  public CompletableFuture<Void> submit(T row) {
    Pending<T> pending = new Pending<>(row, new CompletableFuture<>());
    closing.readLock().lock();
    try {
      if (closed) {
        listener.rejected();
        throw new TransientDataAccessResourceException("Batching inserter " + name + " is closed");
      }
      if (!queue.offer(pending)) {
        listener.rejected();
        throw new TransientDataAccessResourceException(
            "Batch queue for " + name + " is full (" + settings.queueCapacity() + " rows)");
      }
    } finally {
      closing.readLock().unlock();
    }
    return pending.done();
  }

  private void flushLoop() {
    while (!Thread.currentThread().isInterrupted()) {
      try {
        // Take a slot first: while every slot is busy, rows pile up in the queue and the next
        // batch picks up as many as fit.
        slots.acquire();
        Pending<T> first = queue.poll(100, TimeUnit.MILLISECONDS);
        if (first == null) {
          slots.release();
          if (closed && queue.isEmpty()) {
            return;
          }
          continue;
        }
        List<Pending<T>> batch = collect(first);
        try {
          writers.execute(
              () -> {
                try {
                  write(batch);
                } finally {
                  slots.release();
                }
              });
        } catch (RuntimeException e) { // RejectedExecutionException after an abrupt shutdown
          slots.release();
          batch.forEach(p -> p.done().completeExceptionally(e));
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return;
      }
    }
  }

  /** The batch starting at {@code first}; on interrupt, what was collected so far. */
  private List<Pending<T>> collect(Pending<T> first) {
    List<Pending<T>> batch = new ArrayList<>(settings.maxBatch());
    batch.add(first);
    queue.drainTo(batch, settings.maxBatch() - 1);
    long deadline = System.nanoTime() + settings.maxDelay().toNanos();
    while (batch.size() < settings.maxBatch()) {
      long left = deadline - System.nanoTime();
      if (left <= 0) {
        break;
      }
      Pending<T> next;
      try {
        next = queue.poll(left, TimeUnit.NANOSECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt(); // the loop exits after handing this batch off
        break;
      }
      if (next == null) {
        break;
      }
      batch.add(next);
      queue.drainTo(batch, settings.maxBatch() - batch.size());
    }
    return batch;
  }

  private void write(List<Pending<T>> batch) {
    listener.batch(batch.size());
    List<T> rows = batch.stream().map(Pending::row).toList();
    try {
      jdbc.batchUpdate(sql, rows, rows.size(), setter);
      batch.forEach(p -> p.done().complete(null));
    } catch (DataIntegrityViolationException e) {
      if (batch.size() == 1) {
        batch.getFirst().done().completeExceptionally(e);
        return;
      }
      listener.fallback(batch.size());
      for (Pending<T> p : batch) {
        writeOne(p);
      }
    } catch (Throwable e) {
      batch.forEach(p -> p.done().completeExceptionally(e));
      // The rows queued behind this batch would most likely hit the same failure (DB down, pool
      // timeout), each after another wait: fail them now so their requests get a fast 503.
      List<Pending<T>> queued = new ArrayList<>();
      queue.drainTo(queued);
      queued.forEach(p -> p.done().completeExceptionally(e));
    }
  }

  private void writeOne(Pending<T> p) {
    try {
      jdbc.update(sql, ps -> setter.setValues(ps, p.row()));
      p.done().complete(null);
    } catch (Throwable e) {
      p.done().completeExceptionally(e);
    }
  }

  /**
   * Stops accepting rows, writes every queued row, and waits (bounded by the wait timeout) for the
   * batches in flight. Rows still unwritten after that fail.
   */
  @Override
  public void close() {
    closing.writeLock().lock();
    try {
      closed = true;
    } finally {
      closing.writeLock().unlock();
    }
    long timeoutNanos = settings.waitTimeout().toNanos();
    try {
      flusher.join(Duration.ofNanos(timeoutNanos));
      writers.shutdown();
      if (!writers.awaitTermination(timeoutNanos, TimeUnit.NANOSECONDS)) {
        writers.shutdownNow();
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      writers.shutdownNow();
    }
    flusher.interrupt();
    List<Pending<T>> left = new ArrayList<>();
    queue.drainTo(left);
    left.forEach(
        p ->
            p.done()
                .completeExceptionally(
                    new TransientDataAccessResourceException(
                        "Batching inserter " + name + " closed before the row was written")));
  }
}
