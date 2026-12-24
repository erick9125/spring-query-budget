# Spring Query Budget

Database performance regression testing for Spring Boot.

Spring Query Budget helps developers define and enforce
database query budgets during automated tests, identifying
excessive queries, exact duplicates, repeated SQL patterns,
and slow database operations before they reach production.

It integrates with Spring Boot, JDBC, Hibernate, and JUnit
without requiring changes to application repositories
or business logic.

> **Spanish docs:** [README.es.md](README.es.md)

> **Status:** feature complete and tested against Hibernate and PostgreSQL, but `0.1.0` is not published yet.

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

Available now:

| Feature | Behavior |
|---|---|
| Query count budget | Fail when observed executions exceed `maxQueries` |
| Exact duplicate detection | Same normalized SQL and same parameter fingerprint |
| Repeated pattern detection | Same normalized SQL with different parameter fingerprints |
| Slow query detection | Count executions at or above a configured threshold |
| Total duration budget | Sum of captured query durations |
| JDBC capture | Measure the queries a block of code runs through an instrumented `DataSource` |
| JUnit integration | Declare a budget with `@QueryBudgetLimit` |
| Spring Boot starter | Instrument every `DataSource` bean of the test context |
| Measurement without assertions | Compute metrics independently of pass/fail |
| SQL analysis | Normalize SQL, detect its type, and fingerprint parameters |
| Human-readable reports | Render budget results without exposing parameter values |

## Installation

The published starter is not on Maven Central yet. Until `0.1.0` is released, build the core locally:

```bash
./mvnw clean verify
```

Coordinates reserved for the first public release:

```xml
<dependency>
    <groupId>io.github.erick9125</groupId>
    <artifactId>query-budget-spring-boot-starter</artifactId>
    <version>0.1.0</version>
    <scope>test</scope>
</dependency>
```

The Maven `groupId` uses the GitHub namespace `io.github.erick9125`. Confirm Central Portal namespace ownership before publishing.

## Quick Start

Enable instrumentation in a test profile, such as `src/test/resources/application-test.yml`:

```yaml
query-budget:
  enabled: true
```

Then declare a budget on the test:

```java
@SpringBootTest
@ActiveProfiles("test")
class OrderServiceTest {

    @Autowired OrderService orderService;

    @Test
    @QueryBudgetLimit(maxQueries = 5)
    void loadsOrders() {
        orderService.findAll();
    }
}
```

Or inject `QueryBudgetTemplate` and assert a budget around one operation:

```java
queryBudget.assertWithin(
    QueryBudget.builder()
        .maxQueries(5)
        .build(),
    () -> orderService.findAll()
);
```

When the budget is exceeded, `assertWithin` throws `QueryBudgetExceededException`, an `AssertionError` whose message is the report. Otherwise it returns the value of the operation.

Without Spring, use `query-budget-jdbc` or `query-budget-junit5` and wrap the data source yourself:

```java
DataSource dataSource = QueryBudgetDataSource.wrap(originalDataSource, "primary");
QueryBudgetTemplate queryBudget = new QueryBudgetTemplate();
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

`measure` returns a `QueryReport` instead of failing:

```java
QueryReport<List<Order>> report = queryBudget.measure(budget, () -> orderService.findAll());

report.passed();
report.metrics().queryCount();
report.violations();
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

## JUnit Integration

```java
@Test
@QueryBudgetLimit(maxQueries = 5, maxRepeatedPatternExecutions = 2)
void loadsOrders() {
    orderService.findAll();
}
```

- Only the test method is measured, not `@BeforeEach`, `@AfterEach`, migrations, or application startup.
- On a class, the annotation applies to every test, including subclasses and `@Nested` classes. A method annotation replaces it completely.
- Each repetition, parameterized invocation, and dynamic test has its own budget. The body of a `@TestFactory` method is not measured, only the tests it returns.
- An annotation without any limit is an error, because the test could never fail.
- `assertWithin` and `measure` cannot be used inside an annotated test: nested measurements are rejected.

The same artifact works with JUnit 5 and JUnit 6.

### Transactional tests

In a `@Transactional` test, `@BeforeEach` shares the transaction and the persistence context of the test. Detach the fixture before the measured code runs:

```java
@BeforeEach
void createOrders() {
    // save entities
    entityManager.flush();
    entityManager.clear();
}
```

Without `flush()`, pending writes of the fixture are counted as part of the test. Without `clear()`, entities that are already loaded can **hide an N+1**.

## Spring Boot Configuration

Instrumentation is disabled by default. Add the starter with `test` scope and enable it only in tests.

| Property | Default | Meaning |
|---|---|---|
| `query-budget.enabled` | `false` | Instrument the `DataSource` beans |
| `query-budget.capture.include-failed-queries` | `true` | Count executions that threw an exception |
| `query-budget.capture.max-events` | `10000` | Executions per measurement; exceeding it fails the test |

- Each `DataSource` bean is identified by its bean name. Beans keep their class, such as `HikariDataSource`, unless it is final.
- `@DataJpaTest`, `@JdbcTest`, `@DataJdbcTest`, and `@JooqTest` include the auto-configuration.
- A Spring test annotated with `@QueryBudgetLimit` fails if its own context is not instrumented.
- Connections obtained by unwrapping the bean, for example with `dataSource.unwrap(...)`, are not captured.

## JDBC Batch Semantics

`maxQueries` counts observed JDBC executions. One `executeBatch()` call is one execution, even when the batch contains many statements. That counter is not a measurement of network round trips.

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

Measurements are isolated per thread, and nested measurements are rejected. Work on other threads is not captured: `@Async`, `CompletableFuture`, separate executors, or reactive pipelines. See [docs/concurrency.md](docs/concurrency.md).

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
- JUnit 5.11 and 6.1
- Spring Boot 3.5, 4.1, and 4.2, with Hibernate and PostgreSQL
- Maven Wrapper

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
