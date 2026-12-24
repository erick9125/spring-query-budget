package io.github.erick9125.querybudget.reporting;

import io.github.erick9125.querybudget.model.BudgetViolation;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryPattern;
import io.github.erick9125.querybudget.model.QueryReport;
import io.github.erick9125.querybudget.model.QueryType;
import io.github.erick9125.querybudget.sql.SqlSanitizer;
import java.time.Duration;
import java.util.Objects;

public final class QueryReportFormatter {

  public String format(QueryBudget budget, QueryReport<?> report) {
    Objects.requireNonNull(budget, "budget");
    Objects.requireNonNull(report, "report");

    QueryMetrics metrics = report.metrics();
    StringBuilder text = new StringBuilder();
    text.append("Query Budget Report").append('\n');
    text.append(report.passed() ? "Passed" : "Failed").append('\n').append('\n');

    appendCount(text, "SQL queries", metrics.queryCount(), budget.maxQueries());
    appendCount(text, "Exact duplicates", metrics.duplicateQueries(), budget.maxDuplicateQueries());
    appendCount(
        text,
        "Repeated pattern executions",
        metrics.maxRepeatedPatternExecutions(),
        budget.maxRepeatedPatternExecutions());
    appendCount(text, "Slow queries", metrics.slowQueries(), budget.maxSlowQueries());
    appendDuration(
        text, "Total query duration", metrics.totalDuration(), budget.maxTotalDuration());

    if (!report.violations().isEmpty()) {
      text.append('\n')
          .append(report.violations().size())
          .append(report.violations().size() == 1 ? " budget violation" : " budget violations")
          .append('\n');
      for (BudgetViolation violation : report.violations()) {
        text.append(violation.message()).append('\n');
      }
    }

    for (QueryPattern pattern : metrics.repeatedPatterns()) {
      if (pattern.type() == QueryType.SELECT && pattern.uniqueParameterSets() > 1) {
        text.append('\n')
            .append("Possible N+1 query pattern detected.")
            .append('\n')
            .append(SqlSanitizer.sanitize(pattern.normalizedSql()))
            .append('\n')
            .append("Executed ")
            .append(pattern.executions())
            .append(" times on data source ")
            .append(pattern.dataSourceName())
            .append('\n');
      }
    }

    return text.toString();
  }

  private static void appendCount(StringBuilder text, String label, long actual, Integer limit) {
    text.append(label).append('\n');
    if (limit == null) {
      text.append(actual).append('\n').append('\n');
    } else {
      text.append(actual).append(" / ").append(limit).append('\n').append('\n');
    }
  }

  private static void appendDuration(
      StringBuilder text, String label, Duration actual, Duration limit) {
    text.append(label).append('\n');
    if (limit == null) {
      text.append(DurationFormatter.toMillis(actual)).append('\n').append('\n');
    } else {
      text.append(DurationFormatter.toMillis(actual))
          .append(" / ")
          .append(DurationFormatter.toMillis(limit))
          .append('\n')
          .append('\n');
    }
  }
}
