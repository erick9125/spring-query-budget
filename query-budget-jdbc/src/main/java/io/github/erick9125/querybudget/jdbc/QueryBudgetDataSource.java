package io.github.erick9125.querybudget.jdbc;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.proxy.NanoTimeStopwatchFactory;
import net.ttddyy.dsproxy.proxy.ProxyConfig;
import net.ttddyy.dsproxy.support.ProxyDataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;

/** Instruments data sources so their queries can be measured. */
public final class QueryBudgetDataSource {

  private static final AtomicBoolean INSTRUMENTED = new AtomicBoolean();

  private QueryBudgetDataSource() {}

  /**
   * Wraps a data source. Only queries that go through the returned instance are captured.
   *
   * @param name identifies the data source in metrics and reports
   */
  public static DataSource wrap(DataSource dataSource, String name) {
    Objects.requireNonNull(dataSource, "dataSource");
    Objects.requireNonNull(name, "name");
    if (name.isBlank()) {
      throw new IllegalArgumentException("name must not be blank");
    }
    ProxyDataSource proxy =
        ProxyDataSourceBuilder.create(dataSource)
            .name(name)
            .listener(new CapturingQueryListener())
            .build();
    proxy.setProxyConfig(
        ProxyConfig.Builder.from(proxy.getProxyConfig())
            .stopwatchFactory(new NanoTimeStopwatchFactory())
            .build());
    INSTRUMENTED.set(true);
    return proxy;
  }

  static void requireInstrumented() {
    if (!INSTRUMENTED.get()) {
      throw new IllegalStateException(
          "No DataSource is instrumented, so no query would be captured. "
              + "Wrap it with QueryBudgetDataSource.wrap(...).");
    }
  }
}
