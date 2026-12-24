package io.github.erick9125.querybudget.spring;

import io.github.erick9125.querybudget.jdbc.CaptureOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Query budget settings.
 *
 * @param enabled whether data sources are instrumented. Enable it only in tests.
 * @param capture capture settings
 */
@ConfigurationProperties("query-budget")
public record QueryBudgetProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue Capture capture) {

  /**
   * Capture settings.
   *
   * @param includeFailedQueries whether executions that threw an exception are counted
   * @param maxEvents maximum number of executions per measurement; exceeding it fails the test
   */
  public record Capture(
      @DefaultValue("true") boolean includeFailedQueries,
      @DefaultValue("" + CaptureOptions.DEFAULT_MAX_EVENTS) int maxEvents) {}
}
