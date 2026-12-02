package com.example.album.common.persistence;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Hi-lo id allocator (SPEC §4.3). One {@code nextval} on a sequence that increments by the block
 * size reserves the block {@code [v, v + blockSize)} for this instance alone, so any number of
 * instances (api replicas) sharing the sequence never hand out the same id. Ids within a block come
 * from an {@link AtomicLong}; a lock guards switching blocks; when 10% of the current block
 * remains, the next block is fetched asynchronously so the hot path rarely waits on the database.
 *
 * <p>Ids are unique, not contiguous: a block that is prefetched and then abandoned (a failed
 * prefetch, a restart) leaves a gap. The first id is fetched lazily on the first {@link #next()}.
 */
public final class HiLoIdAllocator implements AutoCloseable {

  /** A block {@code [start, end)}; {@code next} is the next id to hand out (may overshoot end). */
  private static final class Block {
    final long end;
    final AtomicLong next;

    Block(long start, long end) {
      this.end = end;
      this.next = new AtomicLong(start);
    }
  }

  private final LongSupplier nextBlockStart;
  private final long blockSize;
  private final long prefetchWhenRemaining;
  private final ExecutorService prefetcher;
  private final ReentrantLock lock = new ReentrantLock();

  private volatile Block current = new Block(0, 0); // empty: the first next() fetches a block

  /** Guarded by {@link #lock}. */
  private @Nullable CompletableFuture<Block> prefetched;

  /**
   * @param nextBlockStart returns the first id of a newly reserved block ({@code nextval})
   * @param blockSize the sequence's increment
   */
  public HiLoIdAllocator(String name, LongSupplier nextBlockStart, long blockSize) {
    if (blockSize < 1) {
      throw new IllegalArgumentException("blockSize must be positive: " + blockSize);
    }
    this.nextBlockStart = nextBlockStart;
    this.blockSize = blockSize;
    this.prefetchWhenRemaining = Math.max(1, (long) Math.ceil(blockSize * 0.10));
    this.prefetcher =
        Executors.newSingleThreadExecutor(
            r -> {
              Thread t = new Thread(r, "hilo-prefetch-" + name);
              t.setDaemon(true);
              return t;
            });
  }

  /**
   * An allocator on a Postgres sequence. The block size is the sequence's {@code increment_by},
   * read once, so ids can never run into the next block whatever the sequence is configured to.
   */
  public static HiLoIdAllocator forSequence(JdbcTemplate jdbc, String sequence) {
    Long increment =
        jdbc.queryForObject(
            "SELECT increment_by FROM pg_sequences WHERE schemaname = current_schema()"
                + " AND sequencename = ?",
            Long.class,
            sequence);
    if (increment == null) {
      throw new IllegalStateException("No sequence " + sequence);
    }
    return new HiLoIdAllocator(
        sequence,
        () -> {
          Long v = jdbc.queryForObject("SELECT nextval(?::regclass)", Long.class, sequence);
          if (v == null) {
            throw new IllegalStateException("nextval returned null for " + sequence);
          }
          return v;
        },
        increment);
  }

  public long blockSize() {
    return blockSize;
  }

  /**
   * The next id. Takes a value from the current block without locking; only a thread that finds the
   * block exhausted takes the lock to switch to the next one.
   *
   * @throws org.springframework.dao.DataAccessException if a block is needed and the database can't
   *     provide one; the allocator stays usable and retries on the next call
   */
  public long next() {
    while (true) {
      Block b = current;
      long id = b.next.getAndIncrement();
      if (id < b.end) {
        if (b.end - 1 - id == prefetchWhenRemaining) { // ids left after this one
          startPrefetch(); // exactly one caller per block gets this id
        }
        return id;
      }
      switchBlock(b);
    }
  }

  private void startPrefetch() {
    lock.lock();
    try {
      if (prefetched == null) {
        prefetched = CompletableFuture.supplyAsync(this::fetchBlock, prefetcher);
      }
    } finally {
      lock.unlock();
    }
  }

  /** Replaces {@code exhausted} with the next block, unless another thread already did. */
  private void switchBlock(Block exhausted) {
    lock.lock();
    try {
      if (current != exhausted) {
        return; // someone else switched while we waited
      }
      Block next = null;
      CompletableFuture<Block> f = prefetched;
      prefetched = null;
      if (f != null) {
        try {
          next = f.join();
        } catch (CompletionException e) {
          next = null; // the prefetch failed; fetch synchronously below
        }
      }
      if (next == null) {
        next = fetchBlock(); // throws if the DB is unavailable; current stays exhausted
      }
      current = next;
    } finally {
      lock.unlock();
    }
  }

  private Block fetchBlock() {
    long start = nextBlockStart.getAsLong();
    return new Block(start, start + blockSize);
  }

  @Override
  public void close() {
    prefetcher.shutdownNow();
  }
}
