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

`query-budget-core` works on `QueryEvent` values and has no dependencies. It does not
open connections, inspect Hibernate, or run assertions by itself.

`query-budget-jdbc` wraps a `DataSource` with
[datasource-proxy](https://github.com/jdbc-observations/datasource-proxy), turns each
execution into a `QueryEvent`, and exposes `QueryBudgetTemplate`. No type from that
library is part of the public API, so capture can be replaced without affecting users.

`query-budget-junit5` measures annotated test methods with `QueryBudgetTemplate`. It is
compiled against JUnit 5 and does not depend on Spring. Frameworks supply their own
template, or reject tests that cannot be measured, with a `QueryBudgetTemplateProvider`
registered through `ServiceLoader`.

`query-budget-spring-boot-starter` instruments `DataSource` beans and implements that
provider: each Spring test uses the template of its own context, and is rejected when
that context is not instrumented. It is compiled against the oldest supported Spring
Boot line, and leaves Spring as a provided dependency.
