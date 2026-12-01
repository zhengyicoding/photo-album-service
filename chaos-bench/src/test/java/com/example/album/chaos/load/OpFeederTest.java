package com.example.album.chaos.load;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.chaos.scenario.ScenarioCatalog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpFeederTest {

  static final Map<String, Integer> WEIGHTS = new LinkedHashMap<>();

  static {
    WEIGHTS.put("album_get", 60);
    WEIGHTS.put("album_list", 15);
    WEIGHTS.put("album_create", 15);
    WEIGHTS.put("small_upload", 8);
    WEIGHTS.put("large_upload", 2);
  }

  List<String> sequence(long seed, int n, String runTag) {
    OpFeeder f = new OpFeeder(seed, WEIGHTS, List.of(1L, 1001L, 2001L), runTag);
    List<String> out = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      out.add(OpFeeder.fingerprint(f.next()));
    }
    return out;
  }

  @Test
  void sameSeedGivesTheSameSequenceRegardlessOfRun() {
    assertThat(sequence(20261201, 5_000, "a")).isEqualTo(sequence(20261201, 5_000, "b"));
    assertThat(sequence(20261201, 100, "a")).isNotEqualTo(sequence(42, 100, "a"));
  }

  @Test
  void weightsAndSizeRangesAreRespected() {
    OpFeeder f = new OpFeeder(20261201, WEIGHTS, List.of(1L), "t");
    Map<String, Integer> counts = new LinkedHashMap<>();
    for (int i = 0; i < 100_000; i++) {
      Map<String, Object> e = f.next();
      counts.merge((String) e.get("op"), 1, Integer::sum);
      if (e.get("op").equals("small_upload")) {
        assertThat((Long) e.get("size"))
            .isBetween(ScenarioCatalog.SMALL_MIN_BYTES, ScenarioCatalog.SMALL_MAX_BYTES);
      }
      if (e.get("op").equals("large_upload")) {
        assertThat((Long) e.get("size"))
            .isBetween(ScenarioCatalog.LARGE_MIN_BYTES, ScenarioCatalog.LARGE_MAX_BYTES);
      }
    }
    assertThat(counts.get("album_get")).isBetween(59_000, 61_000);
    assertThat(counts.get("large_upload")).isBetween(1_800, 2_200);
  }
}
