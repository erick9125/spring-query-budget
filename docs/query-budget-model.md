# Query budget model

## Limits

A `QueryBudget` evaluates only the limits that were configured.

| Limit | Compared against |
|---|---|
| `maxQueries` | Observed JDBC executions |
| `maxDuplicateQueries` | Extra executions after the first identical query |
| `maxRepeatedPatternExecutions` | Executions of the largest repeated SQL pattern |
| `maxSlowQueries` | Queries whose duration is `>= slowQueryThreshold` |
| `maxTotalDuration` | Sum of captured query durations |

Zero is a valid limit. An empty operation with `maxQueries(0)` passes.

## Fingerprints

```text
Exact fingerprint   = normalized SQL + parameter fingerprint
Pattern fingerprint = normalized SQL
```

Five identical executions produce four duplicate queries.

## Durations

Internal violation values for `TOTAL_DURATION_EXCEEDED` use nanoseconds.
Reports render milliseconds, including fractions such as `50.4 ms`.

## Evaluation

`BudgetEvaluator` returns violations. It does not throw when a limit is exceeded. Assertion helpers can
wrap a failed `QueryReport` in `QueryBudgetExceededException`, which extends
`AssertionError`.

When `maxSlowQueries` is configured, the metrics must have been calculated with the
same `slowQueryThreshold` as the budget. Otherwise `BudgetEvaluator` throws
`IllegalArgumentException` instead of reporting a misleading pass.
