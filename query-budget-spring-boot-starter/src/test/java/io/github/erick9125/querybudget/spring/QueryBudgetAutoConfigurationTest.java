package io.github.erick9125.querybudget.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import io.github.erick9125.querybudget.jdbc.CaptureOptions;
import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryPattern;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

class QueryBudgetAutoConfigurationTest {

  private static final String URL = "jdbc:h2:mem:starter;DB_CLOSE_DELAY=-1";

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(QueryBudgetAutoConfiguration.class));
  private final ApplicationContextRunner enabled =
      runner.withPropertyValues("query-budget.enabled=true");

  @Test
  void isDisabledByDefault() {
    HikariDataSource dataSource = hikari();

    runner
        .withBean("dataSource", HikariDataSource.class, () -> dataSource)
        .run(
            context -> {
              assertThat(context).doesNotHaveBean(QueryBudgetTemplate.class);
              assertThat(context.getBean(DataSource.class)).isSameAs(dataSource);
            });
  }

  @Test
  void keepsTheDataSourceClassAndLifecycle() {
    HikariDataSource original = hikari();

    enabled
        .withBean("ordersDataSource", HikariDataSource.class, () -> original)
        .run(
            context -> {
              HikariDataSource dataSource = context.getBean(HikariDataSource.class);

              assertThat(repeatedPattern(context, dataSource).dataSourceName())
                  .isEqualTo("ordersDataSource");
              assertThat(dataSource.getJdbcUrl()).isEqualTo(URL);
              assertThat(dataSource.getHikariPoolMXBean()).isNotNull();
              assertThat(dataSource.unwrap(HikariDataSource.class)).isNotNull();
            });

    assertThat(original.isClosed()).isTrue();
  }

  @Test
  void instrumentsClassesThatCannotBeExtended() {
    assertInstrumented(DataSource.class, QueryBudgetAutoConfigurationTest::h2);
    assertInstrumented(
        EmbeddedDatabase.class,
        () ->
            new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true)
                .build());
    assertInstrumented(DataSource.class, FinalMethodDataSource::new);
    assertInstrumented(DataSource.class, () -> new SingleConnectionDataSource(URL, true));
  }

  @Test
  void separatesSeveralDataSources() {
    enabled
        .withBean("primary", DataSource.class, QueryBudgetAutoConfigurationTest::h2)
        .withBean("replica", DataSource.class, QueryBudgetAutoConfigurationTest::h2)
        .run(
            context -> {
              JdbcTemplate primary = new JdbcTemplate(context.getBean("primary", DataSource.class));
              JdbcTemplate replica = new JdbcTemplate(context.getBean("replica", DataSource.class));

              QueryMetrics metrics =
                  measure(
                      context,
                      () -> {
                        primary.execute("SELECT 1");
                        replica.execute("SELECT 1");
                      });

              assertThat(metrics.queryCount()).isEqualTo(2);
              assertThat(metrics.duplicateQueries()).isZero();
            });
  }

  @Test
  void countsRoutedQueriesOnceWithTheTargetName() {
    enabled
        .withBean("target", DataSource.class, QueryBudgetAutoConfigurationTest::h2)
        .withBean("routing", RoutingDataSource.class)
        .run(
            context -> {
              QueryPattern pattern =
                  repeatedPattern(context, context.getBean(RoutingDataSource.class));

              assertThat(pattern.dataSourceName()).isEqualTo("target");
              assertThat(pattern.executions()).isEqualTo(2);
            });
  }

  @Test
  void appliesCaptureProperties() {
    ApplicationContextRunner withDataSource =
        enabled.withBean("dataSource", DataSource.class, QueryBudgetAutoConfigurationTest::h2);

    withDataSource
        .withPropertyValues(
            "query-budget.capture.max-events=1",
            "query-budget.capture.include-failed-queries=false")
        .run(
            context -> {
              JdbcTemplate jdbc = new JdbcTemplate(context.getBean(DataSource.class));

              assertThat(
                      measure(
                              context,
                              () ->
                                  assertThatThrownBy(() -> jdbc.execute("SELECT * FROM missing"))
                                      .isNotNull())
                          .queryCount())
                  .isZero();
              assertThatThrownBy(() -> repeatedPattern(context, context.getBean(DataSource.class)))
                  .hasMessageContaining("more than 1 queries");
            });
    withDataSource
        .withPropertyValues("query-budget.capture.max-events=0")
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("maxEvents must be at least 1"));
  }

  @Test
  void backsOffWhenTheApplicationDefinesATemplate() {
    QueryBudgetTemplate custom = new QueryBudgetTemplate(CaptureOptions.defaults());

    enabled
        .withBean("custom", QueryBudgetTemplate.class, () -> custom)
        .run(context -> assertThat(context).getBean(QueryBudgetTemplate.class).isSameAs(custom));
  }

  private <T extends DataSource> void assertInstrumented(Class<T> type, Supplier<T> dataSource) {
    enabled
        .withBean("dataSource", type, dataSource)
        .run(
            context ->
                assertThat(repeatedPattern(context, context.getBean(type)).executions())
                    .isEqualTo(2));
  }

  private static QueryPattern repeatedPattern(ApplicationContext context, DataSource dataSource) {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    QueryMetrics metrics =
        measure(
            context,
            () -> {
              jdbc.queryForObject("SELECT CAST(? AS INT)", Integer.class, 1);
              jdbc.queryForObject("SELECT CAST(? AS INT)", Integer.class, 2);
            });
    assertThat(metrics.repeatedPatterns()).hasSize(1);
    return metrics.repeatedPatterns().getFirst();
  }

  private static QueryMetrics measure(ApplicationContext context, Runnable action) {
    return context.getBean(QueryBudgetTemplate.class).measure(() -> action.run()).metrics();
  }

  private static HikariDataSource hikari() {
    HikariDataSource dataSource = new HikariDataSource();
    dataSource.setJdbcUrl(URL);
    return dataSource;
  }

  private static DataSource h2() {
    JdbcDataSource dataSource = new JdbcDataSource();
    dataSource.setURL(URL);
    return dataSource;
  }

  static class FinalMethodDataSource extends AbstractDataSource {
    private final DataSource delegate = h2();

    @Override
    public final Connection getConnection() throws SQLException {
      return delegate.getConnection();
    }

    @Override
    public final Connection getConnection(String username, String password) throws SQLException {
      return delegate.getConnection(username, password);
    }
  }

  static class RoutingDataSource extends AbstractRoutingDataSource {
    RoutingDataSource(DataSource target) {
      setTargetDataSources(Map.of("target", target));
      setDefaultTargetDataSource(target);
    }

    @Override
    protected Object determineCurrentLookupKey() {
      return "target";
    }
  }
}
