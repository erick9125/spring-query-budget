package io.github.erick9125.querybudget.it;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.junit5.QueryBudgetLimit;
import jakarta.persistence.EntityManager;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

class QueryBudgetLimitTest {

  @Test
  void enforcesAnnotatedBudgets() {
    assertOnlyLazyLoadingFails(Orders.class);
  }

  @Test
  void enforcesAnnotatedBudgetsInTransactionalTests() {
    assertOnlyLazyLoadingFails(TransactionalOrders.class);
  }

  private static void assertOnlyLazyLoadingFails(Class<?> testClass) {
    Map<String, Optional<Throwable>> results = TestRuns.run(testClass);

    assertThat(results).containsOnlyKeys("lazy", "joinFetch");
    assertThat(results.get("joinFetch")).isEmpty();
    assertThat(results.get("lazy"))
        .get()
        .isInstanceOf(QueryBudgetExceededException.class)
        .extracting(Throwable::getMessage)
        .asString()
        .contains("SQL queries\n4 / 1", "Possible N+1 query pattern detected.");
  }

  @SpringBootTest
  @QueryBudgetLimit(maxQueries = 1)
  static class Orders extends PostgresTest {

    @Autowired OrderService service;

    @BeforeEach
    void createOrders() {
      service.deleteAll();
      service.placeOrders(3);
    }

    @Test
    void lazy() {
      assertThat(service.customerNamesLazily()).hasSize(3);
    }

    @Test
    void joinFetch() {
      assertThat(service.customerNamesWithJoinFetch()).hasSize(3);
    }
  }

  @Transactional
  static class TransactionalOrders extends Orders {

    @Autowired EntityManager entityManager;

    /**
     * The fixture shares the transaction of the test. Without flush, its inserts would run inside
     * the measured method. Without clear, its cached entities would hide the N+1.
     */
    @BeforeEach
    void detachFixture() {
      entityManager.flush();
      entityManager.clear();
    }

    // Spring ignores a class-level @Transactional on test methods inherited from a superclass.
    @Test
    @Override
    void lazy() {
      super.lazy();
    }

    @Test
    @Override
    void joinFetch() {
      super.joinFetch();
    }
  }
}
