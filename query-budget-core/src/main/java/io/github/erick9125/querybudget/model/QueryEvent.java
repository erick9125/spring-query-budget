package io.github.erick9125.querybudget.model;

import io.github.erick9125.querybudget.sql.SqlSanitizer;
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
    Objects.requireNonNull(dataSourceName, "dataSourceName");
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
    return patternFingerprint() + '\0' + parameterFingerprint;
  }

  public String patternFingerprint() {
    return dataSourceName + '\0' + normalizedSql;
  }

  /** Masks SQL literals so the event can be logged safely. */
  @Override
  public String toString() {
    return "QueryEvent[sql="
        + SqlSanitizer.sanitize(normalizedSql)
        + ", type="
        + type
        + ", duration="
        + duration
        + ", successful="
        + successful
        + ", batch="
        + batch
        + ", batchSize="
        + batchSize
        + ", dataSourceName="
        + dataSourceName
        + "]";
  }
}
