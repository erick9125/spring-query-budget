package io.github.erick9125.querybudget.model;

import io.github.erick9125.querybudget.exceptions.InvalidQueryBudgetException;
import java.time.Duration;
import java.util.Objects;

public final class QueryBudget {

  private final Integer maxQueries;
  private final Integer maxDuplicateQueries;
  private final Integer maxRepeatedPatternExecutions;
  private final Integer maxSlowQueries;
  private final Duration slowQueryThreshold;
  private final Duration maxTotalDuration;

  private QueryBudget(Builder builder) {
    this.maxQueries = builder.maxQueries;
    this.maxDuplicateQueries = builder.maxDuplicateQueries;
    this.maxRepeatedPatternExecutions = builder.maxRepeatedPatternExecutions;
    this.maxSlowQueries = builder.maxSlowQueries;
    this.slowQueryThreshold = builder.slowQueryThreshold;
    this.maxTotalDuration = builder.maxTotalDuration;
  }

  public static Builder builder() {
    return new Builder();
  }

  public Integer maxQueries() {
    return maxQueries;
  }

  public Integer maxDuplicateQueries() {
    return maxDuplicateQueries;
  }

  public Integer maxRepeatedPatternExecutions() {
    return maxRepeatedPatternExecutions;
  }

  public Integer maxSlowQueries() {
    return maxSlowQueries;
  }

  public Duration slowQueryThreshold() {
    return slowQueryThreshold;
  }

  public Duration maxTotalDuration() {
    return maxTotalDuration;
  }

  public boolean hasSlowQueryThreshold() {
    return slowQueryThreshold != null;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof QueryBudget that)) {
      return false;
    }
    return Objects.equals(maxQueries, that.maxQueries)
        && Objects.equals(maxDuplicateQueries, that.maxDuplicateQueries)
        && Objects.equals(maxRepeatedPatternExecutions, that.maxRepeatedPatternExecutions)
        && Objects.equals(maxSlowQueries, that.maxSlowQueries)
        && Objects.equals(slowQueryThreshold, that.slowQueryThreshold)
        && Objects.equals(maxTotalDuration, that.maxTotalDuration);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        maxQueries,
        maxDuplicateQueries,
        maxRepeatedPatternExecutions,
        maxSlowQueries,
        slowQueryThreshold,
        maxTotalDuration);
  }

  @Override
  public String toString() {
    return "QueryBudget{"
        + "maxQueries="
        + maxQueries
        + ", maxDuplicateQueries="
        + maxDuplicateQueries
        + ", maxRepeatedPatternExecutions="
        + maxRepeatedPatternExecutions
        + ", maxSlowQueries="
        + maxSlowQueries
        + ", slowQueryThreshold="
        + slowQueryThreshold
        + ", maxTotalDuration="
        + maxTotalDuration
        + '}';
  }

  public static final class Builder {

    private Integer maxQueries;
    private Integer maxDuplicateQueries;
    private Integer maxRepeatedPatternExecutions;
    private Integer maxSlowQueries;
    private Duration slowQueryThreshold;
    private Duration maxTotalDuration;

    private Builder() {}

    public Builder maxQueries(int maxQueries) {
      this.maxQueries = maxQueries;
      return this;
    }

    public Builder maxDuplicateQueries(int maxDuplicateQueries) {
      this.maxDuplicateQueries = maxDuplicateQueries;
      return this;
    }

    public Builder maxRepeatedPatternExecutions(int maxRepeatedPatternExecutions) {
      this.maxRepeatedPatternExecutions = maxRepeatedPatternExecutions;
      return this;
    }

    public Builder maxSlowQueries(int maxSlowQueries) {
      this.maxSlowQueries = maxSlowQueries;
      return this;
    }

    public Builder slowQueryThreshold(Duration slowQueryThreshold) {
      this.slowQueryThreshold = requireDuration(slowQueryThreshold, "slowQueryThreshold");
      return this;
    }

    public Builder maxTotalDuration(Duration maxTotalDuration) {
      this.maxTotalDuration = requireDuration(maxTotalDuration, "maxTotalDuration");
      return this;
    }

    public QueryBudget build() {
      validateNonNegative(maxQueries, "maxQueries");
      validateNonNegative(maxDuplicateQueries, "maxDuplicateQueries");
      validateNonNegative(maxRepeatedPatternExecutions, "maxRepeatedPatternExecutions");
      validateNonNegative(maxSlowQueries, "maxSlowQueries");
      validateDuration(slowQueryThreshold, "slowQueryThreshold");
      validateDuration(maxTotalDuration, "maxTotalDuration");
      if (maxSlowQueries != null && slowQueryThreshold == null) {
        throw new InvalidQueryBudgetException(
            "maxSlowQueries requires slowQueryThreshold to be configured");
      }
      return new QueryBudget(this);
    }

    private static void validateNonNegative(Integer value, String name) {
      if (value != null && value < 0) {
        throw new InvalidQueryBudgetException(name + " must not be negative");
      }
    }

    private static Duration requireDuration(Duration value, String name) {
      if (value == null) {
        throw new InvalidQueryBudgetException(
            name + " must not be null; omit the call to leave it unconfigured");
      }
      return value;
    }

    private static void validateDuration(Duration value, String name) {
      if (value != null && value.isNegative()) {
        throw new InvalidQueryBudgetException(name + " must not be negative");
      }
    }
  }
}
