# Spring Query Budget

Pruebas de regresión de rendimiento de bases de datos para Spring Boot.

Spring Query Budget permite definir y hacer cumplir presupuestos de consultas
durante las pruebas automatizadas, detectando consultas excesivas, duplicados
exactos, patrones SQL repetidos y operaciones lentas antes de producción.

> **English docs:** [README.md](README.md)

**Estado:** la `0.1.0` es la primera versión pública, probada con Hibernate y PostgreSQL en Spring Boot 3.5, 4.1 y 4.2. Hasta la `1.0.0`, las versiones menores pueden cambiar la API.

La guía completa está en el [README en inglés](README.md).

## Por qué existe

Una prueba funcional puede pasar aunque el acceso a datos ya sea demasiado caro. Un `findAll()` seguido de `order.getCustomer().getName()` puede disparar un N+1 y seguir devolviendo la lista correcta.

## Qué mide

`QueryBudgetTemplate` mide las consultas que un bloque de código ejecuta a través de un `DataSource` instrumentado, y evalúa presupuestos inmutables:

- cantidad de consultas
- duplicados exactos
- ejecuciones de patrones repetidos
- consultas lentas
- duración total

Los límites no configurados no se evalúan. Cero es un límite válido. No hay presupuestos implícitos.

## Instalación

```xml
<dependency>
    <groupId>io.github.erick9125</groupId>
    <artifactId>query-budget-spring-boot-starter</artifactId>
    <version>0.1.0</version>
    <scope>test</scope>
</dependency>
```

Requiere Java 21 o superior.

## Inicio rápido

Activa la instrumentación solo en los tests, por ejemplo en `src/test/resources/application-test.yml`:

```yaml
query-budget:
  enabled: true
```

Declara el presupuesto en el test:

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

Si se ejecutan más de cinco consultas, el test falla con un reporte.

En tests `@Transactional`, termina el `@BeforeEach` con `entityManager.flush()` y `entityManager.clear()`. Sin `clear()`, las entidades ya cargadas pueden ocultar un N+1.

## Licencia

[MIT](LICENSE)
