# Spring Query Budget

Pruebas de regresión de rendimiento de bases de datos para Spring Boot.

Spring Query Budget permite definir y hacer cumplir presupuestos de consultas
durante las pruebas automatizadas, detectando consultas excesivas, duplicados
exactos, patrones SQL repetidos y operaciones lentas antes de producción.

> **English docs:** [README.md](README.md)

Este repositorio contiene por ahora el **motor de análisis** (`query-budget-core`) y la **captura JDBC** (`query-budget-jdbc`). La auto-configuración de Spring Boot y la integración con JUnit 5 llegan en hitos posteriores.

## Por qué existe

Una prueba funcional puede pasar aunque el acceso a datos ya sea demasiado caro. Un `findAll()` seguido de `order.getCustomer().getName()` puede disparar un N+1 y seguir devolviendo la lista correcta.

## Estado actual

`QueryBudgetTemplate` mide las consultas que un bloque de código ejecuta a través de un `DataSource` instrumentado, y evalúa presupuestos inmutables:

- cantidad de consultas
- duplicados exactos
- ejecuciones de patrones repetidos
- consultas lentas
- duración total

Los límites no configurados no se evalúan. Cero es un límite válido. No hay presupuestos implícitos.

## Instalación

Todavía no hay artefacto publicado. Construye el proyecto con:

```bash
./mvnw clean verify
```

## Licencia

[MIT](LICENSE)
