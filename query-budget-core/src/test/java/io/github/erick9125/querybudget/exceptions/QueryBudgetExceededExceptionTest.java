package io.github.erick9125.querybudget.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryReport;
import java.util.List;
import org.junit.jupiter.api.Test;

class QueryBudgetExceededExceptionTest {

  @Test
  void isAnAssertionErrorThatKeepsTheReport() {
    QueryMetrics metrics = new QueryMetricsCalculator().calculate(List.of());
    QueryReport<String> report = new QueryReport<>("result", metrics, List.of());
    QueryBudgetExceededException exception =
        new QueryBudgetExceededException(report, "Query Budget Report");

    assertThat(exception).isInstanceOf(AssertionError.class);
    assertThat(exception.report()).isSameAs(report);
    assertThat(exception.getMessage()).isEqualTo("Query Budget Report");
  }
}
