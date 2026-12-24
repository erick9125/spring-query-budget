package io.github.erick9125.querybudget.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryPattern;
import io.github.erick9125.querybudget.model.QueryType;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class HibernateBudgetTest extends PostgresTest {

  @Autowired QueryBudgetTemplate queryBudget;
  @Autowired OrderService service;
  @Autowired CustomerRepository customers;
  @Autowired EntityManager entityManager;
  @Autowired TransactionTemplate transaction;

  @BeforeEach
  void createOrders() {
    service.deleteAll();
    service.placeOrders(3);
  }

  @Test
  void detectsNPlusOne() {
    QueryBudget budget =
        QueryBudget.builder().maxQueries(2).maxRepeatedPatternExecutions(1).build();

    assertThatExceptionOfType(QueryBudgetExceededException.class)
        .isThrownBy(() -> queryBudget.assertWithin(budget, () -> service.customerNamesLazily()))
        .withMessageContaining("SQL queries\n4 / 2")
        .withMessageContaining("Repeated pattern executions\n3 / 1")
        .withMessageContaining("Possible N+1 query pattern detected.")
        .withMessageContaining("Executed 3 times on data source dataSource")
        .satisfies(
            exception -> {
              QueryMetrics metrics = exception.report().metrics();
              assertThat(metrics.duplicateQueries()).isZero();
              QueryPattern pattern = metrics.repeatedPatterns().getFirst();
              assertThat(pattern.normalizedSql()).contains("from customer");
              assertThat(pattern.uniqueParameterSets()).isEqualTo(3);
            });
  }

  @Test
  void acceptsTheJoinFetchFix() {
    QueryBudget budget =
        QueryBudget.builder().maxQueries(1).maxRepeatedPatternExecutions(0).build();

    List<String> names =
        queryBudget.assertWithin(budget, () -> service.customerNamesWithJoinFetch());

    assertThat(names).containsExactlyInAnyOrder("customer-0", "customer-1", "customer-2");
  }

  @Test
  void detectsDuplicatesAcrossPersistenceContexts() {
    Long id = customers.findAll().getFirst().getId();

    QueryMetrics metrics =
        measure(
            () -> {
              customers.findById(id);
              customers.findById(id);
            });

    assertThat(metrics.queryCount()).isEqualTo(2);
    assertThat(metrics.duplicateQueries()).isEqualTo(1);
  }

  @Test
  void countsAHibernateBatchOnce() {
    QueryMetrics metrics =
        measure(
            () ->
                transaction.executeWithoutResult(
                    status -> {
                      for (int i = 0; i < 20; i++) {
                        customers.save(new Customer("batch-" + i));
                      }
                    }));

    assertThat(metrics.queriesByType()).containsEntry(QueryType.INSERT, 1L);
    assertThat(customers.count()).isEqualTo(23);
  }

  @Test
  void countsWritesOnlyAfterFlush() {
    transaction.executeWithoutResult(
        status -> {
          QueryMetrics pending = measure(() -> customers.save(new Customer("pending")));
          QueryMetrics flushed = measure(() -> entityManager.flush());

          assertThat(pending.queriesByType()).containsEntry(QueryType.INSERT, 0L);
          assertThat(flushed.queriesByType()).containsEntry(QueryType.INSERT, 1L);
          status.setRollbackOnly();
        });
  }

  @Test
  void countsFailedQueries() {
    QueryMetrics metrics =
        measure(
            () ->
                assertThatThrownBy(() -> customers.save(invalidCustomer()))
                    .isInstanceOf(DataIntegrityViolationException.class));

    assertThat(metrics.failedQueries()).isEqualTo(1);
  }

  @Test
  void startsEveryMeasurementEmpty() {
    long first = measure(() -> service.customerNamesLazily()).queryCount();
    long second = measure(() -> service.customerNamesLazily()).queryCount();

    assertThat(first).isEqualTo(4);
    assertThat(second).isEqualTo(4);
  }

  private static Customer invalidCustomer() {
    // Longer than the default VARCHAR(255), so PostgreSQL rejects the insert.
    return new Customer("x".repeat(300));
  }

  private QueryMetrics measure(Runnable action) {
    return queryBudget.measure(() -> action.run()).metrics();
  }
}
