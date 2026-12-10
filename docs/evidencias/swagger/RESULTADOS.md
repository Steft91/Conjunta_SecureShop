# Resultados de las evidencias Swagger — Órdenes

**Fecha de ejecución:** 2026-12-10 (15:41–15:42 UTC)
**Rama:** `integration/ordenes-seguras` en el commit `72e2379`
**Swagger:** `http://localhost:8088/api/v1/orders/swagger-ui/index.html` (a través del API Gateway)

## Preparación

1. `docker compose down -v` y `docker compose up --build -d --wait`, desde bases vacías.
2. Seeds en el orden del README: `users` (`node dist/database/seed.js`) y `products` (`python -m app.db.seed`).
3. Cuentas de demostración del seed: `mgomez` y `lcastro` (CLIENTE) y `amendoza` (OPERADOR).
4. Las tablas `orders`, `order_items` y `audit_events` estaban vacías al iniciar (0 filas).
5. Cada operación se ejecutó en Swagger UI con *Authorize → bearerAuth*. Antes de cada captura, el token se reemplazó por `<token-oculto>` en toda la página, y se comprobó que no quedara en el HTML.
6. En los rechazos se contaron las filas de `orders` y `order_items` antes y después de la solicitud.

## Resultados

| # | Evidencia | Prueba | Esperado | Resultado obtenido | Filas `orders`/`order_items` antes → después | PASS/FAIL |
|---|---|---|---|---|---|---|
| 01 | [01-creacion-valida.png](01-creacion-valida.png) | `POST /api/v1/orders` como `mgomez`, 2 × PROD-002 | `201` y `PENDING` | `201`, `status: PENDING`, total 51.80 (2 × 25.90) | 0/0 → 1/1 | PASS |
| 02 | [02-sin-autorizacion.png](02-sin-autorizacion.png) | `POST /api/v1/orders` sin *Authorize* | `401` sin filas | `401`, cuerpo vacío | 1/1 → 1/1 | PASS |
| 03 | [03-datos-invalidos.png](03-datos-invalidos.png) | `quantity: 0` | `400/422` sin filas | `400`, `fieldErrors.items[0].quantity` | 1/1 → 1/1 | PASS |
| 04 | [04-precio-manipulado.png](04-precio-manipulado.png) | PROD-003 con `unitPrice: 0.01`, `productSku: "FALSO"`, `productName: "Manipulado"`, cantidad 3 | Se rechaza o se sustituye por catálogo | `201`; el servidor sustituyó los datos por los del catálogo: `unitPrice 65.00`, `productSku PROD-003`, `productName Teclado Mecánico`, total 195.00 | 1/1 → 2/2 (orden válida con precio oficial) | PASS |
| 05 | [05-consulta-orden-ajena.png](05-consulta-orden-ajena.png) | `GET /api/v1/orders/{id}` como `lcastro` sobre la orden 01 de `mgomez` | `403/404` | `403 Forbidden`, sin datos de la orden | 2/2 → 2/2 | PASS |
| 06 | [06-producto-inexistente.png](06-producto-inexistente.png) | Orden con un producto válido y uno inexistente | `422` sin orden parcial | `422`, "El producto no existe o no está disponible" | 2/2 → 2/2 (no se guardó el ítem válido) | PASS |
| 07 | [07-dependencia-no-disponible.png](07-dependencia-no-disponible.png) | `docker compose stop products` y `POST /api/v1/orders` | `503` | `503`, "El servicio de productos no está disponible temporalmente" | 2/2 → 2/2 | PASS |
| 08 | [08-limite-de-solicitudes.png](08-limite-de-solicitudes.png) | `amendoza` hace 60 solicitudes a `GET /api/v1/orders/user/{userId}` en el mismo minuto (todas `200`) y luego la 61.ª en Swagger | `429` | `429 Too Many Requests`; otra cuenta (`mgomez`) siguió recibiendo `200` en ese momento | Sin cambios (consulta) | PASS |
| 09 | [09-estado-inicial-pendiente.png](09-estado-inicial-pendiente.png) | Creación con `"status": "COMPLETED"` y `"total": 0.01` en el cuerpo | Queda `PENDING` o se rechaza | `201`, `status: PENDING`, total 89.99 (precio de catálogo de PROD-005) | 2/2 → 3/3 | PASS |
| 10 | [10-auditoria.png](10-auditoria.png) | Consulta de `audit_events` y búsqueda en `docker compose logs` de orders, users, products y gateway | Auditoría sin secretos | 3 eventos `order.created` con cuenta, orden, correlación y fecha. 0 de 3 tokens usados encontrados en logs o auditoría, 0 encabezados `Bearer <valor>` y 0 apariciones de la contraseña de demostración | Final: 3/3 | PASS |
| 11 | [11-integridad-rollback-jpa.png](11-integridad-rollback-jpa.png) | `OrderIntegrityIntegrationTest` intenta guardar un ítem con `quantity = 0` | Error de integridad y cero órdenes persistidas | `Check constraint violation`; la prueba terminó `BUILD SUCCESS` sin filas parciales | Base H2 aislada: 0 filas persistidas | PASS |
| 12 | [12-creacion-valida-para-check.png](12-creacion-valida-para-check.png) | Creación válida de una orden con PROD-002 | `201` y `PENDING` | Orden creada con precio oficial del catálogo | 0/0 → 1/1 | PASS |
| 13 | [13-check-directo-mysql.png](13-check-directo-mysql.png) | `order/scripts/verify-constraints.sql` con `quantity = 0` | MySQL rechaza el registro y no aumenta `order_items` | `ERROR 3819 (HY000): Check constraint 'order_items_chk_1' is violated`; `items_antes = 1`, `items_despues = 1` | 1 → 1 | PASS |
| 14 | [14-acceso-orden-ajena-auditoria.png](14-acceso-orden-ajena-auditoria.png) | `lcastro` consulta una orden de otra cuenta con `X-Request-Id` | `403` y evento `order.access-denied` | `403 Forbidden`; evento registrado con actor y correlación | Sin cambios | PASS |
| 15 | [15-timeout-productos.png](15-timeout-productos.png) | Product Service detenido durante `POST /orders` | `503` sin nueva orden | `503 Service Unavailable`; `orders` conservó el conteo | 1 → 1 | PASS |
| 16 | [16-creacion-sin-permiso.png](16-creacion-sin-permiso.png) | Cuenta `cvega` autenticada sin roles activos intenta crear | `403` sin nueva orden | `403 Forbidden`; el conteo permaneció igual | 1 → 1 | PASS |
| 17 | [17-timeout-dependencia-lenta.png](17-timeout-dependencia-lenta.png) | Dependencia de prueba responde después de 3 segundos | `503` dentro del timeout de 1 segundo | `503 Service Unavailable` antes de recibir la respuesta lenta | Sin nueva fila | PASS |

