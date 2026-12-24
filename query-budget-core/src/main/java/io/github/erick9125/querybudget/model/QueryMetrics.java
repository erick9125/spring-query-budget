package io.github.erick9125.querybudget.model;

import java.time.Duration;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Metrics computed from captured queries.
 *
 * @param slowQueryThreshold threshold used to count {@code slowQueries}, or {@code null} when slow
 *     queries were not measured
 */
public record QueryMetrics(
    long queryCount,
    long successfulQueries,
    long failedQueries,
    long duplicateQueries,
    long slowQueries,
    Duration totalDuration,
    Duration averageDuration,
    Duration maxDuration,
    Map<QueryType, Long> queriesByType,
    List<QueryPattern> repeatedPatterns,
    Duration slowQueryThreshold) {

  public QueryMetrics {
    Objects.requireNonNull(totalDuration, "totalDuration");
    Objects.requireNonNull(averageDuration, "averageDuration");
    Objects.requireNonNull(maxDuration, "maxDuration");
    Objects.requireNonNull(queriesByType, "queriesByType");
    Objects.requireNonNull(repeatedPatterns, "repeatedPatterns");
    requireNonNegative(queryCount, "queryCount");
    requireNonNegative(successfulQueries, "successfulQueries");
    requireNonNegative(failedQueries, "failedQueries");
    requireNonNegative(duplicateQueries, "duplicateQueries");
    requireNonNegative(slowQueries, "slowQueries");
    requireNonNegative(totalDuration, "totalDuration");
    requireNonNegative(averageDuration, "averageDuration");
    requireNonNegative(maxDuration, "maxDuration");
    if (slowQueryThreshold != null) {
      requireNonNegative(slowQueryThreshold, "slowQueryThreshold");
    }
    EnumMap<QueryType, Long> typeCounts = new EnumMap<>(QueryType.class);
    typeCounts.putAll(queriesByType);
    typeCounts.values().forEach(count -> Objects.requireNonNull(count, "queriesByType value"));
    queriesByType = Collections.unmodifiableMap(typeCounts);
    repeatedPatterns = List.copyOf(repeatedPatterns);
  }

  public long maxRepeatedPatternExecutions() {
    long max = 0L;
    for (QueryPattern pattern : repeatedPatterns) {
      if (pattern.executions() > max) {
        max = pattern.executions();
      }
    }
    return max;
  }

  private static void requireNonNegative(long value, String name) {
    if (value < 0) {
      throw new IllegalArgumentException(name + " must not be negative");
    }
  }

  private static void requireNonNegative(Duration value, String name) {
    if (value.isNegative()) {
      throw new IllegalArgumentException(name + " must not be negative");
    }
  }
}
