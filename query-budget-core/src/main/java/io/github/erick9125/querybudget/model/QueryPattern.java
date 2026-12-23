package io.github.erick9125.querybudget.model;

import java.time.Duration;
import java.util.Objects;

public record QueryPattern(
    String fingerprint,
    String normalizedSql,
    long executions,
    long uniqueParameterSets,
    Duration totalDuration,
    Duration maxDuration) {

  public QueryPattern {
    Objects.requireNonNull(fingerprint, "fingerprint");
    Objects.requireNonNull(normalizedSql, "normalizedSql");
    Objects.requireNonNull(totalDuration, "totalDuration");
    Objects.requireNonNull(maxDuration, "maxDuration");
    if (executions < 0) {
      throw new IllegalArgumentException("executions must not be negative");
    }
    if (uniqueParameterSets < 0) {
      throw new IllegalArgumentException("uniqueParameterSets must not be negative");
    }
    if (totalDuration.isNegative()) {
      throw new IllegalArgumentException("totalDuration must not be negative");
    }
    if (maxDuration.isNegative()) {
      throw new IllegalArgumentException("maxDuration must not be negative");
    }
  }
}
