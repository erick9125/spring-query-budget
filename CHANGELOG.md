# Changelog

## 0.1.0 - 2026-12-28

### Added

- Multi-module Maven repository with `query-budget-core`
- Immutable `QueryBudget`, `QueryEvent`, `QueryMetrics`, `QueryPattern`, `QueryReport`, and budget violations
- Deterministic metric calculation for query count, exact duplicates, repeated patterns, slow queries, and durations
- `BudgetEvaluator` with no implicit default limits
- Human-readable query budget reports
- Unit tests, Spotless, JaCoCo, Maven Enforcer, and GitHub Actions CI
- SQL normalization, query type detection, literal masking, and keyed parameter fingerprints
- Duplicates and repeated patterns are tracked per data source
- `query-budget-jdbc`: `QueryBudgetDataSource`, `QueryBudgetTemplate`, and per-thread capture sessions
- `query-budget-junit5`: `@QueryBudgetLimit` for JUnit 5 and 6
- `query-budget-spring-boot-starter`: auto-configuration for Spring Boot 3.5 and 4, enabled with `query-budget.enabled=true`
- Integration tests with Hibernate and PostgreSQL on Spring Boot 3.5, 4.1, and 4.2
- Signed releases on Maven Central, with sources and Javadoc

### Fixed

- `BudgetEvaluator` rejects metrics calculated without the budget `slowQueryThreshold` instead of silently passing `maxSlowQueries`
- Durations in reports and violations keep sub-millisecond precision, so a small overrun no longer renders as `50 ms / 50 ms`
- `QueryMetrics.queriesByType()` iterates in `QueryType` declaration order
- `QueryBudgetExceededException` can be serialized; `report()` is `null` after deserialization
- The release workflow fails when the tag does not match the project version, and pins its actions by commit SHA
- `QueryBudget.Builder` rejects null durations instead of silently leaving the limit unconfigured
- `mvnw` keeps LF line endings on Windows checkouts
- README describes the current scope and shows a real report
