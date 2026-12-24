package io.github.erick9125.querybudget.spring;

import io.github.erick9125.querybudget.jdbc.CaptureOptions;
import io.github.erick9125.querybudget.jdbc.QueryBudgetTemplate;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** Instruments the data sources of the application when {@code query-budget.enabled=true}. */
@AutoConfiguration
@ConditionalOnClass(DataSource.class)
@ConditionalOnProperty(prefix = "query-budget", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(QueryBudgetProperties.class)
public class QueryBudgetAutoConfiguration {

  @Bean
  static DataSourceInstrumentation queryBudgetDataSourceInstrumentation() {
    return new DataSourceInstrumentation();
  }

  @Bean
  @ConditionalOnMissingBean
  QueryBudgetTemplate queryBudgetTemplate(QueryBudgetProperties properties) {
    QueryBudgetProperties.Capture capture = properties.capture();
    return new QueryBudgetTemplate(
        new CaptureOptions(capture.includeFailedQueries(), capture.maxEvents()));
  }
}
