package io.github.erick9125.querybudget.sql;

import java.util.Objects;

/**
 * A bind value that is about to be fingerprinted. It must not be retained after that.
 *
 * @param key parameter index or name
 * @param value bound value, or {@code null} for SQL {@code NULL}
 */
public record QueryParameter(String key, Object value) {

  public QueryParameter {
    Objects.requireNonNull(key, "key");
  }

  /** Omits the value so it cannot leak through logs. */
  @Override
  public String toString() {
    return "QueryParameter[key=" + key + "]";
  }
}
