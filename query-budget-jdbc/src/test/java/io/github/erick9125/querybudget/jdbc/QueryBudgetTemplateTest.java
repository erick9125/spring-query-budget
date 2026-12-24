package io.github.erick9125.querybudget.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.erick9125.querybudget.exceptions.QueryBudgetExceededException;
import io.github.erick9125.querybudget.model.QueryBudget;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryReport;
import io.github.erick9125.querybudget.model.QueryType;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QueryBudgetTemplateTest {

  private static final String BY_ID = "SELECT name FROM customers WHERE id = ?";

  private final QueryBudgetTemplate template = new QueryBudgetTemplate();
  private DataSource rawDataSource;
  private DataSource dataSource;

  @BeforeEach
  void createSchema() throws SQLException {
    JdbcDataSource h2 = new JdbcDataSource();
    h2.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
    rawDataSource = h2;
    dataSource = QueryBudgetDataSource.wrap(h2, "primary");
    execute(dataSource, "CREATE TABLE customers (id INT, name VARCHAR(50), data VARBINARY(50))");
    execute(dataSource, "INSERT INTO customers (id, name) VALUES (1, 'a'), (2, 'b'), (3, 'c')");
  }

  @Test
  void returnsTheResultWhenWithinBudget() throws SQLException {
    String name = template.assertWithin(maxQueries(1), () -> findName(dataSource, 1));

    assertThat(name).isEqualTo("a");
  }

  @Test
  void failsWithTheReportWhenTheBudgetIsExceeded() {
    QueryBudget budget = QueryBudget.builder().maxRepeatedPatternExecutions(2).build();

    assertThatExceptionOfType(QueryBudgetExceededException.class)
        .isThrownBy(() -> template.assertWithin(budget, () -> findNames(1, 2, 3)))
        .withMessageContaining("Repeated pattern executions\n3 / 2")
        .withMessageContaining("Possible N+1 query pattern detected.\n" + BY_ID)
        .satisfies(
            exception ->
                assertThat(exception.report().metrics().repeatedPatterns().getFirst())
                    .satisfies(
                        pattern -> {
                          assertThat(pattern.dataSourceName()).isEqualTo("primary");
                          assertThat(pattern.uniqueParameterSets()).isEqualTo(3);
                        }));
  }

  @Test
  void measuresWithoutThrowing() throws SQLException {
    QueryReport<Void> report = template.measure(maxQueries(0), () -> findNames(1, 1));

    assertThat(report.passed()).isFalse();
    assertThat(report.metrics().queryCount()).isEqualTo(2);
    assertThat(report.metrics().duplicateQueries()).isEqualTo(1);
    assertThat(report.metrics().queriesByType()).containsEntry(QueryType.SELECT, 2L);
    assertThat(report.metrics().totalDuration()).isPositive().isLessThan(Duration.ofMinutes(1));
  }

  @Test
  void ignoresQueriesOutsideTheMeasurement() throws SQLException {
    findNames(1, 2);
    QueryReport<Void> report = template.measure(() -> findNames(1));
    findNames(1, 2);

    assertThat(report.metrics().queryCount()).isEqualTo(1);
    assertThat(template.measure(() -> {}).metrics().queryCount()).isZero();
  }

  @Test
  void propagatesTheOriginalExceptionAndCleansUp() throws SQLException {
    IOException failure = new IOException("boom");

    assertThatThrownBy(
            () ->
                template.assertWithin(
                    maxQueries(0),
                    () -> {
                      findNames(1);
                      throw failure;
                    }))
        .isSameAs(failure);
    assertThat(template.measure(() -> findNames(1)).metrics().queryCount()).isEqualTo(1);
  }

  @Test
  void rejectsNestedMeasurementsAndCleansUp() throws SQLException {
    assertThatThrownBy(() -> template.measure(() -> template.measure(() -> findNames(1))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Nested");
    assertThat(template.measure(() -> findNames(1)).metrics().queryCount()).isEqualTo(1);
  }

  @Test
  void failsInsteadOfTruncatingWhenThereAreTooManyEvents() throws SQLException {
    QueryBudgetTemplate limited = new QueryBudgetTemplate(new CaptureOptions(true, 2));

    assertThat(limited.measure(() -> findNames(1, 2)).metrics().queryCount()).isEqualTo(2);
    assertThatThrownBy(() -> limited.measure(() -> findNames(1, 2, 3)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("more than 2 queries");
  }

  @Test
  void countsABatchAsOneExecution() throws SQLException {
    QueryMetrics metrics =
        template
            .measure(
                () -> {
                  try (Connection connection = dataSource.getConnection();
                      PreparedStatement insert =
                          connection.prepareStatement("INSERT INTO customers (id) VALUES (?)")) {
                    for (int id = 10; id < 15; id++) {
                      insert.setInt(1, id);
                      insert.addBatch();
                    }
                    insert.executeBatch();
                    insert.executeBatch();
                  }
                })
            .metrics();

    assertThat(metrics.queryCount()).isEqualTo(1);
    assertThat(metrics.queriesByType()).containsEntry(QueryType.INSERT, 1L);
  }

  @Test
  void countsAStatementBatchAsOneExecution() throws SQLException {
    QueryMetrics metrics =
        template
            .measure(
                () -> {
                  try (Connection connection = dataSource.getConnection();
                      Statement statement = connection.createStatement()) {
                    statement.addBatch("UPDATE customers SET name = 'x' WHERE id = 1");
                    statement.addBatch("DELETE FROM customers WHERE id = 2");
                    statement.executeBatch();
                  }
                })
            .metrics();

    assertThat(metrics.queryCount()).isEqualTo(1);
    assertThat(metrics.queriesByType()).containsEntry(QueryType.OTHER, 1L);
  }

  @Test
  void countsFailedQueriesUnlessExcluded() throws SQLException {
    QueryAction<SQLException> action =
        () ->
            assertThatThrownBy(() -> execute(dataSource, "SELECT * FROM missing"))
                .isInstanceOf(SQLException.class);

    QueryMetrics included = template.measure(action).metrics();
    QueryMetrics excluded =
        new QueryBudgetTemplate(new CaptureOptions(false, 10)).measure(action).metrics();

    assertThat(included.queryCount()).isEqualTo(1);
    assertThat(included.failedQueries()).isEqualTo(1);
    assertThat(excluded.queryCount()).isZero();
  }

  @Test
  void recordsStackedProxiesOnceWithTheInnermostName() throws SQLException {
    DataSource outer = QueryBudgetDataSource.wrap(dataSource, "routing");

    QueryReport<Void> report =
        template.measure(
            () -> {
              findName(outer, 1);
              findName(outer, 2);
            });

    assertThat(report.metrics().queryCount()).isEqualTo(2);
    assertThat(report.metrics().repeatedPatterns().getFirst().dataSourceName())
        .isEqualTo("primary");
  }

  @Test
  void separatesDuplicatesByDataSource() throws SQLException {
    DataSource replica = QueryBudgetDataSource.wrap(rawDataSource, "replica");

    QueryMetrics metrics =
        template
            .measure(
                () -> {
                  findName(dataSource, 1);
                  findName(replica, 1);
                })
            .metrics();

    assertThat(metrics.queryCount()).isEqualTo(2);
    assertThat(metrics.duplicateQueries()).isZero();
  }

  @Test
  void comparesNullTypedAndStreamParameters() throws SQLException {
    String sql = "UPDATE customers SET name = ?, data = ? WHERE id = 1";

    QueryMetrics nulls =
        template
            .measure(
                () -> {
                  for (int i = 0; i < 2; i++) {
                    update(
                        sql,
                        statement -> {
                          statement.setNull(1, Types.VARCHAR);
                          statement.setObject(2, new byte[] {1}, Types.VARBINARY);
                        });
                  }
                })
            .metrics();
    QueryMetrics streams =
        template
            .measure(
                () -> {
                  for (int i = 0; i < 2; i++) {
                    update(
                        sql,
                        statement -> {
                          statement.setString(1, "a");
                          statement.setBinaryStream(2, new ByteArrayInputStream(new byte[] {1}));
                        });
                  }
                })
            .metrics();

    assertThat(nulls.duplicateQueries()).isEqualTo(1);
    assertThat(streams.duplicateQueries()).isZero();
  }

  @Test
  void treatsPlainAndPreparedStatementsAsTheSameQuery() throws SQLException {
    QueryMetrics metrics =
        template
            .measure(
                () -> {
                  execute(dataSource, "SELECT 1");
                  update("SELECT  1", statement -> {});
                })
            .metrics();

    assertThat(metrics.duplicateQueries()).isEqualTo(1);
  }

  @Test
  void isolatesConcurrentMeasurements() {
    CyclicBarrier barrier = new CyclicBarrier(2);

    CompletableFuture<Long> first =
        CompletableFuture.supplyAsync(() -> countWithBarrier(barrier, 1, 2, 3));
    CompletableFuture<Long> second =
        CompletableFuture.supplyAsync(() -> countWithBarrier(barrier, 1));

    assertThat(first.join()).isEqualTo(3);
    assertThat(second.join()).isEqualTo(1);
  }

  private long countWithBarrier(CyclicBarrier barrier, int... ids) {
    try {
      return template
          .measure(
              () -> {
                barrier.await();
                findNames(ids);
                barrier.await();
              })
          .metrics()
          .queryCount();
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static QueryBudget maxQueries(int limit) {
    return QueryBudget.builder().maxQueries(limit).build();
  }

  private void findNames(int... ids) throws SQLException {
    for (int id : ids) {
      findName(dataSource, id);
    }
  }

  private static String findName(DataSource dataSource, int id) throws SQLException {
    try (Connection connection = dataSource.getConnection();
        PreparedStatement statement = connection.prepareStatement(BY_ID)) {
      statement.setInt(1, id);
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getString(1);
      }
    }
  }

  private static void execute(DataSource dataSource, String sql) throws SQLException {
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement()) {
      statement.execute(sql);
    }
  }

  private void update(String sql, Binder binder) throws SQLException {
    try (Connection connection = dataSource.getConnection();
        PreparedStatement statement = connection.prepareStatement(sql)) {
      binder.bind(statement);
      statement.execute();
    }
  }

  private interface Binder {
    void bind(PreparedStatement statement) throws SQLException;
  }
}
