package io.github.erick9125.querybudget.analysis;

import io.github.erick9125.querybudget.model.QueryEvent;
import io.github.erick9125.querybudget.model.QueryMetrics;
import io.github.erick9125.querybudget.model.QueryPattern;
import io.github.erick9125.querybudget.model.QueryType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class QueryMetricsCalculator {

  public QueryMetrics calculate(List<QueryEvent> events) {
    return calculate(events, null);
  }

  public QueryMetrics calculate(List<QueryEvent> events, Duration slowQueryThreshold) {
    Objects.requireNonNull(events, "events");
    if (slowQueryThreshold != null && slowQueryThreshold.isNegative()) {
      throw new IllegalArgumentException("slowQueryThreshold must not be negative");
    }

    Map<QueryType, Long> queriesByType = new EnumMap<>(QueryType.class);
    for (QueryType type : QueryType.values()) {
      queriesByType.put(type, 0L);
    }

    Map<String, Integer> exactCounts = new HashMap<>();
    Map<String, PatternAccumulator> patterns = new HashMap<>();

    long successfulQueries = 0L;
    long failedQueries = 0L;
    long slowQueries = 0L;
    Duration totalDuration = Duration.ZERO;
    Duration maxDuration = Duration.ZERO;

    for (QueryEvent event : events) {
      Objects.requireNonNull(event, "event");
      queriesByType.merge(event.type(), 1L, Long::sum);
      if (event.successful()) {
        successfulQueries++;
      } else {
        failedQueries++;
      }

      Duration duration = event.duration();
      totalDuration = totalDuration.plus(duration);
      if (duration.compareTo(maxDuration) > 0) {
        maxDuration = duration;
      }
      if (slowQueryThreshold != null && duration.compareTo(slowQueryThreshold) >= 0) {
        slowQueries++;
      }

      exactCounts.merge(event.exactFingerprint(), 1, Integer::sum);
      patterns
          .computeIfAbsent(event.patternFingerprint(), key -> new PatternAccumulator(event))
          .add(event);
    }

    long duplicateQueries = 0L;
    for (int count : exactCounts.values()) {
      if (count > 1) {
        duplicateQueries += count - 1L;
      }
    }

    List<QueryPattern> repeatedPatterns = new ArrayList<>();
    for (PatternAccumulator accumulator : patterns.values()) {
      if (accumulator.executions >= 2) {
        repeatedPatterns.add(accumulator.toPattern());
      }
    }
    repeatedPatterns.sort(
        Comparator.comparingLong(QueryPattern::executions)
            .reversed()
            .thenComparing(QueryPattern::fingerprint));

    long queryCount = events.size();
    Duration averageDuration =
        queryCount == 0L ? Duration.ZERO : totalDuration.dividedBy(queryCount);

    return new QueryMetrics(
        queryCount,
        successfulQueries,
        failedQueries,
        duplicateQueries,
        slowQueries,
        totalDuration,
        averageDuration,
        maxDuration,
        queriesByType,
        repeatedPatterns,
        slowQueryThreshold);
  }

  private static final class PatternAccumulator {
    private final QueryEvent first;
    private final Set<String> parameterSets = new HashSet<>();
    private long executions;
    private Duration totalDuration = Duration.ZERO;
    private Duration maxDuration = Duration.ZERO;

    private PatternAccumulator(QueryEvent first) {
      this.first = first;
    }

    private void add(QueryEvent event) {
      executions++;
      parameterSets.add(event.parameterFingerprint());
      totalDuration = totalDuration.plus(event.duration());
      if (event.duration().compareTo(maxDuration) > 0) {
        maxDuration = event.duration();
      }
    }

    private QueryPattern toPattern() {
      return new QueryPattern(
          first.patternFingerprint(),
          first.dataSourceName(),
          first.normalizedSql(),
          first.type(),
          executions,
          parameterSets.size(),
          totalDuration,
          maxDuration);
    }
  }
}
