package io.github.erick9125.querybudget.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryReport;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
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

  @Test
  void survivesSerializationWithoutTheReport() throws Exception {
    QueryMetrics metrics = new QueryMetricsCalculator().calculate(List.of());
    QueryBudgetExceededException exception =
        new QueryBudgetExceededException(
            new QueryReport<>(new Object(), metrics, List.of()), "Query Budget Report");

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
      output.writeObject(exception);
    }
    QueryBudgetExceededException restored;
    try (ObjectInputStream input =
        new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
      restored = (QueryBudgetExceededException) input.readObject();
    }

    assertThat(restored).hasMessage("Query Budget Report");
    assertThat(restored.getStackTrace()).isEqualTo(exception.getStackTrace());
    assertThat(restored.report()).isNull();
  }
}
