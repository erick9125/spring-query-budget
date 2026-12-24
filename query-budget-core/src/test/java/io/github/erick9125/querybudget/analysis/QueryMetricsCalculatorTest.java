package io.github.erick9125.querybudget.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryPattern;
import io.github.erick9125.querybudget.model.QueryType;
import io.github.erick9125.querybudget.support.QueryEvents;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QueryMetricsCalculatorTest {

  private final QueryMetricsCalculator calculator = new QueryMetricsCalculator();

  @Test
  void emptyOperationProducesZeroMetrics() {
    QueryMetrics metrics = calculator.calculate(List.of());

    assertThat(metrics.queryCount()).isZero();
    assertThat(metrics.successfulQueries()).isZero();
    assertThat(metrics.failedQueries()).isZero();
    assertThat(metrics.duplicateQueries()).isZero();
    assertThat(metrics.slowQueries()).isZero();
    assertThat(metrics.totalDuration()).isEqualTo(Duration.ZERO);
    assertThat(metrics.averageDuration()).isEqualTo(Duration.ZERO);
    assertThat(metrics.maxDuration()).isEqualTo(Duration.ZERO);
    assertThat(metrics.repeatedPatterns()).isEmpty();
    assertThat(metrics.queriesByType()).containsEntry(QueryType.SELECT, 0L);
  }

  @Test
  void countsExactDuplicatesAsExecutionsBeyondTheFirst() {
    String sql = "SELECT * FROM customers WHERE id = ?";
    List<QueryEvent> events =
        List.of(
            QueryEvents.select(sql, "id=10", 5),
            QueryEvents.select(sql, "id=10", 6),
            QueryEvents.select(sql, "id=10", 7),
            QueryEvents.select(sql, "id=10", 8),
            QueryEvents.select(sql, "id=10", 9));

    QueryMetrics metrics = calculator.calculate(events);

    assertThat(metrics.queryCount()).isEqualTo(5);
    assertThat(metrics.duplicateQueries()).isEqualTo(4);
  }

  @Test
  void detectsRepeatedPatternsWithDifferentParameters() {
    String orders = "SELECT * FROM orders";
    String customers = "SELECT * FROM customers WHERE id = ?";
    List<QueryEvent> events =
        List.of(
            QueryEvents.select(orders, "", 3),
            QueryEvents.select(customers, "id=10", 4),
            QueryEvents.select(customers, "id=10", 4),
            QueryEvents.select(customers, "id=20", 4),
            QueryEvents.select(customers, "id=30", 4));

    QueryMetrics metrics = calculator.calculate(events);

    assertThat(metrics.queryCount()).isEqualTo(5);
    assertThat(metrics.duplicateQueries()).isEqualTo(1);
    assertThat(metrics.repeatedPatterns()).hasSize(1);
    QueryPattern pattern = metrics.repeatedPatterns().getFirst();
    assertThat(pattern.normalizedSql()).isEqualTo(customers);
    assertThat(pattern.executions()).isEqualTo(4);
    assertThat(pattern.uniqueParameterSets()).isEqualTo(3);
    assertThat(metrics.maxRepeatedPatternExecutions()).isEqualTo(4);
  }

  @Test
  void treatsNullParameterFingerprintsAsComparableValues() {
    String sql = "SELECT * FROM customers WHERE email = ?";
    QueryMetrics metrics =
        calculator.calculate(
            List.of(QueryEvents.select(sql, "null", 2), QueryEvents.select(sql, "null", 3)));

    assertThat(metrics.duplicateQueries()).isEqualTo(1);
    assertThat(metrics.repeatedPatterns()).hasSize(1);
    assertThat(metrics.repeatedPatterns().getFirst().uniqueParameterSets()).isEqualTo(1);
  }

  @Test
  void countsSlowQueriesFromSyntheticDurations() {
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT 1", "a", 20),
                QueryEvents.select("SELECT 2", "b", 100),
                QueryEvents.select("SELECT 3", "c", 150)),
            Duration.ofMillis(100));

    assertThat(metrics.slowQueries()).isEqualTo(2);
    assertThat(metrics.totalDuration()).isEqualTo(Duration.ofMillis(270));
    assertThat(metrics.maxDuration()).isEqualTo(Duration.ofMillis(150));
    assertThat(metrics.averageDuration()).isEqualTo(Duration.ofMillis(90));
  }

  @Test
  void doesNotCountSlowQueriesWhenThresholdIsUnset() {
    QueryMetrics metrics = calculator.calculate(List.of(QueryEvents.select("SELECT 1", "a", 500)));

    assertThat(metrics.slowQueries()).isZero();
  }

  @Test
  void countsFailedQueriesSeparately() {
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT 1", "a", 2), QueryEvents.failed("SELECT 2", "b", 3)));

    assertThat(metrics.queryCount()).isEqualTo(2);
    assertThat(metrics.successfulQueries()).isEqualTo(1);
    assertThat(metrics.failedQueries()).isEqualTo(1);
  }

  @Test
  void countsBatchExecutionsAsSingleJdbcInvocations() {
    QueryMetrics metrics =
        calculator.calculate(
            List.of(QueryEvents.batch("INSERT INTO orders VALUES (?)", "batch", 25)));

    assertThat(metrics.queryCount()).isEqualTo(1);
    assertThat(metrics.queriesByType()).containsEntry(QueryType.INSERT, 1L);
  }

  @Test
  void keepsQueriesByTypeInDeclarationOrder() {
    QueryMetrics metrics = calculator.calculate(List.of());

    assertThat(metrics.queriesByType().keySet()).containsExactly(QueryType.values());
  }

  @Test
  void queriesByTypeIsImmutable() {
    QueryMetrics metrics = calculator.calculate(List.of());

    assertThatThrownBy(() -> metrics.queriesByType().put(QueryType.SELECT, 1L))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void rejectsNullQueryTypeCounts() {
    Map<QueryType, Long> counts = new EnumMap<>(QueryType.class);
    counts.put(QueryType.SELECT, null);

    assertThatThrownBy(
            () ->
                new QueryMetrics(
                    0,
                    0,
                    0,
                    0,
                    0,
                    Duration.ZERO,
                    Duration.ZERO,
                    Duration.ZERO,
                    counts,
                    List.of(),
                    null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void separatesDuplicatesAndPatternsByDataSource() {
    String sql = "SELECT * FROM customers WHERE id = ?";
    List<QueryEvent> events =
        List.of(
            QueryEvents.on("primary", sql, "id=1"),
            QueryEvents.on("replica", sql, "id=1"),
            QueryEvents.on("replica", sql, "id=2"));

    QueryMetrics metrics = calculator.calculate(events);

    assertThat(metrics.queryCount()).isEqualTo(3);
    assertThat(metrics.duplicateQueries()).isZero();
    assertThat(metrics.repeatedPatterns()).hasSize(1);
    QueryPattern pattern = metrics.repeatedPatterns().getFirst();
    assertThat(pattern.dataSourceName()).isEqualTo("replica");
    assertThat(pattern.normalizedSql()).isEqualTo(sql);
    assertThat(pattern.type()).isEqualTo(QueryType.SELECT);
    assertThat(pattern.executions()).isEqualTo(2);
  }
}
