# Contributing

Thanks for your interest in Spring Query Budget.

## Development

Requirements:

- JDK 21+
- Maven Wrapper (`./mvnw`)

Useful commands:

```bash
./mvnw test
./mvnw spotless:apply
./mvnw clean verify
```

## Guidelines

- Keep `query-budget-core` independent of Spring, Hibernate, JDBC, and JUnit
- Do not introduce implicit query budgets
- Do not store raw parameter values on query events
- Prefer synthetic durations in unit tests
- Add tests for behavioral changes

## Pull requests

1. Keep changes focused
2. Include tests for behavioral changes
3. Update docs when guarantees or configuration change
4. Ensure `./mvnw clean verify` passes
