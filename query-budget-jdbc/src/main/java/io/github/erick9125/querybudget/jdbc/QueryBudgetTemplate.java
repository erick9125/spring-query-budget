package io.github.erick9125.querybudget.jdbc;

import io.github.erick9125.querybudget.analysis.QueryMetricsCalculator;
import io.github.erick9125.querybudget.evaluation.BudgetEvaluator;
import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryReport;
import io.github.erick9125.querybudget.reporting.QueryReportFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Measures the queries executed by a block of code on the current thread.
 *
 * <p>Queries executed by other threads are not captured. Exceptions thrown by the measured code are
 * propagated unchanged, without evaluating the budget.
 */
public final class QueryBudgetTemplate {

  private static final QueryBudget UNLIMITED = QueryBudget.builder().build();

  private final CaptureOptions options;
  private final QueryMetricsCalculator calculator = new QueryMetricsCalculator();
  private final BudgetEvaluator evaluator = new BudgetEvaluator();
  private final QueryReportFormatter formatter = new QueryReportFormatter();

  public QueryBudgetTemplate() {
    this(CaptureOptions.defaults());
  }

  public QueryBudgetTemplate(CaptureOptions options) {
    this.options = Objects.requireNonNull(options, "options");
  }

  /** Measures without limits. Slow queries are not counted because there is no threshold. */
  public <T, E extends Throwable> QueryReport<T> measure(QueryOperation<T, E> operation) throws E {
    return measure(UNLIMITED, operation);
  }

  /** Measures without limits. Slow queries are not counted because there is no threshold. */
  public <E extends Throwable> QueryReport<Void> measure(QueryAction<E> action) throws E {
    return measure(UNLIMITED, action);
  }

  /** Measures and evaluates a budget. Violations are returned in the report, not thrown. */
  public <T, E extends Throwable> QueryReport<T> measure(
      QueryBudget budget, QueryOperation<T, E> operation) throws E {
    Objects.requireNonNull(budget, "budget");
    Objects.requireNonNull(operation, "operation");
    QueryBudgetDataSource.requireInstrumented();
    T result;
    List<QueryEvent> events;
    try (QueryCaptureSession session = QueryCaptureSession.open(options)) {
      result = operation.run();
      events = session.events();
    }
    QueryMetrics metrics = calculator.calculate(events, budget.slowQueryThreshold());
    return new QueryReport<>(result, metrics, evaluator.evaluate(budget, metrics));
  }

  /** Measures and evaluates a budget. Violations are returned in the report, not thrown. */
  public <E extends Throwable> QueryReport<Void> measure(QueryBudget budget, QueryAction<E> action)
      throws E {
    Objects.requireNonNull(action, "action");
    QueryOperation<Void, E> operation =
        () -> {
          action.run();
          return null;
        };
    return measure(budget, operation);
  }

  /**
   * Fails when the operation exceeds the budget.
   *
   * @return the value returned by the operation
   * @throws QueryBudgetExceededException if any configured limit is exceeded
   */
  public <T, E extends Throwable> T assertWithin(QueryBudget budget, QueryOperation<T, E> operation)
      throws E {
    return requirePassed(budget, measure(budget, operation)).result();
  }

  /**
   * Fails when the action exceeds the budget.
   *
   * @throws QueryBudgetExceededException if any configured limit is exceeded
   */
  public <E extends Throwable> void assertWithin(QueryBudget budget, QueryAction<E> action)
      throws E {
    requirePassed(budget, measure(budget, action));
  }

  private <T> QueryReport<T> requirePassed(QueryBudget budget, QueryReport<T> report) {
    if (!report.passed()) {
      throw new QueryBudgetExceededException(report, formatter.format(budget, report));
    }
    return report;
  }
}
