package io.github.erick9125.querybudget.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.junit5.QueryBudgetLimit;
import java.util.List;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

class SpringQueryBudgetLimitTest {

  @Test
  void measuresInstrumentedContexts() {
    assertThat(failures(Enabled.class))
        .hasSize(2)
        .allMatch(QueryBudgetExceededException.class::isInstance);
  }

  @Test
  void rejectsContextsThatAreNotInstrumentedEvenIfAnotherOneIs() {
    failures(Enabled.class);

    assertThat(failures(Disabled.class))
        .singleElement()
        .satisfies(
            failure ->
                assertThat(failure)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("query-budget.enabled=true"));
  }

  @Test
  void rejectsContextsWithoutDataSource() {
    failures(Enabled.class);

    assertThat(failures(WithoutDataSource.class))
        .singleElement()
        .satisfies(failure -> assertThat(failure).hasMessageContaining("no DataSource bean"));
  }

  @SpringBootTest(classes = Application.class, properties = "query-budget.enabled=true")
  @QueryBudgetLimit(maxQueries = 1)
  static class Enabled {
    @Autowired DataSource dataSource;

    @Test
    void withinBudget() {
      query(1);
    }

    @Test
    void overBudget() {
      query(2);
    }

    @Nested
    class Inner {
      @Test
      void overBudget() {
        query(2);
      }
    }

    void query(int times) {
      JdbcTemplate jdbc = new JdbcTemplate(dataSource);
      for (int i = 0; i < times; i++) {
        jdbc.execute("SELECT " + i);
      }
    }
  }

  @SpringBootTest(classes = Application.class)
  static class Disabled {
    @Test
    @QueryBudgetLimit(maxQueries = 0)
    void test(@Autowired DataSource dataSource) {
      new JdbcTemplate(dataSource).execute("SELECT 1");
    }
  }

  @SpringBootTest(classes = EmptyApplication.class, properties = "query-budget.enabled=true")
  static class WithoutDataSource {
    @Test
    @QueryBudgetLimit(maxQueries = 0)
    void test() {}
  }

  @Configuration
  @ImportAutoConfiguration(QueryBudgetAutoConfiguration.class)
  static class EmptyApplication {}

  @Configuration
  @EnableAutoConfiguration
  static class Application {
    @Bean
    DataSource dataSource() {
      JdbcDataSource dataSource = new JdbcDataSource();
      dataSource.setURL("jdbc:h2:mem:limit;DB_CLOSE_DELAY=-1");
      return dataSource;
    }
  }

  private static List<Throwable> failures(Class<?> testClass) {
    return EngineTestKit.engine("junit-jupiter")
        .selectors(selectClass(testClass))
        .execute()
        .testEvents()
        .failed()
        .stream()
        .map(event -> event.getRequiredPayload(TestExecutionResult.class))
        .map(result -> result.getThrowable().orElseThrow())
        .toList();
  }
}
