package io.github.erick9125.querybudget.junit5;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Fails a test when its queries exceed a budget.
 *
 * <p>Only the test method is measured, not {@code @BeforeEach}, {@code @AfterEach}, or application
 * startup. Each repetition, parameterized invocation, and dynamic test has its own budget. A method
 * annotation replaces the class annotation completely; their limits are not merged.
 *
 * <p>Limits left at {@link #UNSET} are not evaluated. At least one limit is required.
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@ExtendWith(QueryBudgetExtension.class)
public @interface QueryBudgetLimit {

  int UNSET = -1;

  int maxQueries() default UNSET;

  int maxDuplicateQueries() default UNSET;

  int maxRepeatedPatternExecutions() default UNSET;

  /** Requires {@link #slowQueryThresholdMillis()}. */
  int maxSlowQueries() default UNSET;

  /** Duration from which a query is slow. It is not a limit by itself. */
  long slowQueryThresholdMillis() default UNSET;

  long maxTotalDurationMillis() default UNSET;
}
