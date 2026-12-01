package com.example.album.chaos.log;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Append-only NDJSON file written by one background thread, so request threads only enqueue. {@link
 * #close()} drains the queue and flushes.
 */
public final class NdjsonLog implements AutoCloseable {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Object EOF = new Object();

  private final LinkedBlockingQueue<Object> queue = new LinkedBlockingQueue<>();
  private final Thread writer;
  private volatile @org.jspecify.annotations.Nullable IOException failure;

  public NdjsonLog(Path file) {
    try {
      Files.createDirectories(file.getParent());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    this.writer = Thread.ofPlatform().name("ndjson-writer").start(() -> drain(file));
  }

  private void drain(Path file) {
    try (BufferedWriter out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
      while (true) {
        Object row = queue.take();
        if (row == EOF) {
          return;
        }
        out.write(JSON.writeValueAsString(row));
        out.write('\n');
      }
    } catch (IOException e) {
      failure = e;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  public void write(Object row) {
    queue.add(row);
  }

  @Override
  public void close() {
    queue.add(EOF);
    try {
      writer.join();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    if (failure != null) {
      throw new UncheckedIOException(failure);
    }
  }

  /** Reads every row of a file written with one row type. */
  public static <T> List<T> read(Path file, Class<T> type) {
    List<T> rows = new ArrayList<>();
    if (!Files.exists(file)) {
      return rows;
    }
    try {
      for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
        if (!line.isBlank()) {
          rows.add(JSON.readValue(line, type));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return rows;
  }

  public static ObjectMapper json() {
    return JSON;
  }
}
