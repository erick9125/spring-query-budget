package io.github.erick9125.querybudget.junit5;

import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import java.util.Optional;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Supplies the template used to measure a test, discovered with {@link java.util.ServiceLoader}.
 *
 * <p>A provider that recognizes the test but knows that its queries cannot be captured must throw,
 * so the test does not pass without being measured.
 */
public interface QueryBudgetTemplateProvider {

  /** Returns the template for the test, or empty when this provider does not apply to it. */
  Optional<QueryBudgetTemplate> provide(ExtensionContext context);
}
