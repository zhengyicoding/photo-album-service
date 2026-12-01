package com.example.album.chaos.load;

import com.example.album.chaos.scenario.ScenarioCatalog;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Deterministic sequence of standard-mix operations (SPEC §6.1): op drawn by weight, target album
 * uniform over the seeded albums, list page uniform over 0..9, upload size uniform over its range.
 * The same seed, weights and albums always yield the same sequence. Gatling pulls from it in user
 * arrival order.
 */
public final class OpFeeder implements Iterator<Map<String, Object>> {

  private static final AtomicLong RID = new AtomicLong();

  private final SplittableRandom random;
  private final Op[] ops;
  private final int[] cumulative;
  private final int totalWeight;
  private final List<Long> albums;
  private final String runTag;

  public OpFeeder(long seed, Map<String, Integer> weights, List<Long> albums, String runTag) {
    if (albums.isEmpty()) {
      throw new IllegalArgumentException("No seeded albums");
    }
    this.random = new SplittableRandom(seed);
    this.ops = new Op[weights.size()];
    this.cumulative = new int[weights.size()];
    int i = 0;
    int sum = 0;
    for (Map.Entry<String, Integer> e : weights.entrySet()) {
      ops[i] = Op.of(e.getKey());
      sum += e.getValue();
      cumulative[i++] = sum;
    }
    this.totalWeight = sum;
    this.albums = List.copyOf(albums);
    this.runTag = runTag;
  }

  @Override
  public boolean hasNext() {
    return true;
  }

  @Override
  public synchronized Map<String, Object> next() {
    int draw = random.nextInt(totalWeight);
    Op op = ops[0];
    for (int i = 0; i < cumulative.length; i++) {
      if (draw < cumulative[i]) {
        op = ops[i];
        break;
      }
    }
    Map<String, Object> m = new HashMap<>();
    long seq = RID.incrementAndGet();
    m.put("op", op.key());
    m.put("rid", runTag + "-" + seq);
    m.put("albumId", albums.get(random.nextInt(albums.size())));
    m.put("page", random.nextInt(10));
    switch (op) {
      case SMALL_UPLOAD ->
          m.put(
              "size",
              random.nextLong(
                  ScenarioCatalog.SMALL_MIN_BYTES, ScenarioCatalog.SMALL_MAX_BYTES + 1));
      case LARGE_UPLOAD ->
          m.put(
              "size",
              random.nextLong(
                  ScenarioCatalog.LARGE_MIN_BYTES, ScenarioCatalog.LARGE_MAX_BYTES + 1));
      case ALBUM_CREATE ->
          m.put(
              "body",
              "{\"title\":\"chaos "
                  + seq
                  + "\",\"artist\":\"bench\",\"year\":"
                  + (1900 + random.nextInt(120))
                  + ",\"description\":\"seeded op "
                  + seq
                  + "\"}");
      default -> {}
    }
    return m;
  }

  /** The op sequence only (for determinism tests): op key and size, no run-specific ids. */
  public static String fingerprint(Map<String, Object> entry) {
    return entry.get("op") + ":" + entry.getOrDefault("size", "") + ":" + entry.get("albumId");
  }
}
