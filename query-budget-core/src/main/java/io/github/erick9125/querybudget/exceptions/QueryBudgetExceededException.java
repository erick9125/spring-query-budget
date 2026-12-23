package io.github.erick9125.querybudget.exceptions;

import io.github.erick9125.querybudget.model.QueryReport;
import java.util.Objects;

public final class QueryBudgetExceededException extends AssertionError {

  private final QueryReport<?> report;

  public QueryBudgetExceededException(QueryReport<?> report, String message) {
    super(message);
    this.report = Objects.requireNonNull(report, "report");
  }

  public QueryReport<?> report() {
    return report;
  }
}
