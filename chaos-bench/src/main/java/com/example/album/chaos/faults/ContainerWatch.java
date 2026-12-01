package com.example.album.chaos.faults;

import com.example.album.chaos.infra.Compose;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F7 no_crash: snapshots each api container's state and start time; a container that stopped
 * running or was (re)started between two snapshots counts as an exit/restart.
 */
public final class ContainerWatch {

  private final Compose compose;
  private final List<String> services;

  public ContainerWatch(Compose compose, List<String> services) {
    this.compose = compose;
    this.services = List.copyOf(services);
  }

  public Map<String, String> snapshot() {
    Map<String, String> state = new LinkedHashMap<>();
    for (String s : services) {
      String id = compose.run(Duration.ofSeconds(10), "ps", "-q", s).output().trim();
      if (id.isEmpty()) {
        state.put(s, "missing");
        continue;
      }
      Compose.Result r =
          Compose.exec(
              compose.repoRoot(),
              Duration.ofSeconds(10),
              List.of("docker", "inspect", "-f", "{{.State.Status}} {{.State.StartedAt}}", id));
      state.put(s, r.output().trim());
    }
    return state;
  }

  /** Number of services whose state differs or that are not running in {@code after}. */
  public static int exits(Map<String, String> before, Map<String, String> after) {
    int n = 0;
    for (Map.Entry<String, String> e : before.entrySet()) {
      String a = after.getOrDefault(e.getKey(), "missing");
      if (!a.equals(e.getValue()) || !a.startsWith("running")) {
        n++;
      }
    }
    return n;
  }
}
