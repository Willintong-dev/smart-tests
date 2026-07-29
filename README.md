# smart-tests

Servicio interno de Yuno para replicar pagos reales de producción en staging y comparar
el comportamiento del provider entre ambos entornos.

Dado un conjunto de combinaciones (método de pago, país, moneda) y un provider, el
servicio localiza en los logs de producción (public-api, vía Datadog) un pago real
altamente similar por combinación, reconstruye el request con datos seguros
(instrumento desde un catálogo de prueba, customer sintético), lo ejecuta contra el
public-api de staging y produce un reporte comparativo campo a campo. La evidencia de
producción se persiste redactada (sin PII del customer real).

## API

Todos los endpoints requieren el header `X-Account-Code` (cuenta de staging de la org
dueña de las llaves configuradas).

- `POST /v1/payment-methods` — registra un instrumento de prueba en el catálogo (CRUD completo).
- `POST /v1/test-runs` — lanza una prueba de replay (202, procesamiento asíncrono).
- `GET /v1/test-runs/{id}` — reporte con `production`, `staging` y `comparison`.
- `GET /v1/test-runs` — historial paginado.

## Stack

Kotlin 2.x · Spring Boot 3 · PostgreSQL + Flyway · Datadog Logs API · JDK 21

## Setup local

```bash
docker compose up -d db

export DATADOG_API_KEY=... DATADOG_APP_KEY=...
export YUNO_STAGING_PUBLIC_KEY=... YUNO_STAGING_PRIVATE_KEY=...

./gradlew bootRun --args='--spring.profiles.active=local'
```

Alternativa todo-en-Docker (construye la imagen de la app con el `Dockerfile`):

```bash
docker compose --profile full up -d --build
```

## Tests y formato

```bash
./gradlew ktlintFormat test
```

Los tests de repositorio usan Testcontainers (requieren Docker).
