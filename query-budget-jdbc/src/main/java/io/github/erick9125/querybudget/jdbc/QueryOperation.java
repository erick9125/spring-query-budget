package io.github.erick9125.querybudget.jdbc;

/** Measured code that returns a value. */
@FunctionalInterface
public interface QueryOperation<T, E extends Throwable> {

  T run() throws E;
}
