package io.github.erick9125.querybudget.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryPattern;
import io.github.erick9125.querybudget.spring.QueryBudgetAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(classes = TwoDataSourcesTest.Config.class)
class TwoDataSourcesTest extends PostgresTest {

  @Autowired QueryBudgetTemplate queryBudget;
  @Autowired HikariDataSource primary;
  @Autowired HikariDataSource replica;

  @Test
  void separatesTheSameQueryByDataSource() {
    QueryMetrics metrics =
        queryBudget
            .measure(
                () -> {
                  new JdbcTemplate(primary).execute("SELECT 1");
                  new JdbcTemplate(replica).execute("SELECT 1");
                  new JdbcTemplate(replica).execute("SELECT 1");
                })
            .metrics();

    assertThat(metrics.queryCount()).isEqualTo(3);
    assertThat(metrics.duplicateQueries()).isEqualTo(1);
    assertThat(metrics.repeatedPatterns())
        .extracting(QueryPattern::dataSourceName)
        .containsExactly("replica");
  }

  @Configuration
  @ImportAutoConfiguration(QueryBudgetAutoConfiguration.class)
  static class Config {

    @Bean
    HikariDataSource primary() {
      return postgres();
    }

    @Bean
    HikariDataSource replica() {
      return postgres();
    }

    private static HikariDataSource postgres() {
      return DataSourceBuilder.create()
          .type(HikariDataSource.class)
          .url(POSTGRES.getJdbcUrl())
          .username(POSTGRES.getUsername())
          .password(POSTGRES.getPassword())
          .build();
    }
  }
}
