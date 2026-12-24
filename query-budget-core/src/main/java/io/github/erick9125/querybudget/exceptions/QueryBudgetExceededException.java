package io.github.erick9125.querybudget.exceptions;

import io.github.erick9125.querybudget.model.QueryReport;
import java.util.Objects;

public final class QueryBudgetExceededException extends AssertionError {

  private static final long serialVersionUID = 1L;

  private final transient QueryReport<?> report;

  public QueryBudgetExceededException(QueryReport<?> report, String message) {
    super(message);
    this.report = Objects.requireNonNull(report, "report");
  }

  /**
   * Returns the failed report, or {@code null} if this exception was deserialized. The report may
   * hold arbitrary application objects, so it is not serialized; the message is preserved.
   */
  public QueryReport<?> report() {
    return report;
  }
}
