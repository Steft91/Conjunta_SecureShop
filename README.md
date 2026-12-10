# SecureShop — backend de órdenes

SecureShop es una aplicación de microservicios para usuarios, productos y órdenes. Esta entrega se concentra en el backend del servicio de Órdenes y se verifica mediante el API Gateway y Swagger/OpenAPI.

## Integrantes y aportes

### Stefany Maricela Díaz Antun

- Implementó el dominio de Órdenes y sus operaciones.
- Implementó validaciones, cálculo de importes, estados y transacciones.
- Implementó autenticación, autorización, titularidad, consulta de catálogo y precios oficiales.
- Implementó auditoría, restricciones de integridad, límites y pruebas del servicio.
- Preparó la integración, Compose, documentación y validación final.

Commits de Stefany: `395ba75`, `1efaa75`, `1440672`, `bd1baff`, `e32aa70`, `9609ac6`.

### Andrés Isaias Cedeño Cuenca

- Ejecutó las pruebas funcionales y de seguridad mediante Swagger/OpenAPI.
- Verificó autorización, datos inválidos, precio, titularidad, dependencias, límites y auditoría.
- Recolectó capturas y redactó [`docs/evidencias/swagger/RESULTADOS.md`](docs/evidencias/swagger/RESULTADOS.md).
- Revisó la reproducción con Docker Compose, seeds y API Gateway.
- Antes de las pruebas corrigió el acceso a Swagger por el gateway (rutas de documentación fuera del interceptor y esquema Bearer en OpenAPI) y la respuesta `503` cuando Product Service no está disponible.

Commit de evidencias: `7e4da0f`.
Commit de corrección previo a las pruebas: `72e2379`.

## Componentes

| Componente | Tecnología | Puerto interno |
|---|---|---:|
| Usuarios | NestJS | 3001 |
| Productos | FastAPI | 8000 |
| Órdenes | Spring Boot | 8080 |
| API Gateway | Traefik | 8088 |
| Base de Usuarios | PostgreSQL | interno |
| Base de Productos | PostgreSQL | interno |
| Base de Órdenes | MySQL | interno |

Cada servicio conserva su propia base. Órdenes no accede directamente a las bases de otros dominios.

## Reproducción

Requisitos: Docker, Docker Compose, Git y el puerto `8088` disponible.

Desde la raíz del repositorio:

```bash
cp .env.example .env
```

Configura en `.env` los valores `USERS_DB_PASSWORD`, `PRODUCT_DB_PASSWORD`, `ORDER_DB_PASSWORD`, `ORDER_DB_ROOT_PASSWORD` y un `JWT_SECRET` de al menos 32 caracteres. No publiques `.env`.

Los timeouts de Product Service se pueden ajustar con `PRODUCTS_CONNECT_TIMEOUT_MS` y `PRODUCTS_READ_TIMEOUT_MS`; el valor predeterminado es `1000` ms.

```bash
docker compose config --quiet
docker compose up --build -d --wait
docker compose ps
```

Comprobación de salud a través del gateway:

```bash
curl --fail http://localhost:8088/ping
curl --fail http://localhost:8088/api/v1/health
curl --fail http://localhost:8088/api/v1/health/products
curl --fail http://localhost:8088/api/v1/orders/health
```

## Seeds

Ejecuta los seeds en este orden:

```bash
docker compose exec -T users node dist/database/seed.js
docker compose exec -T products python -m app.db.seed
```

Obtén los UUID de usuarios y productos desde el entorno activo; los identificadores se generan en cada base y no se deben asumir fijos.

Para crear una orden de demostración, después de iniciar sesión y obtener un `access_token`:

```bash
GATEWAY_URL=http://localhost:8088 \
ACCESS_TOKEN='token-de-demostracion' \
USER_ID='uuid-del-usuario' \
PRODUCT_ID='uuid-del-producto' \
./scripts/seed-demo-order.sh
```

## Swagger y API

- Swagger UI: `http://localhost:8088/api/v1/orders/swagger-ui.html`
- OpenAPI: `http://localhost:8088/api/v1/orders/v3/api-docs`

En las rutas protegidas usa **Authorize** con el `access_token` (Swagger envía `Authorization: Bearer <access_token>`).

