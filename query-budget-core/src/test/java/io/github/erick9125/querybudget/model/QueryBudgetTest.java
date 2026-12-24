package io.github.erick9125.querybudget.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.erick9125.querybudget.exceptions.InvalidQueryBudgetException;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class QueryBudgetTest {

  @Test
  void unconfiguredLimitsRemainUnset() {
    QueryBudget budget = QueryBudget.builder().build();

    assertThat(budget.maxQueries()).isNull();
    assertThat(budget.maxDuplicateQueries()).isNull();
    assertThat(budget.maxRepeatedPatternExecutions()).isNull();
    assertThat(budget.maxSlowQueries()).isNull();
    assertThat(budget.slowQueryThreshold()).isNull();
    assertThat(budget.maxTotalDuration()).isNull();
  }

  @Test
  void zeroIsAValidLimit() {
    QueryBudget budget =
        QueryBudget.builder()
            .maxQueries(0)
            .maxDuplicateQueries(0)
            .maxRepeatedPatternExecutions(0)
            .maxSlowQueries(0)
            .slowQueryThreshold(Duration.ZERO)
            .maxTotalDuration(Duration.ZERO)
            .build();

    assertThat(budget.maxQueries()).isZero();
    assertThat(budget.maxDuplicateQueries()).isZero();
    assertThat(budget.maxRepeatedPatternExecutions()).isZero();
    assertThat(budget.maxSlowQueries()).isZero();
    assertThat(budget.slowQueryThreshold()).isEqualTo(Duration.ZERO);
    assertThat(budget.maxTotalDuration()).isEqualTo(Duration.ZERO);
  }

  @Test
  void rejectsNegativeQueryLimits() {
    assertThatThrownBy(() -> QueryBudget.builder().maxQueries(-1).build())
        .isInstanceOf(InvalidQueryBudgetException.class)
        .hasMessageContaining("maxQueries");
    assertThatThrownBy(() -> QueryBudget.builder().maxDuplicateQueries(-1).build())
        .isInstanceOf(InvalidQueryBudgetException.class);
    assertThatThrownBy(() -> QueryBudget.builder().maxRepeatedPatternExecutions(-1).build())
        .isInstanceOf(InvalidQueryBudgetException.class);
    assertThatThrownBy(
            () ->
                QueryBudget.builder()
                    .maxSlowQueries(-1)
                    .slowQueryThreshold(Duration.ofMillis(10))
                    .build())
        .isInstanceOf(InvalidQueryBudgetException.class);
  }

  @Test
  void rejectsNegativeDurations() {
    assertThatThrownBy(
            () -> QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(-1)).build())
        .isInstanceOf(InvalidQueryBudgetException.class)
        .hasMessageContaining("slowQueryThreshold");
    assertThatThrownBy(() -> QueryBudget.builder().maxTotalDuration(Duration.ofNanos(-1)).build())
        .isInstanceOf(InvalidQueryBudgetException.class)
        .hasMessageContaining("maxTotalDuration");
  }

  @Test
  void rejectsSlowQueryLimitWithoutThreshold() {
    assertThatThrownBy(() -> QueryBudget.builder().maxSlowQueries(0).build())
        .isInstanceOf(InvalidQueryBudgetException.class)
        .hasMessageContaining("slowQueryThreshold");
  }

  @Test
  void allowsThresholdWithoutSlowQueryLimit() {
    QueryBudget budget = QueryBudget.builder().slowQueryThreshold(Duration.ofMillis(100)).build();

    assertThat(budget.hasSlowQueryThreshold()).isTrue();
    assertThat(budget.maxSlowQueries()).isNull();
  }

  @Test
  void rejectsNullDurations() {
    assertThatThrownBy(() -> QueryBudget.builder().slowQueryThreshold(null))
        .isInstanceOf(InvalidQueryBudgetException.class)
        .hasMessageContaining("slowQueryThreshold");
    assertThatThrownBy(() -> QueryBudget.builder().maxTotalDuration(null))
        .isInstanceOf(InvalidQueryBudgetException.class)
        .hasMessageContaining("maxTotalDuration");
  }
}
