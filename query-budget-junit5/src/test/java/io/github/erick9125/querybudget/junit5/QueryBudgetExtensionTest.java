package io.github.erick9125.querybudget.junit5;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import io.github.erick9125.querybudget.exceptions.InvalidQueryBudgetException;
import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.jdbc.QueryBudgetDataSource;
import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtensionConfigurationException;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Events;

class QueryBudgetExtensionTest {

  private static final DataSource DATA_SOURCE = dataSource();

  @Test
  void passesWithinBudgetAndIgnoresFixtures() {
    assertPassed(WithinBudget.class, 1);
  }

  @Test
  void failsTheTestWithTheReport() {
    Throwable failure = singleFailure(OverBudget.class);

    assertThat(failure)
        .isInstanceOf(QueryBudgetExceededException.class)
        .hasMessageContaining("SQL queries\n2 / 1");
  }

  @Test
  void methodAnnotationReplacesTheClassAnnotation() {
    assertPassed(MethodOverridesClass.class, 1);
  }

  @Test
  void classAnnotationAppliesToSubclassesAndNestedClasses() {
    assertThat(singleFailure(Subclass.class)).isInstanceOf(QueryBudgetExceededException.class);
    assertThat(singleFailure(Outer.class)).isInstanceOf(QueryBudgetExceededException.class);
  }

  @Test
  void eachInvocationHasItsOwnBudget() {
    Events tests = run(Invocations.class);

    tests.assertStatistics(statistics -> statistics.started(8).succeeded(5).failed(3));
    assertThat(failures(tests)).allMatch(QueryBudgetExceededException.class::isInstance);
  }

  @Test
  void measuresTestsThatRunOnATimeoutThread() {
    assertThat(singleFailure(SeparateThreadTimeout.class))
        .isInstanceOf(QueryBudgetExceededException.class);
  }

  @Test
  void keepsTheOriginalFailureAndAbortion() {
    Events tests = run(OriginalOutcome.class);

    tests.assertStatistics(statistics -> statistics.failed(1).aborted(1));
    assertThat(failures(tests)).singleElement().isInstanceOf(IOException.class);
  }

  @Test
  void rejectsAnnotationsThatCouldNeverFail() {
    assertThat(failures(run(WithoutLimits.class)))
        .hasSize(2)
        .allSatisfy(
            failure ->
                assertThat(failure)
                    .isInstanceOf(ExtensionConfigurationException.class)
                    .hasMessageContaining("at least one limit"));
  }

  @Test
  void rejectsInvalidLimits() {
    assertThat(failures(run(InvalidLimits.class)))
        .hasSize(2)
        .allMatch(InvalidQueryBudgetException.class::isInstance);
  }

  @Test
  void providersCanRejectTestsThatCannotBeMeasured() {
    assertThat(singleFailure(NotMeasurable.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("not instrumented");
  }

  static class WithinBudget {
    @BeforeEach
    @AfterEach
    void fixture() throws SQLException {
      query(5);
    }

    @Test
    @QueryBudgetLimit(maxQueries = 1)
    void test() throws SQLException {
      query(1);
    }
  }

  static class OverBudget {
    @Test
    @QueryBudgetLimit(maxQueries = 1)
    void test() throws SQLException {
      query(2);
    }
  }

  @QueryBudgetLimit(maxQueries = 0, maxDuplicateQueries = 0)
  static class MethodOverridesClass {
    @Test
    @QueryBudgetLimit(maxQueries = 2)
    void test() throws SQLException {
      query(2);
    }
  }

  @QueryBudgetLimit(maxQueries = 0)
  abstract static class Base {}

  static class Subclass extends Base {
    @Test
    void test() throws SQLException {
      query(1);
    }
  }

  @QueryBudgetLimit(maxQueries = 0)
  static class Outer {
    @Nested
    class Inner {
      @Test
      void test() throws SQLException {
        query(1);
      }
    }
  }

  @QueryBudgetLimit(maxQueries = 1)
  static class Invocations {
    @RepeatedTest(3)
    void repeated() throws SQLException {
      query(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void parameterized(int queries) throws SQLException {
      query(queries);
    }

    @TestFactory
    Stream<DynamicTest> dynamic() {
      return Stream.of(1, 2)
          .map(queries -> DynamicTest.dynamicTest("queries " + queries, () -> query(queries)));
    }
  }

  static class SeparateThreadTimeout {
    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    @QueryBudgetLimit(maxQueries = 0)
    void test() throws SQLException {
      query(1);
    }
  }

  @QueryBudgetLimit(maxQueries = 0)
  static class OriginalOutcome {
    @Test
    void fails() throws Exception {
      query(1);
      throw new IOException("original");
    }

    @Test
    void aborts() throws SQLException {
      query(1);
      assumeTrue(false);
    }
  }

  static class WithoutLimits {
    @Test
    @QueryBudgetLimit
    void empty() {}

    @Test
    @QueryBudgetLimit(slowQueryThresholdMillis = 10)
    void onlyThreshold() {}
  }

  static class InvalidLimits {
    @Test
    @QueryBudgetLimit(maxQueries = -2)
    void negative() {}

    @Test
    @QueryBudgetLimit(maxSlowQueries = 0)
    void slowQueriesWithoutThreshold() {}
  }

  static class NotMeasurable {
    @Test
    @QueryBudgetLimit(maxQueries = 0)
    void test() {}
  }

  public static final class RejectingProvider implements QueryBudgetTemplateProvider {
    @Override
    public Optional<QueryBudgetTemplate> provide(ExtensionContext context) {
      if (context.getRequiredTestClass() == NotMeasurable.class) {
        throw new IllegalStateException("not instrumented");
      }
      return Optional.empty();
    }
  }

  private static void assertPassed(Class<?> testClass, int tests) {
    run(testClass).assertStatistics(statistics -> statistics.started(tests).succeeded(tests));
  }

  private static Throwable singleFailure(Class<?> testClass) {
    List<Throwable> failures = failures(run(testClass));
    assertThat(failures).hasSize(1);
    return failures.getFirst();
  }

  private static List<Throwable> failures(Events tests) {
    return tests.failed().stream()
        .map(event -> event.getRequiredPayload(TestExecutionResult.class))
        .map(result -> result.getThrowable().orElseThrow())
        .toList();
  }

  private static Events run(Class<?> testClass) {
    return EngineTestKit.engine("junit-jupiter")
        .selectors(selectClass(testClass))
        .execute()
        .testEvents();
  }

  private static DataSource dataSource() {
    JdbcDataSource h2 = new JdbcDataSource();
    h2.setURL("jdbc:h2:mem:junit;DB_CLOSE_DELAY=-1");
    return QueryBudgetDataSource.wrap(h2, "primary");
  }

  private static void query(int times) throws SQLException {
    try (Connection connection = DATA_SOURCE.getConnection();
        Statement statement = connection.createStatement()) {
      for (int i = 0; i < times; i++) {
        statement.execute("SELECT " + i);
      }
    }
  }
}
