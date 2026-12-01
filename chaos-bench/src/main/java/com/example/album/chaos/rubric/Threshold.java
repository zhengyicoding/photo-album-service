package com.example.album.chaos.rubric;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One machine-readable threshold block from rubric.yaml (definitions.threshold_format). Exactly one
 * of {@code value} / {@code valueRef} is set; {@code valueRef} names an entry of slos.<target>.
 */
public record Threshold(
    String metric,
    String population,
    List<String> endpoints,
    @Nullable String window,
    @Nullable String statistic,
    @Nullable String filter,
    Op op,
    @Nullable Double value,
    @Nullable String valueRef,
    String unit,
    Map<String, Object> flags) {

  /** Comparison operators. A value exactly at the threshold fails LT and passes LE. */
  public enum Op {
    LT("<"),
    LE("≤"),
    EQ("="),
    GE("≥");

    private final String symbol;

    Op(String symbol) {
      this.symbol = symbol;
    }

    public String symbol() {
      return symbol;
    }

    public boolean test(double measured, double threshold) {
      return switch (this) {
        case LT -> measured < threshold;
        case LE -> measured <= threshold;
        case EQ -> measured == threshold;
        case GE -> measured >= threshold;
      };
    }

    static Op parse(String s) {
      return switch (s) {
        case "lt" -> LT;
        case "le" -> LE;
        case "eq" -> EQ;
        case "ge" -> GE;
        default -> throw new IllegalArgumentException("Unknown op: " + s);
      };
    }
  }

  public boolean flag(String name) {
    return Boolean.TRUE.equals(flags.get(name));
  }
}
