package io.github.erick9125.querybudget.model;

import java.time.Duration;
import java.util.Objects;

public record QueryEvent(
    String sql,
    String normalizedSql,
    String parameterFingerprint,
    QueryType type,
    Duration duration,
    boolean successful,
    boolean batch,
    int batchSize,
    String dataSourceName) {

  public QueryEvent {
    Objects.requireNonNull(sql, "sql");
    Objects.requireNonNull(normalizedSql, "normalizedSql");
    Objects.requireNonNull(parameterFingerprint, "parameterFingerprint");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(duration, "duration");
    if (duration.isNegative()) {
      throw new IllegalArgumentException("duration must not be negative");
    }
    if (batch) {
      if (batchSize < 1) {
        throw new IllegalArgumentException("batchSize must be at least 1 for batch executions");
      }
    } else if (batchSize != 0 && batchSize != 1) {
      throw new IllegalArgumentException("batchSize must be 0 or 1 for non-batch executions");
    }
  }

  public String exactFingerprint() {
    return normalizedSql + '\0' + parameterFingerprint;
  }

  public String patternFingerprint() {
    return normalizedSql;
  }
}
