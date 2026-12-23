# Changelog

## Unreleased

### Added

- Multi-module Maven repository with `query-budget-core`
- Immutable `QueryBudget`, `QueryEvent`, `QueryMetrics`, `QueryPattern`, `QueryReport`, and budget violations
- Deterministic metric calculation for query count, exact duplicates, repeated patterns, slow queries, and durations
- `BudgetEvaluator` with no implicit default limits
- Human-readable query budget reports
- Unit tests, Spotless, JaCoCo, Maven Enforcer, and GitHub Actions CI

### Fixed

- `BudgetEvaluator` rejects metrics calculated without the budget `slowQueryThreshold` instead of silently passing `maxSlowQueries`
