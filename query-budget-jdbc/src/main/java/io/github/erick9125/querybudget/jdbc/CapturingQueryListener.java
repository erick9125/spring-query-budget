package io.github.erick9125.querybudget.jdbc;

import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryType;
import io.github.erick9125.querybudget.sql.QueryParameter;
import io.github.erick9125.querybudget.sql.QueryTypeDetector;
import io.github.erick9125.querybudget.sql.SqlNormalizer;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.proxy.ParameterSetOperation;

/** Turns JDBC executions into query events for the session of the current thread. */
final class CapturingQueryListener implements QueryExecutionListener {

  private static final String STATEMENT_SEPARATOR = ";\n";

  @Override
  public void beforeQuery(ExecutionInfo execution, List<QueryInfo> queries) {
    QueryCaptureSession session = QueryCaptureSession.current();
    if (session != null) {
      session.executionStarted();
    }
  }

  @Override
  public void afterQuery(ExecutionInfo execution, List<QueryInfo> queries) {
    QueryCaptureSession session = QueryCaptureSession.current();
    if (session == null || !session.executionFinished()) {
      return;
    }
    boolean emptyBatch = execution.isBatch() && execution.getBatchSize() == 0;
    if (queries.isEmpty() || emptyBatch || !session.accepts(execution.isSuccess())) {
      return;
    }
    session.record(toEvent(session, execution, queries));
  }

  private static QueryEvent toEvent(
      QueryCaptureSession session, ExecutionInfo execution, List<QueryInfo> queries) {
    return new QueryEvent(
        queries.stream().map(QueryInfo::getQuery).collect(Collectors.joining(STATEMENT_SEPARATOR)),
        queries.stream()
            .map(query -> SqlNormalizer.normalize(query.getQuery()))
            .collect(Collectors.joining(STATEMENT_SEPARATOR)),
        session.fingerprinter().fingerprint(parameterSets(queries)),
        typeOf(queries),
        Duration.ofNanos(execution.getElapsedTime()),
        execution.isSuccess(),
        execution.isBatch(),
        execution.isBatch() ? execution.getBatchSize() : 1,
        execution.getDataSourceName());
  }

  private static QueryType typeOf(List<QueryInfo> queries) {
    List<QueryType> types =
        queries.stream()
            .map(query -> QueryTypeDetector.detect(query.getQuery()))
            .distinct()
            .toList();
    return types.size() == 1 ? types.getFirst() : QueryType.OTHER;
  }

  private static List<List<QueryParameter>> parameterSets(List<QueryInfo> queries) {
    List<List<QueryParameter>> sets =
        queries.stream()
            .flatMap(query -> query.getParametersList().stream())
            .map(operations -> operations.stream().map(CapturingQueryListener::parameter).toList())
            .toList();
    // A prepared statement without parameters is the same query as a plain statement.
    return sets.size() == 1 && sets.getFirst().isEmpty() ? List.of() : sets;
  }

  private static QueryParameter parameter(ParameterSetOperation operation) {
    Object[] arguments = operation.getArgs();
    String key = String.valueOf(arguments[0]);
    if (ParameterSetOperation.isSetNullParameterOperation(operation)) {
      return new QueryParameter(key, null);
    }
    if (ParameterSetOperation.isRegisterOutParameterOperation(operation)) {
      return new QueryParameter("out:" + key, arguments[1]);
    }
    if (arguments.length == 2) {
      return new QueryParameter(key, arguments[1]);
    }
    // Overloads with a target type, calendar, or length.
    return new QueryParameter(key, Arrays.asList(arguments).subList(1, arguments.length));
  }
}
