package io.github.erick9125.querybudget.it;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.junit5.QueryBudgetLimit;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** The slice annotations moved to other packages in Spring Boot 4. */
class TestSlicesTest {

  @Test
  void measuresDataJpaTests() {
    assertMeasured(JpaSlice.class);
  }

  @Test
  void measuresJdbcTests() {
    assertMeasured(JdbcSlice.class);
  }

  private static void assertMeasured(Class<?> slice) {
    Map<String, Optional<Throwable>> results = TestRuns.run(slice);

    assertThat(results).containsOnlyKeys("within", "exceeded");
    assertThat(results.get("within")).isEmpty();
    assertThat(results.get("exceeded")).get().isInstanceOf(QueryBudgetExceededException.class);
  }

  @DataJpaTest(properties = "spring.test.database.replace=none")
  @QueryBudgetLimit(maxQueries = 1)
  static class JpaSlice extends PostgresTest {

    @Autowired CustomerRepository customers;

    @Test
    void within() {
      customers.count();
    }

    @Test
    void exceeded() {
      customers.count();
      customers.findAll();
    }
  }

  @JdbcTest(properties = "spring.test.database.replace=none")
  @QueryBudgetLimit(maxQueries = 1)
  static class JdbcSlice extends PostgresTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void within() {
      jdbc.execute("SELECT 1");
    }

    @Test
    void exceeded() {
      jdbc.execute("SELECT 1");
      jdbc.execute("SELECT 2");
    }
  }
}
