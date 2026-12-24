package io.github.erick9125.querybudget.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class QueryEventTest {

  @Test
  void exactFingerprintCombinesNormalizedSqlAndParameters() {
    QueryEvent event = event("select 1", "fp-a");

    assertThat(event.exactFingerprint()).isEqualTo("primary\0select 1\0fp-a");
    assertThat(event.patternFingerprint()).isEqualTo("primary\0select 1");
  }

  @Test
  void rejectsNegativeDuration() {
    assertThatThrownBy(
            () ->
                new QueryEvent(
                    "select 1",
                    "select 1",
                    "fp",
                    QueryType.SELECT,
                    Duration.ofMillis(-1),
                    true,
                    false,
                    1,
                    "primary"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("duration");
  }

  @Test
  void rejectsInvalidBatchSize() {
    assertThatThrownBy(
            () ->
                new QueryEvent(
                    "insert into t values (?)",
                    "insert into t values (?)",
                    "fp",
                    QueryType.INSERT,
                    Duration.ofMillis(1),
                    true,
                    true,
                    0,
                    "primary"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("batchSize");
  }

  private static QueryEvent event(String sql, String fingerprint) {
    return new QueryEvent(
        sql, sql, fingerprint, QueryType.SELECT, Duration.ofMillis(2), true, false, 1, "primary");
  }

  @Test
  void toStringMasksLiteralsAndFingerprints() {
    assertThat(event("select * from t where a = 'secret'", "fp-a").toString())
        .contains("where a = ?")
        .doesNotContain("secret")
        .doesNotContain("fp-a");
  }

  @Test
  void rejectsMissingDataSourceName() {
    assertThatThrownBy(
            () ->
                new QueryEvent(
                    "select 1",
                    "select 1",
                    "fp",
                    QueryType.SELECT,
                    Duration.ZERO,
                    true,
                    false,
                    1,
                    null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("dataSourceName");
  }
}
