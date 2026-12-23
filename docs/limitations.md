# Limitations

Current core:

- Does not capture JDBC, Hibernate, or Spring Data queries yet
- Does not normalize SQL or fingerprint parameters yet
- Trusts the normalized SQL and parameter fingerprint supplied on each event
- Does not sanitize SQL literals yet
- Does not enforce a capture memory limit yet

Planned `0.1.0` limits:

- `ThreadLocal` capture will not follow work onto other threads
- Nested measurements will be rejected
- `maxQueries` counts JDBC executions, including one count per `executeBatch()`
- Hibernate may delay writes until flush or commit; tests that measure writes
  need an explicit `entityManager.flush()` inside the measured block
- Repeated SQL patterns are a signal, not proof of N+1
