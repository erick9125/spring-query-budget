package io.github.erick9125.querybudget.support;

import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryType;
import java.time.Duration;

public final class QueryEvents {

  private QueryEvents() {}

  public static QueryEvent select(String sql, String parameterFingerprint, long durationMs) {
    return event(sql, parameterFingerprint, QueryType.SELECT, durationMs, true, false, 1);
  }

  public static QueryEvent failed(String sql, String parameterFingerprint, long durationMs) {
    return event(sql, parameterFingerprint, QueryType.SELECT, durationMs, false, false, 1);
  }

  public static QueryEvent batch(String sql, String parameterFingerprint, int batchSize) {
    return event(sql, parameterFingerprint, QueryType.INSERT, 4, true, true, batchSize);
  }

  public static QueryEvent event(
      String sql,
      String parameterFingerprint,
      QueryType type,
      long durationMs,
      boolean successful,
      boolean batch,
      int batchSize) {
    return new QueryEvent(
        sql,
        sql,
        parameterFingerprint,
        type,
        Duration.ofMillis(durationMs),
        successful,
        batch,
        batchSize,
        "primary");
  }

  public static QueryEvent on(String dataSourceName, String sql, String parameterFingerprint) {
    return new QueryEvent(
        sql,
        sql,
        parameterFingerprint,
        QueryType.SELECT,
        Duration.ofMillis(1),
        true,
        false,
        1,
        dataSourceName);
  }
}
