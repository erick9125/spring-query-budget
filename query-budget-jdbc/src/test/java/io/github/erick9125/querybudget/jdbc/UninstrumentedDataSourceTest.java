package io.github.erick9125.querybudget.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

/** Runs in a separate JVM because instrumentation is tracked per JVM. */
class UninstrumentedDataSourceTest {

  @Test
  void refusesToMeasureWithoutAnInstrumentedDataSource() throws Exception {
    Process process =
        new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp",
                System.getProperty("java.class.path"),
                Main.class.getName())
            .redirectErrorStream(true)
            .start();
    String output = new String(process.getInputStream().readAllBytes());

    assertThat(process.waitFor(30, TimeUnit.SECONDS)).isTrue();
    assertThat(output).contains("No DataSource is instrumented");
    assertThat(process.exitValue()).isEqualTo(1);
  }

  @Test
  void rejectsBlankNames() {
    assertThatThrownBy(() -> QueryBudgetDataSource.wrap(new JdbcDataSource(), " "))
        .isInstanceOf(IllegalArgumentException.class);
  }

  static final class Main {
    public static void main(String[] arguments) {
      new QueryBudgetTemplate().measure(() -> {});
    }
  }
}
