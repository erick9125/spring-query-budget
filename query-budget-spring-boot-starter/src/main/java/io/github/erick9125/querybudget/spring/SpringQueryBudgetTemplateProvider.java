package io.github.erick9125.querybudget.spring;

import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import io.github.erick9125.querybudget.junit5.QueryBudgetTemplateProvider;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.util.ClassUtils;

/**
 * Uses the template of the application context of each Spring test.
 *
 * <p>Tests whose own context is not instrumented are rejected, even if another context in the same
 * JVM is.
 */
public final class SpringQueryBudgetTemplateProvider implements QueryBudgetTemplateProvider {

  private static final boolean SPRING_TEST_PRESENT =
      ClassUtils.isPresent(
          "org.springframework.test.context.junit.jupiter.SpringExtension",
          SpringQueryBudgetTemplateProvider.class.getClassLoader());

  @Override
  public Optional<QueryBudgetTemplate> provide(ExtensionContext context) {
    if (!SPRING_TEST_PRESENT || !SpringTests.isSpringTest(context.getRequiredTestClass())) {
      return Optional.empty();
    }
    return Optional.of(SpringTests.template(context));
  }

  /** Keeps references to spring-test out of the outer class, where it may be missing. */
  private static final class SpringTests {

    static boolean isSpringTest(Class<?> testClass) {
      Class<?> current = testClass;
      while (current != null) {
        boolean usesSpring =
            AnnotationSupport.findRepeatableAnnotations(current, ExtendWith.class).stream()
                .flatMap(extendWith -> Arrays.stream(extendWith.value()))
                .anyMatch(SpringExtension.class::equals);
        if (usesSpring) {
          return true;
        }
        current = Modifier.isStatic(current.getModifiers()) ? null : current.getEnclosingClass();
      }
      return false;
    }

    static QueryBudgetTemplate template(ExtensionContext context) {
      ApplicationContext application = SpringExtension.getApplicationContext(context);
      QueryBudgetTemplate template =
          application.getBeanProvider(QueryBudgetTemplate.class).getIfAvailable();
      if (template == null) {
        throw new IllegalStateException(
            "The application context of this test has no QueryBudgetTemplate, so its queries would "
                + "not be captured. Set query-budget.enabled=true in the test configuration.");
      }
      if (BeanFactoryUtils.beanNamesForTypeIncludingAncestors(application, DataSource.class).length
          == 0) {
        throw new IllegalStateException(
            "The application context of this test has no DataSource bean, so no query would be "
                + "captured.");
      }
      return template;
    }
  }
}
