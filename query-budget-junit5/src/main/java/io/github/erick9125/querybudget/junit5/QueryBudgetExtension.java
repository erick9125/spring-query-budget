package io.github.erick9125.querybudget.junit5;

import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import io.github.erick9125.querybudget.jdbc.QueryOperation;
import io.github.erick9125.querybudget.model.QueryBudget;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.Optional;
import java.util.ServiceLoader;
import org.junit.jupiter.api.extension.DynamicTestInvocationContext;
import org.junit.jupiter.api.extension.ExtensionConfigurationException;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;
import org.junit.platform.commons.support.AnnotationSupport;

/** Measures test methods annotated with {@link QueryBudgetLimit}. */
public final class QueryBudgetExtension implements InvocationInterceptor {

  @Override
  public void interceptTestMethod(
      Invocation<Void> invocation,
      ReflectiveInvocationContext<Method> invocationContext,
      ExtensionContext context)
      throws Throwable {
    measure(invocation, context);
  }

  @Override
  public void interceptTestTemplateMethod(
      Invocation<Void> invocation,
      ReflectiveInvocationContext<Method> invocationContext,
      ExtensionContext context)
      throws Throwable {
    measure(invocation, context);
  }

  @Override
  public void interceptDynamicTest(
      Invocation<Void> invocation,
      DynamicTestInvocationContext invocationContext,
      ExtensionContext context)
      throws Throwable {
    measure(invocation, context);
  }

  private static void measure(Invocation<Void> invocation, ExtensionContext currentContext)
      throws Throwable {
    ExtensionContext context = testMethodContext(currentContext);
    Optional<QueryBudgetLimit> limit = findLimit(context);
    if (limit.isEmpty()) {
      invocation.proceed();
      return;
    }
    QueryBudget budget = toBudget(limit.get());
    QueryOperation<Void, Throwable> test = invocation::proceed;
    template(context).assertWithin(budget, test);
  }

  /** Dynamic tests do not expose their class or method, but the context of their factory does. */
  private static ExtensionContext testMethodContext(ExtensionContext context) {
    ExtensionContext current = context;
    while (current.getTestMethod().isEmpty() && current.getParent().isPresent()) {
      current = current.getParent().get();
    }
    return current;
  }

  private static Optional<QueryBudgetLimit> findLimit(ExtensionContext context) {
    Optional<QueryBudgetLimit> methodLimit =
        AnnotationSupport.findAnnotation(context.getTestMethod(), QueryBudgetLimit.class);
    if (methodLimit.isPresent()) {
      return methodLimit;
    }
    Class<?> testClass = context.getRequiredTestClass();
    while (testClass != null) {
      Optional<QueryBudgetLimit> limit =
          AnnotationSupport.findAnnotation(testClass, QueryBudgetLimit.class);
      if (limit.isPresent()) {
        return limit;
      }
      // Only @Nested classes, which are not static, inherit from the class that contains them.
      testClass =
          Modifier.isStatic(testClass.getModifiers()) ? null : testClass.getEnclosingClass();
    }
    return Optional.empty();
  }

  private static QueryBudget toBudget(QueryBudgetLimit limit) {
    boolean limited = false;
    QueryBudget.Builder budget = QueryBudget.builder();
    if (limit.maxQueries() != QueryBudgetLimit.UNSET) {
      budget.maxQueries(limit.maxQueries());
      limited = true;
    }
    if (limit.maxDuplicateQueries() != QueryBudgetLimit.UNSET) {
      budget.maxDuplicateQueries(limit.maxDuplicateQueries());
      limited = true;
    }
    if (limit.maxRepeatedPatternExecutions() != QueryBudgetLimit.UNSET) {
      budget.maxRepeatedPatternExecutions(limit.maxRepeatedPatternExecutions());
      limited = true;
    }
    if (limit.maxSlowQueries() != QueryBudgetLimit.UNSET) {
      budget.maxSlowQueries(limit.maxSlowQueries());
      limited = true;
    }
    if (limit.slowQueryThresholdMillis() != QueryBudgetLimit.UNSET) {
      budget.slowQueryThreshold(Duration.ofMillis(limit.slowQueryThresholdMillis()));
    }
    if (limit.maxTotalDurationMillis() != QueryBudgetLimit.UNSET) {
      budget.maxTotalDuration(Duration.ofMillis(limit.maxTotalDurationMillis()));
      limited = true;
    }
    if (!limited) {
      throw new ExtensionConfigurationException(
          "@QueryBudgetLimit needs at least one limit, otherwise the test could never fail");
    }
    return budget.build();
  }

  private static QueryBudgetTemplate template(ExtensionContext context) {
    ClassLoader classLoader = context.getRequiredTestClass().getClassLoader();
    for (QueryBudgetTemplateProvider provider :
        ServiceLoader.load(QueryBudgetTemplateProvider.class, classLoader)) {
      Optional<QueryBudgetTemplate> template = provider.provide(context);
      if (template.isPresent()) {
        return template.get();
      }
    }
    return new QueryBudgetTemplate();
  }
}
