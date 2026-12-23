# Architecture

Spring Query Budget is split so the budget engine can be tested without a database
or a Spring context.

## Modules

| Module | Responsibility |
|---|---|
| `query-budget-core` | Models, analysis, metrics, evaluation, reporting |
| `query-budget-jdbc` | Query capture and measurement sessions |
| `query-budget-spring-boot-starter` | Auto-configuration and Spring service API |
| `query-budget-junit5` | Declarative annotations and the JUnit extension |
| `integration-tests` | Hibernate, PostgreSQL, and N+1 scenarios |

## Current boundary

`query-budget-core` accepts `QueryEvent` values that already contain normalized SQL
and a parameter fingerprint. It does not open connections, inspect Hibernate, or
run assertions by itself.

Instrumentation stays behind a future listener:

```java
public interface QueryEventListener {
    void onQueryExecuted(QueryEvent event);
}
```

That keeps capture replaceable without rewriting budget evaluation.
