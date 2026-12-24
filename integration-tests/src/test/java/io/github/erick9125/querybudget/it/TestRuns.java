package io.github.erick9125.querybudget.it;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;

/** Runs sample test classes that are expected to fail. */
final class TestRuns {

  private TestRuns() {}

  /** Returns the failure of each test method, or empty if it passed. */
  static Map<String, Optional<Throwable>> run(Class<?> testClass) {
    return EngineTestKit.engine("junit-jupiter")
        .selectors(selectClass(testClass))
        .execute()
        .testEvents()
        .finished()
        .stream()
        .collect(
            Collectors.toMap(
                event -> event.getTestDescriptor().getDisplayName().replaceAll("\\(.*", ""),
                event -> event.getRequiredPayload(TestExecutionResult.class).getThrowable()));
  }
}
