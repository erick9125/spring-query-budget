package io.github.erick9125.querybudget.jdbc;

import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.sql.ParameterFingerprinter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Collects the queries executed by the current thread while a measurement is open. */
final class QueryCaptureSession implements AutoCloseable {

  private static final ThreadLocal<QueryCaptureSession> CURRENT = new ThreadLocal<>();

  private final CaptureOptions options;
  private final ParameterFingerprinter fingerprinter = new ParameterFingerprinter();
  private final List<QueryEvent> events = new ArrayList<>();
  private final Deque<Execution> executions = new ArrayDeque<>();
  private boolean overflowed;

  private QueryCaptureSession(CaptureOptions options) {
    this.options = options;
  }

  static QueryCaptureSession open(CaptureOptions options) {
    if (CURRENT.get() != null) {
      throw new IllegalStateException(
          "A query budget measurement is already running on this thread. "
              + "Nested measurements are not supported.");
    }
    QueryCaptureSession session = new QueryCaptureSession(options);
    CURRENT.set(session);
    return session;
  }

  /** Returns the session of the current thread, or {@code null} when nothing is being measured. */
  static QueryCaptureSession current() {
    return CURRENT.get();
  }

  ParameterFingerprinter fingerprinter() {
    return fingerprinter;
  }

  void executionStarted() {
    if (!executions.isEmpty()) {
      executions.peek().delegated = true;
    }
    executions.push(new Execution());
  }

  /**
   * Closes the current execution.
   *
   * @return whether it reached the driver directly. An execution that went through another
   *     instrumented data source was already recorded there.
   */
  boolean executionFinished() {
    Execution execution = executions.poll();
    return execution != null && !execution.delegated;
  }

  boolean accepts(boolean successful) {
    return successful || options.includeFailedQueries();
  }

  void record(QueryEvent event) {
    if (events.size() >= options.maxEvents()) {
      overflowed = true;
      return;
    }
    events.add(event);
  }

  List<QueryEvent> events() {
    if (overflowed) {
      throw new IllegalStateException(
          "The measurement executed more than "
              + options.maxEvents()
              + " queries, so its metrics would be incomplete. "
              + "Measure a smaller operation or raise the maximum number of captured events.");
    }
    return List.copyOf(events);
  }

  @Override
  public void close() {
    CURRENT.remove();
  }

  private static final class Execution {
    private boolean delegated;
  }
}
