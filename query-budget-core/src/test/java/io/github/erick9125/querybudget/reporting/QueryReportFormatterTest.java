package io.github.erick9125.querybudget.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import io.github.erick9125.querybudget.evaluation.BudgetEvaluator;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryReport;
import io.github.erick9125.querybudget.support.QueryEvents;
import java.util.List;
import org.junit.jupiter.api.Test;

class QueryReportFormatterTest {

  @Test
  void rendersFailedBudgetWithPossibleNPlusOneHint() {
    QueryBudget budget =
        QueryBudget.builder().maxQueries(5).maxRepeatedPatternExecutions(3).build();
    QueryMetrics metrics =
        new QueryMetricsCalculator()
            .calculate(
                List.of(
                    QueryEvents.select("SELECT * FROM orders", "", 3),
                    QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=10", 4),
                    QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=20", 4),
                    QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=30", 4),
                    QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=40", 4),
                    QueryEvents.select("SELECT * FROM customers WHERE id = ?", "id=50", 4)));
    QueryReport<Void> report =
        new QueryReport<>(null, metrics, new BudgetEvaluator().evaluate(budget, metrics));

    String formatted = new QueryReportFormatter().format(budget, report);

    assertThat(formatted).contains("Query Budget Report");
    assertThat(formatted).contains("Failed");
    assertThat(formatted).contains("SQL queries");
    assertThat(formatted).contains("6 / 5");
    assertThat(formatted).contains("Possible N+1 query pattern detected.");
    assertThat(formatted).contains("SELECT * FROM customers WHERE id = ?");
    assertThat(formatted).contains("Executed 5 times");
    assertThat(formatted).doesNotContain("id=10");
  }
}
