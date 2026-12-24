# Limitations

Capture:

- Queries on other threads are not captured. See [concurrency.md](concurrency.md)
- Nested measurements are rejected
- Only queries that go through the instrumented `DataSource` are seen
- `maxQueries` counts JDBC executions. Each non-empty `executeBatch()` counts once
- Durations cover the JDBC execution, not reading the `ResultSet`
- Hibernate may delay writes until flush or commit; tests that measure writes
  need an explicit `entityManager.flush()` inside the measured block
- In `@Transactional` tests, call `flush()` and `clear()` at the end of the fixture.
  Otherwise its writes are counted in the test, and its cached entities can hide an N+1

Analysis:

- `IN` lists of different lengths are different patterns
- Duplicates that bind streams or driver-specific objects are not detected
- Repeated SQL patterns are a signal, not proof of N+1

JUnit:

- The body of a `@TestFactory` method is not measured, only the dynamic tests it returns
- Without the Spring Boot starter, the check for an instrumented `DataSource` covers the
  whole JVM, not each test class

Spring Boot:

- Only `DataSource` beans are instrumented, not data sources created outside the context
- Connections obtained by unwrapping a `DataSource` bean are not captured
- Spring tests are recognized by `@ExtendWith(SpringExtension.class)`, directly or through
  annotations such as `@SpringBootTest`. With other registration styles, only the JVM-wide
  check applies
