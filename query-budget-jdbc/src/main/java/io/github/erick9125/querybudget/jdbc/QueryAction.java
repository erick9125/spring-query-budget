package io.github.erick9125.querybudget.jdbc;

/** Measured code that does not return a value. */
@FunctionalInterface
public interface QueryAction<E extends Throwable> {

  void run() throws E;
}
