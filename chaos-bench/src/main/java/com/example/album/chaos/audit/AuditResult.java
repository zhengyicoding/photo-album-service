package com.example.album.chaos.audit;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Outcome of one audit. {@code invalid} means the auditor could not complete (e.g. couldn't reach
 * the DB); the run is then INVALID and is never counted as a pass.
 */
public record AuditResult(boolean invalid, @Nullable String invalidReason, List<Check> checks) {

  /** One rubric audit check. */
  public record Check(String id, boolean passed, String detail) {}

  public boolean passed() {
    return !invalid && checks.stream().allMatch(Check::passed);
  }

  public static AuditResult invalid(String reason) {
    return new AuditResult(true, reason, List.of());
  }
}
