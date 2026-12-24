package io.github.erick9125.querybudget.evaluation;

import io.github.erick9125.querybudget.model.BudgetViolation;
import io.github.erick9125.querybudget.model.BudgetViolationType;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.reporting.DurationFormatter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class BudgetEvaluator {

  public List<BudgetViolation> evaluate(QueryBudget budget, QueryMetrics metrics) {
    Objects.requireNonNull(budget, "budget");
    Objects.requireNonNull(metrics, "metrics");
    requireMatchingSlowQueryThreshold(budget, metrics);

    List<BudgetViolation> violations = new ArrayList<>();
    checkCount(
        violations,
        BudgetViolationType.QUERY_COUNT_EXCEEDED,
        "SQL queries",
        budget.maxQueries(),
        metrics.queryCount());
    checkCount(
        violations,
        BudgetViolationType.DUPLICATE_QUERY_LIMIT_EXCEEDED,
        "Exact duplicates",
        budget.maxDuplicateQueries(),
        metrics.duplicateQueries());
    checkCount(
        violations,
        BudgetViolationType.REPEATED_PATTERN_LIMIT_EXCEEDED,
        "Repeated pattern executions",
        budget.maxRepeatedPatternExecutions(),
        metrics.maxRepeatedPatternExecutions());
    checkCount(
        violations,
        BudgetViolationType.SLOW_QUERY_LIMIT_EXCEEDED,
        "Slow queries",
        budget.maxSlowQueries(),
        metrics.slowQueries());
    checkDuration(
        violations,
        BudgetViolationType.TOTAL_DURATION_EXCEEDED,
        "Total query duration",
        budget.maxTotalDuration(),
        metrics.totalDuration());
    return List.copyOf(violations);
  }

  private static void requireMatchingSlowQueryThreshold(QueryBudget budget, QueryMetrics metrics) {
    if (budget.maxSlowQueries() != null
        && !budget.slowQueryThreshold().equals(metrics.slowQueryThreshold())) {
      throw new IllegalArgumentException(
          "metrics must be calculated with the budget slowQueryThreshold: expected "
              + budget.slowQueryThreshold()
              + " but was "
              + metrics.slowQueryThreshold());
    }
  }

  private static void checkCount(
      List<BudgetViolation> violations,
      BudgetViolationType type,
      String label,
      Integer limit,
      long actual) {
    if (limit != null && actual > limit) {
      violations.add(
          new BudgetViolation(
              type, label + ": " + actual + " / " + limit, actual, limit.longValue()));
    }
  }

  private static void checkDuration(
      List<BudgetViolation> violations,
      BudgetViolationType type,
      String label,
      Duration limit,
      Duration actual) {
    if (limit != null && actual.compareTo(limit) > 0) {
      violations.add(
          new BudgetViolation(
              type,
              label
                  + ": "
                  + DurationFormatter.toMillis(actual)
                  + " / "
                  + DurationFormatter.toMillis(limit),
              actual.toNanos(),
              limit.toNanos()));
    }
  }
}
