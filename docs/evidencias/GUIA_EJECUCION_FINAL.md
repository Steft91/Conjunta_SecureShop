# Guía de evidencias finales

Esta guía cubre las comprobaciones que no quedaron dentro de las diez capturas iniciales.
Ejecutarlas desde la raíz, con el entorno levantado y una copia de `.env` local.

## 1. Restricción directa de base de datos

```bash
docker compose exec -T order-db mysql -uorder_app -p"$ORDER_DB_PASSWORD" order_db \
  < order/scripts/verify-constraints.sql
```

La ejecución debe terminar con un error de `CHECK constraint` y no debe crear filas en
`order_items`. Capturar el error y una consulta posterior que muestre el mismo conteo.

## 2. Reversión transaccional

```bash
cd order
./mvnw -Dtest=OrderIntegrityIntegrationTest test
```

La prueba intenta guardar una orden cuyo ítem viola `quantity > 0`. Debe fallar en el
`flush` y comprobar que `orders` queda con cero filas. Adjuntar la salida del test.

## 3. Timeout de Productos

```bash
PRODUCTS_READ_TIMEOUT_MS=1000 docker compose up -d --build orders
docker compose stop products
```

Ejecutar `POST /api/v1/orders` desde Swagger. El resultado esperado es `503` en aproximadamente
un segundo y ningún registro nuevo. Para una dependencia lenta se debe usar un proxy de pruebas
que acepte la conexión y retrase la respuesta; detener el contenedor solo demuestra indisponibilidad.

## 4. Autorización de creación

Usar un token válido de una cuenta cuyo rol no sea `CLIENTE`, `ADMIN` u `OPERADOR`, o una cuenta
sin permiso equivalente en Usuarios. Ejecutar `POST /api/v1/orders`; debe responder `403` y no
crear filas. Capturar el token oculto, la respuesta y los conteos antes/después.

## 5. Auditoría de acceso denegado

Con una cuenta autenticada, consultar `GET /api/v1/orders/{id}` usando el ID de otra cuenta y
enviar un `X-Request-Id` conocido. Debe responder `403` y aparecer un evento `order.access-denied`
con el actor y ese identificador de correlación. No mostrar tokens en la captura.

## 6. Requisitos de infraestructura

HTTPS/mTLS y la separación entre cuenta de migración y cuenta de ejecución no se prueban con
Swagger. Para declararlos cumplidos hay que levantar un entorno TLS real, presentar el certificado
del gateway y del servicio Productos, y ejecutar `SHOW GRANTS` con la cuenta de Órdenes. Si el
ambiente de evaluación no incluye esas configuraciones, conservar estas filas como `PENDIENTE`
en la matriz en vez de afirmar que están implementadas.
