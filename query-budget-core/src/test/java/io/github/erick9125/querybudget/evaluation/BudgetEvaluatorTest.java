package io.github.erick9125.querybudget.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import io.github.erick9125.querybudget.model.BudgetViolation;
import io.github.erick9125.querybudget.model.BudgetViolationType;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryType;
import io.github.erick9125.querybudget.support.QueryEvents;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class BudgetEvaluatorTest {

  private final QueryMetricsCalculator calculator = new QueryMetricsCalculator();
  private final BudgetEvaluator evaluator = new BudgetEvaluator();

  @Test
  void passesWhenQueriesStayWithinBudget() {
    QueryBudget budget = QueryBudget.builder().maxQueries(5).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT 1", "a", 2), QueryEvents.select("SELECT 2", "b", 2)));

    assertThat(evaluator.evaluate(budget, metrics)).isEmpty();
  }

  @Test
  void failsWhenQueryCountExceedsBudget() {
    QueryBudget budget = QueryBudget.builder().maxQueries(1).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT 1", "a", 2), QueryEvents.select("SELECT 2", "b", 2)));

    List<BudgetViolation> violations = evaluator.evaluate(budget, metrics);

    assertThat(violations).hasSize(1);
    assertThat(violations.getFirst().type()).isEqualTo(BudgetViolationType.QUERY_COUNT_EXCEEDED);
    assertThat(violations.getFirst().actual()).isEqualTo(2);
    assertThat(violations.getFirst().expected()).isEqualTo(1);
  }

  @Test
  void ignoresUnconfiguredLimits() {
    QueryBudget budget = QueryBudget.builder().build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT 1", "a", 500),
                QueryEvents.select("SELECT 1", "a", 500)));

    assertThat(evaluator.evaluate(budget, metrics)).isEmpty();
  }

  @Test
  void failsWhenExactDuplicatesExceedBudget() {
    QueryBudget budget = QueryBudget.builder().maxDuplicateQueries(0).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=10", 2),
                QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=10", 2)));

    List<BudgetViolation> violations = evaluator.evaluate(budget, metrics);

    assertThat(violations)
        .extracting(BudgetViolation::type)
        .containsExactly(BudgetViolationType.DUPLICATE_QUERY_LIMIT_EXCEEDED);
    assertThat(violations.getFirst().actual()).isEqualTo(1);
  }

  @Test
  void failsWhenRepeatedPatternExecutionsExceedBudget() {
    QueryBudget budget = QueryBudget.builder().maxRepeatedPatternExecutions(3).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=10", 2),
                QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=20", 2),
                QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=30", 2),
                QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=40", 2)));

    List<BudgetViolation> violations = evaluator.evaluate(budget, metrics);

    assertThat(violations)
        .extracting(BudgetViolation::type)
        .containsExactly(BudgetViolationType.REPEATED_PATTERN_LIMIT_EXCEEDED);
    assertThat(violations.getFirst().actual()).isEqualTo(4);
    assertThat(violations.getFirst().expected()).isEqualTo(3);
  }

  @Test
  void failsWhenSlowQueriesExceedBudget() {
    QueryBudget budget =
        QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(100)).maxSlowQueries(0).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(QueryEvents.select("SELECT 1", "a", 150)), budget.slowQueryThreshold());

    List<BudgetViolation> violations = evaluator.evaluate(budget, metrics);

    assertThat(violations)
        .extracting(BudgetViolation::type)
        .containsExactly(BudgetViolationType.SLOW_QUERY_LIMIT_EXCEEDED);
  }

  @Test
  void failsWhenTotalDurationExceedsBudget() {
    QueryBudget budget = QueryBudget.builder().maxTotalDuration(Duration.ofMillis(50)).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(
                QueryEvents.select("SELECT 1", "a", 40), QueryEvents.select("SELECT 2", "b", 20)));

    List<BudgetViolation> violations = evaluator.evaluate(budget, metrics);

    assertThat(violations)
        .extracting(BudgetViolation::type)
        .containsExactly(BudgetViolationType.TOTAL_DURATION_EXCEEDED);
    assertThat(violations.getFirst().actual()).isEqualTo(Duration.ofMillis(60).toNanos());
    assertThat(violations.getFirst().expected()).isEqualTo(Duration.ofMillis(50).toNanos());
  }

  @Test
  void zeroLimitRejectsAnyPositiveActualValue() {
    QueryBudget budget = QueryBudget.builder().maxQueries(0).build();
    QueryMetrics metrics = calculator.calculate(List.of(QueryEvents.select("SELECT 1", "a", 1)));

    assertThat(evaluator.evaluate(budget, metrics)).hasSize(1);
  }

  @Test
  void zeroLimitPassesWhenNoQueriesRan() {
    QueryBudget budget = QueryBudget.builder().maxQueries(0).maxDuplicateQueries(0).build();
    QueryMetrics metrics = calculator.calculate(List.of());

    assertThat(evaluator.evaluate(budget, metrics)).isEmpty();
  }

  @Test
  void rejectsSlowQueryLimitWhenMetricsHaveNoThreshold() {
    QueryBudget budget =
        QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(100)).maxSlowQueries(0).build();
    QueryMetrics metrics = calculator.calculate(List.of(QueryEvents.select("SELECT 1", "a", 150)));

    assertThatThrownBy(() -> evaluator.evaluate(budget, metrics))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("slowQueryThreshold");
  }

  @Test
  void rejectsSlowQueryLimitWhenMetricsUseAnotherThreshold() {
    QueryBudget budget =
        QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(100)).maxSlowQueries(0).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(QueryEvents.select("SELECT 1", "a", 150)), Duration.ofMillis(200));

    assertThatThrownBy(() -> evaluator.evaluate(budget, metrics))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("slowQueryThreshold");
  }

  @Test
  void passesSlowQueryLimitWhenThresholdsMatch() {
    QueryBudget budget =
        QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(100)).maxSlowQueries(0).build();
    QueryMetrics metrics =
        calculator.calculate(
            List.of(QueryEvents.select("SELECT 1", "a", 99)), Duration.ofMillis(100));

    assertThat(evaluator.evaluate(budget, metrics)).isEmpty();
  }

  @Test
  void ignoresThresholdMismatchWithoutSlowQueryLimit() {
    QueryBudget budget = QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(100)).build();
    QueryMetrics metrics = calculator.calculate(List.of(QueryEvents.select("SELECT 1", "a", 150)));

    assertThat(evaluator.evaluate(budget, metrics)).isEmpty();
  }

  @Test
  void reportsSubMillisecondOverrunsInTheMessage() {
    QueryBudget budget = QueryBudget.builder().maxTotalDuration(Duration.ofMillis(50)).build();
    QueryEvent event =
        new QueryEvent(
            "SELECT 1",
            "SELECT 1",
            "a",
            QueryType.SELECT,
            Duration.ofNanos(50_400_000),
            true,
            false,
            1,
            "primary");

    List<BudgetViolation> violations =
        evaluator.evaluate(budget, calculator.calculate(List.of(event)));

    assertThat(violations)
        .extracting(BudgetViolation::message)
        .containsExactly("Total query duration: 50.4 ms / 50 ms");
  }
}