Estado final de la base: `orders = 3`, `order_items = 3`, `audit_events = 3`. Corresponden a las tres creaciones exitosas (01, 04 y 09); ningún rechazo dejó filas parciales.

## Cambio previo necesario

Antes de esta ejecución, Swagger devolvía `401` por el gateway: el interceptor de seguridad cubría también `swagger-ui` y `v3/api-docs`, y OpenAPI no declaraba el esquema Bearer. Además, con Product Service detenido, la creación respondía `500`. Ambos problemas se corrigieron en el commit `72e2379` (`fix(ordenes): habilitar Swagger con Bearer y responder 503 si Productos falla`), y la ejecución documentada aquí se hizo sobre ese commit.

## Observaciones (no alteran el resultado de las pruebas)

- **401 y 429 sin cuerpo.** El interceptor responde solo con el código; las demás respuestas usan el formato `ApiError`.
- **Campos de servidor ignorados, no rechazados.** En la prueba 04 los campos monetarios enviados se sustituyen por los del catálogo, y en la 09 el `status`/`total` enviados se ignoran. La guía acepta ambos comportamientos; la matriz STRIDE (T-02/T-03) propone además responder `422`.
- **Correlación de auditoría.** El `correlation_id` de los eventos se genera en el servidor (UUID aleatorio) en lugar de tomarse del `X-Request-Id` de la solicitud.
- **Prueba 05 histórica.** La captura original no generó un evento `order.access-denied`; la prueba 14 repitió el caso después de la corrección y sí dejó el evento esperado.
- **Identificadores en binario.** `audit_events.actor_id` y `order_id` se almacenan como `BINARY(36)`; para leerlos se usa `BIN_TO_UUID(LEFT(col,16))`, como en la captura 10.
- **Pruebas de dependencia.** La prueba 07 cubre indisponibilidad y la 17 cubre una respuesta lenta con timeout explícito.

## Actualización posterior a las pruebas

Los commits `cb5075a`, `73bb1b0`, `929b4b8` y `7352213` implementaron y probaron los controles de timeout, autorización, auditoría, restricción directa y reversión. Las evidencias 11–17 documentan su ejecución posterior.

Pendientes de infraestructura: HTTPS/mTLS entre gateway y servicios, separación de cuentas de migración y ejecución en MySQL y verificación criptográfica independiente del JWT dentro de Órdenes.

La prueba automatizada de integridad se encuentra en `order/src/test/java/ec/edu/espe/order/OrderIntegrityIntegrationTest.java`.
