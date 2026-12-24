package io.github.erick9125.querybudget.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import io.github.erick9125.querybudget.evaluation.BudgetEvaluator;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryReport;
import io.github.erick9125.querybudget.support.QueryEvents;
import java.time.Duration;
import java.util.List;
import java.util.Map;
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

  @Test
  void rendersSubMillisecondDurationsWithoutTruncating() {
    QueryBudget budget = QueryBudget.builder().maxTotalDuration(Duration.ofMillis(50)).build();
    QueryMetrics metrics =
        new QueryMetrics(
            1,
            1,
            0,
            0,
            0,
            Duration.ofNanos(50_400_000),
            Duration.ofNanos(50_400_000),
            Duration.ofNanos(50_400_000),
            Map.of(),
            List.of(),
            null);
    QueryReport<Void> report =
        new QueryReport<>(null, metrics, new BudgetEvaluator().evaluate(budget, metrics));

    assertThat(new QueryReportFormatter().format(budget, report))
        .contains("Total query duration\n50.4 ms / 50 ms\n");
    assertThat(new QueryReportFormatter().format(QueryBudget.builder().build(), report))
        .contains("Total query duration\n50.4 ms\n");
  }

  @Test
  void masksLiteralsInReportedPatterns() {
    String sql = "SELECT * FROM customers WHERE email = 'secret@example.com' AND id = ?";

    assertThat(format(QueryEvents.select(sql, "1", 1), QueryEvents.select(sql, "2", 1)))
        .contains("WHERE email = ? AND id = ?")
        .contains("Executed 2 times on data source primary")
        .doesNotContain("secret");
  }

  @Test
  void doesNotSuggestNPlusOneForRepeatedWrites() {
    String sql = "INSERT INTO orders VALUES (?)";

    assertThat(format(QueryEvents.batch(sql, "1", 1), QueryEvents.batch(sql, "2", 1)))
        .doesNotContain("Possible N+1");
  }

  private static String format(QueryEvent... events) {
    QueryMetrics metrics = new QueryMetricsCalculator().calculate(List.of(events));
    return new QueryReportFormatter()
        .format(QueryBudget.builder().build(), new QueryReport<Void>(null, metrics, List.of()));
  }
}
