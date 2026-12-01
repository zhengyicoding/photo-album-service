package com.example.album.chaos.score;

import com.example.album.chaos.audit.AuditResult;
import com.example.album.chaos.health.HealthProbe;
import com.example.album.chaos.log.RequestRecord;
import com.example.album.chaos.log.SlowClientRecord;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Everything one scenario run produced, as the scorer sees it.
 *
 * @param events timeline events by name (Event.*), epoch ms
 * @param steps T1 only: each step's offered rate and scored window
 * @param scoredWindow L1 only: [from, to) of the scored window
 * @param containerExits F7 only: api container exits/restarts observed (ContainerWatch)
 * @param notRun true if the pre-scenario health probe failed and the scenario never ran
 * @param quiesce run isolation after the run (null if not measured)
 * @param notes harness events worth reporting (e.g. a stack reset before the run)
 */
public record RunData(
    String scenario,
    List<RequestRecord> rows,
    List<SlowClientRecord> slowClients,
    Map<String, Long> events,
    List<Step> steps,
    @Nullable Window scoredWindow,
    int containerExits,
    @Nullable AuditResult audit,
    HealthProbe.@Nullable Result healthBefore,
    HealthProbe.@Nullable Result healthAfter,
    boolean notRun,
    com.example.album.chaos.quiesce.Quiescer.@Nullable Result quiesce,
    List<String> notes) {

  /** Same run with a note added. */
  public RunData withNote(String note) {
    List<String> n = new java.util.ArrayList<>(notes);
    n.add(note);
    return new RunData(
        scenario,
        rows,
        slowClients,
        events,
        steps,
        scoredWindow,
        containerExits,
        audit,
        healthBefore,
        healthAfter,
        notRun,
        quiesce,
        List.copyOf(n));
  }

  /** [fromMs, toMs). */
  public record Window(long fromMs, long toMs) {}

  /** A T1 step. */
  public record Step(double rps, long scoredFromMs, long scoredToMs) {}

  public long event(String name) {
    Long t = events.get(name);
    if (t == null) {
      throw new IllegalStateException("Run has no event " + name);
    }
    return t;
  }
}
