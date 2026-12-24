package io.github.erick9125.querybudget.jdbc;

/**
 * Settings for a measurement.
 *
 * @param includeFailedQueries whether executions that threw an exception are counted
 * @param maxEvents maximum number of executions kept in memory; exceeding it fails the measurement
 */
public record CaptureOptions(boolean includeFailedQueries, int maxEvents) {

  public static final int DEFAULT_MAX_EVENTS = 10_000;

  public CaptureOptions {
    if (maxEvents < 1) {
      throw new IllegalArgumentException("maxEvents must be at least 1");
    }
  }

  public static CaptureOptions defaults() {
    return new CaptureOptions(true, DEFAULT_MAX_EVENTS);
  }
}
