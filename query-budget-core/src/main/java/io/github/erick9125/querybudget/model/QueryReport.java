package io.github.erick9125.querybudget.model;

import java.util.List;
import java.util.Objects;

public record QueryReport<T>(T result, QueryMetrics metrics, List<BudgetViolation> violations) {

  public QueryReport {
    Objects.requireNonNull(metrics, "metrics");
    Objects.requireNonNull(violations, "violations");
    violations = List.copyOf(violations);
  }

  public boolean passed() {
    return violations.isEmpty();
  }
}
