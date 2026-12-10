# SecureShop — backend de órdenes

SecureShop es una aplicación de microservicios para usuarios, productos y órdenes. Esta entrega se concentra en el backend y se verifica mediante el API Gateway y Swagger/OpenAPI.

## Integrantes y aportes

### Integrante A

- Implementación del dominio de órdenes y sus operaciones.
- Validaciones de requests, cantidades, importes y estados.
- Transacciones y pruebas del dominio.
- Integración de autenticación, autorización, catálogo, auditoría y restricciones.
- Preparación de Compose, documentación y validación final.

### Integrante B

- La participación complementaria se documenta de forma textual para esta entrega.
- La revisión conjunta cubre la matriz STRIDE, criterios de prueba, operación del entorno y verificación de resultados.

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

## Requisitos

- Docker y Docker Compose.
- Git.
- Un archivo `.env` creado desde `.env.example`.

```bash
cp .env.example .env
```

Configura contraseñas diferentes para las bases y un `JWT_SECRET` de al menos 32 caracteres. No publiques `.env`.

## Ejecución desde una base vacía

```bash
docker compose config --quiet
docker compose up --build -d --wait
docker compose ps
```

Los servicios de Usuarios y Productos cargan sus datos de demostración con:

```bash
docker compose exec -T users node dist/database/seed.js
docker compose exec -T products python -m app.db.seed
```

Después de iniciar sesión y obtener un `access_token`, se puede cargar una orden coherente con el catálogo mediante:

```bash
GATEWAY_URL=http://localhost:8088 \
ACCESS_TOKEN='token-de-demostracion' \
USER_ID='uuid-del-usuario' \
PRODUCT_ID='uuid-del-producto' \
./scripts/seed-demo-order.sh
```

El script recibe los identificadores del entorno activo para no asumir UUID fijos.

## Verificación por API

El Gateway está disponible en `http://localhost:8088`. Las rutas principales son:

La especificación y la interfaz Swagger de Órdenes están disponibles directamente en:

- `http://localhost:8088/api/v1/orders/swagger-ui/index.html`
- `http://localhost:8088/api/v1/orders/v3/api-docs`

- `POST /api/v1/auth/login`
- `GET /api/v1/auth/me`
- `GET /api/v1/products/`
- `GET /api/v1/orders/health`
- `POST /api/v1/orders`
- `GET /api/v1/orders/{id}`
- `GET /api/v1/orders/user/{userId}`
- `PUT /api/v1/orders/{id}`
- `PATCH /api/v1/orders/{id}/status`

Las rutas de Órdenes requieren `Authorization: Bearer <access_token>`. El propietario solo puede consultar y modificar sus órdenes; `ADMIN` y `OPERADOR` pueden realizar las operaciones administrativas permitidas.

## Evidencias requeridas

La matriz [Matriz_STRIDE_Ordenes_SecureShop.md](docs/Matriz_STRIDE_Ordenes_SecureShop.md) relaciona cada amenaza con su CWE, control, ubicación y prueba. La validación debe demostrar como mínimo:

1. creación válida;
2. rechazo sin autorización;
3. rechazo por datos inválidos;
4. rechazo de precio manipulado;
5. rechazo por restricción de base;
6. consulta de una orden ajena;
7. reversión transaccional ante un fallo;
8. respuesta temporal ante dependencia no disponible;
9. límite de solicitudes por cuenta;
10. ausencia de secretos en registros.

Las pruebas automatizadas del servicio de Órdenes se ejecutan con:

```bash
cd order
./mvnw test
```

## Historial de trabajo

Los cambios se organizan en ramas de dominio, seguridad e integración. Los commits describen las actividades en español y la rama final de integración concentra la validación reproducible.
