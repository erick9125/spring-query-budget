# Spring Query Budget

Database performance regression testing for Spring Boot.

Spring Query Budget helps developers define and enforce
database query budgets during automated tests, identifying
excessive queries, exact duplicates, repeated SQL patterns,
and slow database operations before they reach production.

The goal is to integrate with Spring Boot, JDBC, Hibernate, and JUnit 5
without requiring changes to application repositories
or business logic.

> **Spanish docs:** [README.es.md](README.es.md)

This repository currently contains the **core analysis engine** (`query-budget-core`). JDBC capture, Spring Boot auto-configuration, and JUnit 5 integration land in later milestones.

## Why Spring Query Budget?

Functional tests can pass while the database access pattern is already too expensive.

```java
List<Order> orders = orderRepository.findAll();

for (Order order : orders) {
    order.getCustomer().getName();
}
```

Depending on Hibernate configuration, that loop can emit one query for the orders and one extra query per customer. The assertion on the returned list still succeeds. Query budgets turn that silent cost into a failing test.

## Features

Available in the current core:

| Feature | Behavior |
|---|---|
| Query count budget | Fail when observed executions exceed `maxQueries` |
| Exact duplicate detection | Same normalized SQL and same parameter fingerprint |
| Repeated pattern detection | Same normalized SQL with different parameter fingerprints |
| Slow query detection | Count executions at or above a configured threshold |
| Total duration budget | Sum of captured query durations |
| Measurement without assertions | Compute metrics independently of pass/fail |
| SQL analysis | Normalize SQL, detect its type, and fingerprint parameters |
| Human-readable reports | Render budget results without exposing parameter values |

Coming next: JDBC `DataSource` instrumentation, capture isolation, Spring Boot starter, and JUnit 5.

## Installation

The published starter is not on Maven Central yet. Until `0.1.0` is released, build the core locally:

```bash
./mvnw clean verify
```

Coordinates reserved for the first public release:

```xml
<dependency>
    <groupId>io.github.erick9125</groupId>
    <artifactId>spring-query-budget-starter</artifactId>
    <version>0.1.0</version>
    <scope>test</scope>
</dependency>
```

The Maven `groupId` uses the GitHub namespace `io.github.erick9125`. Confirm Central Portal namespace ownership before publishing.

## Quick Start

The Spring Boot API below is the intended consumer experience. It is not wired yet; the current module evaluates already captured events.

```java
queryBudget.assertWithin(
    QueryBudget.builder()
        .maxQueries(5)
        .build(),
    () -> orderService.findAll()
);
```

## Query Budgets

A budget is immutable. Unconfigured limits are not evaluated. Zero is a valid limit. Negative values, negative durations, and null durations are rejected.

```java
QueryBudget budget =
    QueryBudget.builder()
        .maxQueries(10)
        .maxDuplicateQueries(0)
        .maxRepeatedPatternExecutions(3)
        .slowQueryThreshold(Duration.ofMillis(100))
        .maxSlowQueries(0)
        .maxTotalDuration(Duration.ofMillis(500))
        .build();
```

`maxSlowQueries` requires `slowQueryThreshold`. There are no implicit default budgets.

## Measuring Without Assertions

Callers will be able to collect a `QueryReport` and inspect metrics without failing the test. The core already separates metric calculation from budget evaluation:

```java
QueryMetrics metrics = calculator.calculate(events, budget.slowQueryThreshold());
List<BudgetViolation> violations = evaluator.evaluate(budget, metrics);
QueryReport<List<Order>> report = new QueryReport<>(orders, metrics, violations);
```

## Duplicate Query Detection

Exact duplicates share data source, normalized SQL, **and** parameter fingerprint:

```text
SELECT * FROM customers WHERE id = ?
-- fingerprint for id=10

SELECT * FROM customers WHERE id = ?
-- fingerprint for id=10
```

Five identical executions count as **four** duplicates.

## Repeated Query Patterns

A repeated pattern shares data source and normalized SQL, and may use different parameters:

```text
SELECT * FROM customers WHERE id = ?
-- id=10
-- id=20
-- id=30
```

`maxRepeatedPatternExecutions` compares against the largest repeated pattern. A repeated pattern can indicate N+1, but it is not confirmation by itself.

## Slow Queries

A query is slow when its duration is greater than or equal to `slowQueryThreshold`. Unit tests use synthetic `Duration` values rather than wall-clock timing.

## JUnit 5 Integration

Declarative budgets such as `@QueryBudgetLimit` are planned. They will wrap only the test method, not fixture setup, migrations, or application startup.

## Spring Boot Configuration

Instrumentation will stay disabled by default and activate explicitly in the test profile:

```yaml
spring:
  query-budget:
    enabled: true
    capture:
      include-failed-queries: true
    reporting:
      include-parameter-values: false
```

## JDBC Batch Semantics

`maxQueries` will count observed JDBC executions. One `executeBatch()` call is one execution, even when the batch contains many statements. That counter is not a measurement of network round trips.

## Query Reports

```text
Query Budget Report
Failed

SQL queries
6 / 5

Exact duplicates
0

Repeated pattern executions
5 / 3

Slow queries
0

Total query duration
23 ms


2 budget violations
SQL queries: 6 / 5
Repeated pattern executions: 5 / 3

Possible N+1 query pattern detected.
SELECT * FROM customers WHERE id = ?
Executed 5 times on data source primary
```

Duration violations store nanoseconds internally and render milliseconds in reports, including fractions such as `50.4 ms`.

## Concurrency and Isolation

Capture sessions will isolate measurements per thread. Nested measurements will be rejected in `0.1.0`. `ThreadLocal` will not automatically propagate to `@Async`, `CompletableFuture`, separate executors, or reactive pipelines.

## Security

Parameter values are not stored on `QueryEvent`. Reports mask SQL literals and never print parameter fingerprints.

## Architecture

```text
query-budget-core          models, analysis, evaluation, reporting
query-budget-jdbc          capture, sessions, DataSource proxy
query-budget-spring-boot-starter
query-budget-junit5
integration-tests
```

The core does not depend on Spring, Hibernate, JDBC, or JUnit.

## Benchmarks

JMH results will be published only after they are executed. No estimated overhead numbers are claimed here.

## Compatibility

Verified so far:

- Java 21
- Maven Wrapper

Spring Boot 3.x support will be declared only after the starter and integration tests exist.

## Limitations

See [docs/limitations.md](docs/limitations.md).

## Roadmap

1. Core domain
2. SQL analysis
3. Budget evaluation
4. JDBC instrumentation
5. Capture isolation
6. Spring Boot integration
7. JUnit 5 integration
8. Integration tests
9. Benchmarks and security
10. Release `0.1.0`

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[MIT](LICENSE)