Rutas principales:

| Método | Ruta |
|---|---|
| POST | `/api/v1/orders` |
| GET | `/api/v1/orders/{id}` |
| GET | `/api/v1/orders/user/{userId}` |
| PUT | `/api/v1/orders/{id}` |
| PATCH | `/api/v1/orders/{id}/status` |
| POST | `/api/v1/orders/{orderId}/items` |
| PATCH | `/api/v1/orders/{orderId}/items/{itemId}` |
| DELETE | `/api/v1/orders/{orderId}/items/{itemId}` |
| DELETE | `/api/v1/orders/{id}` |

El propietario solo puede consultar y modificar sus órdenes; `ADMIN` y `OPERADOR` pueden realizar las operaciones administrativas permitidas.

## Evidencias

Las capturas y los resultados están en [`docs/evidencias/swagger/`](docs/evidencias/swagger/). El detalle de cada prueba, con el código obtenido y el conteo de filas antes y después, está en [`RESULTADOS.md`](docs/evidencias/swagger/RESULTADOS.md).

Las capturas corresponden a pruebas ejecutadas en Swagger UI, a través del API Gateway, sobre la rama de integración `integration/ordenes-seguras`, partiendo de bases vacías y con los seeds anteriores.

| Archivo | Prueba |
|---|---|
| `01-creacion-valida.png` | Creación válida (`201`, `PENDING`) |
| `02-sin-autorizacion.png` | Creación sin Bearer (`401`, sin filas) |
| `03-datos-invalidos.png` | Cantidad inválida (`400`, sin filas) |
| `04-precio-manipulado.png` | Precio enviado por el cliente sustituido por el del catálogo |
| `05-consulta-orden-ajena.png` | Consulta de una orden de otra cuenta (`403`) |
| `06-producto-inexistente.png` | Producto inexistente (`422`, sin orden parcial) |
| `07-dependencia-no-disponible.png` | Product Service detenido (`503`, sin filas) |
| `08-limite-de-solicitudes.png` | Límite por cuenta excedido (`429`) |
| `09-estado-inicial-pendiente.png` | Estado enviado por el cliente ignorado; la orden queda `PENDING` |
| `10-auditoria.png` | Eventos de auditoría y registros sin tokens ni contraseñas |
| `11-integridad-rollback-jpa.png` | Restricción `CHECK` y reversión de persistencia en prueba JPA |
| `12-creacion-valida-para-check.png` | Orden válida usada como base para la prueba directa |
| `13-check-directo-mysql.png` | MySQL rechaza `quantity = 0` y conserva el conteo de ítems |
| `14-acceso-orden-ajena-auditoria.png` | `403` y evento `order.access-denied` con correlación |
| `15-timeout-productos.png` | Product Service detenido: `503` sin nueva orden |
| `16-creacion-sin-permiso.png` | Cuenta autenticada sin roles: `403` sin nueva orden |
| `17-timeout-dependencia-lenta.png` | Dependencia que tarda 3 segundos: `503` por timeout de 1 segundo |

En cada rechazo se verificó que no quedaran filas parciales en `orders` ni en `order_items`. Las 10 pruebas resultaron PASS; las observaciones sobre brechas respecto de la matriz STRIDE se listan al final de `RESULTADOS.md`.

Las pruebas adicionales 11–17 completan la evidencia de integridad, auditoría, autorización y timeout. Los resultados detallados están en `docs/evidencias/swagger/RESULTADOS.md`.


## Pruebas automatizadas

```bash
cd order
./mvnw test
```

## STRIDE

La matriz [`docs/Matriz_STRIDE_Ordenes_SecureShop.md`](docs/Matriz_STRIDE_Ordenes_SecureShop.md) relaciona cada amenaza con su CWE, control de mitigación, ubicación de la evidencia y prueba esperada.

La entrega integra controles de autenticación, autorización, integridad, auditoría, límites de consumo y timeouts entre servicios, verificados mediante pruebas automatizadas, MySQL, Docker Compose y Swagger.

## Historial de trabajo

Los cambios se organizan en ramas de dominio, seguridad e integración. Los commits describen las actividades en español y la rama final `integration/ordenes-seguras` concentra la validación reproducible y las evidencias.
