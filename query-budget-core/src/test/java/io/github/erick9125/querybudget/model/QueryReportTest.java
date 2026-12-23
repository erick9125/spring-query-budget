package io.github.erick9125.querybudget.model;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import java.util.List;
import org.junit.jupiter.api.Test;

class QueryReportTest {

  @Test
  void passedWhenThereAreNoViolations() {
    QueryMetrics metrics = new QueryMetricsCalculator().calculate(List.of());
    QueryReport<String> report = new QueryReport<>("ok", metrics, List.of());

    assertThat(report.passed()).isTrue();
    assertThat(report.result()).isEqualTo("ok");
  }

  @Test
  void failedWhenViolationsArePresent() {
    QueryMetrics metrics = new QueryMetricsCalculator().calculate(List.of());
    QueryReport<Void> report =
        new QueryReport<>(
            null,
            metrics,
            List.of(
                new BudgetViolation(
                    BudgetViolationType.QUERY_COUNT_EXCEEDED, "SQL queries: 2 / 1", 2, 1)));

    assertThat(report.passed()).isFalse();
  }
}
