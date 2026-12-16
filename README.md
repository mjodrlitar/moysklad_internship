# MoySklad API

A Spring Boot application for managing products, counterparties, and organizations through MoySklad. Products are stored locally in PostgreSQL and synchronized with MoySklad asynchronously through Kafka. Redis provides an optional product cache. Counterparty and organization operations call MoySklad directly.

## Technology stack

The versions below describe this project's configuration and built dependencies.

| Technology | Version | Purpose |
| --- | --- | --- |
| Java | 27 | Compilation toolchain and application runtime |
| Eclipse Temurin | JDK 26, JDK/JRE 27 | Docker build: Gradle runs on JDK 26, compiles with JDK 27, and the application runs on JRE 27 |
| Gradle Wrapper | 9.7.1 | Build and test execution |
| Spring Boot | 4.1.1 | Application configuration and starters |
| Spring Framework | 7.0.9 | Web MVC, RestClient, dependency injection, and transactions |
| Spring Data JPA | 4.1.1 | Database repositories |
| Hibernate ORM | 7.4.5.Final | JPA persistence |
| PostgreSQL | 17 (`postgres:17-alpine`) | Product and outbox storage; the image tag does not pin a patch version |
| PostgreSQL JDBC driver | 42.7.13 | Database connectivity |
| Apache Kafka | 4.2.1 | Broker and Java client |
| Spring Kafka | 4.1.1 | Kafka producers, listeners, and retry handling |
| Redis | 8.10.3 (`redis:8.10.3-alpine`) | Product snapshots with a TTL |
| Spring Data Redis | 4.1.1 | Redis access through `StringRedisTemplate` |
| Lombok | 1.18.48 | Generated Java boilerplate |

Build plugins also include Spring Dependency Management **1.1.7** and FreeFair Lombok **8.12.1**. Tests use JUnit Jupiter, Mockito, Spring Boot Test, H2, embedded Kafka, and Testcontainers; their dependency versions are managed by Spring Boot.

Explicit versions are defined in [build.gradle](build.gradle), the [Gradle Wrapper configuration](gradle/wrapper/gradle-wrapper.properties), [Dockerfile](Dockerfile), and [compose.yaml](compose.yaml). Framework, persistence, and client library versions above were verified against the assembled application JAR. To inspect resolved dependencies after an upgrade:

```sh
./gradlew dependencies --configuration runtimeClasspath
./gradlew dependencies --configuration testRuntimeClasspath
```

## Architecture

The project uses a single Gradle module, organized first by business area: `product`, `counterparty`, and `organization`. Each area groups classes by responsibility. The application class sits at the root of `ru.moysklad.moyskladapi`, above the packages scanned by Spring Boot.

### Source layout

```text
src/main/java/ru/moysklad/moyskladapi/
├── MoySkladApiApplication.java
├── product/
│   ├── api/
│   │   ├── ProductController.java
│   │   └── dto/
│   ├── application/
│   │   ├── ProductService.java
│   │   └── strategy/
│   │       ├── ProductStrategy.java
│   │       ├── ProductStrategyDispatcher.java
│   │       ├── GoodProductStrategy.java
│   │       ├── ServiceProductStrategy.java
│   │       └── BundleProductStrategy.java
│   ├── persistence/
│   │   ├── entity/
│   │   └── repository/
│   ├── integration/moysklad/
│   │   ├── ProductClient.java
│   │   └── dto/
│   ├── cache/
│   ├── sync/
│   └── outbox/
├── counterparty/
│   ├── api/dto/
│   ├── application/
│   └── integration/moysklad/dto/
├── organization/
│   ├── api/dto/
│   ├── application/
│   └── integration/moysklad/dto/
├── integration/moysklad/
│   ├── MoySkladClientConfig.java
│   └── dto/MoySkladListResponse.java
└── web/error/
    ├── GlobalExceptionHandler.java
    ├── ValidationErrorExceptionHandler.java
    └── ValidationErrorResponse.java
```

The compact counterparty and organization branches show their nested packages; controllers belong to `api`, and clients belong to `integration.moysklad`.

| Package | Responsibility |
| --- | --- |
| `<area>.api` | HTTP endpoints and request validation |
| `<area>.api.dto` | Request and response contracts exposed by this application |
| `<area>.application` | Application operations and coordination |
| `product.application.strategy` | Type-specific creation and mapping for goods, services, and bundles |
| `product.persistence.entity` | JPA entities and product type/synchronization status enums |
| `product.persistence.repository` | JPA repositories and database locking queries |
| `<area>.integration.moysklad` | MoySklad HTTP clients and their external DTOs |
| `product.cache` | Redis snapshot storage and cache refresh listener |
| `product.sync` | Synchronization service, messages, listeners, retry configuration, and outbox event publisher |
| `product.outbox` | Persistent events and the scheduled Kafka relay |
| `integration.moysklad` | Shared HTTP client configuration and list response wrapper |
| `web.error` | Shared HTTP exception handlers and validation error responses |

`ProductStrategyDispatcher` selects a strategy by `ProductType` and validates that each type has exactly one registered strategy. `MoySkladListResponse` is shared by multiple clients, so it lives outside the organization package.

This structure groups responsibilities without enforcing strict Clean Architecture boundaries. Services and strategies still use DTOs, JPA entities, and concrete infrastructure classes directly. `AlcoholicProductData` lives in `product.api.dto` and is also reused by integration DTOs; separate models can be introduced if those contracts diverge.

### Product creation and synchronization

```mermaid
flowchart LR
    API[Product API] --> Service[ProductService and strategies]
    Service -->|One database transaction| DB[(PostgreSQL: products and outbox)]
    DB --> Relay[OutboxRelay]
    Relay --> Kafka[Kafka]
    Kafka --> Sync[ProductSyncListener and ProductSyncService]
    Sync --> MoySklad[MoySklad API]
    Sync -->|Save upstream ID and status; enqueue cache refresh| DB
    Kafka --> Cache[ProductCacheListener]
    Cache --> Redis[(Redis)]
```

1. `POST /api/products` validates the request and selects the strategy for a good (`PRODUCT`), service (`SERVICE`), or bundle (`BUNDLE`).
2. The product and its synchronization event are saved in one database transaction. The endpoint returns HTTP `201` with a local product ID and `PENDING` synchronization status; the MoySklad ID is populated later.
3. `OutboxRelay` polls committed outbox rows, publishes them to Kafka, and deletes each row only after Kafka acknowledges delivery. Delivery is at least once, so duplicates are possible.
4. `ProductSyncService` locks the product row and skips products that already have a MoySklad ID. Before creating an upstream product, it searches MoySklad using the local UUID as `externalCode`, allowing a retry to recover an upstream creation after a local rollback.
5. On success, the service stores the upstream ID, marks the product `SYNCED`, and enqueues a cache refresh event for goods and services in the same transaction.
6. Temporary failures are retried with exponential backoff. Non-retryable failures and exhausted retries go to the dead-letter topic; the failure handler marks an unsynchronized product `FAILED`. HTTP `429` is treated as retryable.

The upstream HTTP request runs while the product row lock and database transaction are held. This serializes concurrent synchronization attempts for the same local product, but also holds a database connection during the external call.

### Product reads and caching

`GET /api/products/{id}` uses the local product UUID. It checks Redis first, then loads a snapshot from PostgreSQL on a cache miss or Redis/JSON error. Cache writes are best effort, so a Redis failure does not prevent a database-backed response.

Only goods and services are cached. Bundles are loaded from the database. Snapshots use `products:v2:<local-uuid>` keys and a configurable TTL, which defaults to five minutes. Cache refresh events reload the current database snapshot. A conditional Redis write prevents a late snapshot without a MoySklad ID from overwriting a synchronized snapshot.

### Placement conventions

- Use lowercase package names and mirror source packages under `src/test/java`.
- Add packages when an area needs them; organizations and counterparties currently do not need local persistence, caching, or outbox packages.
- Keep feature-specific configuration beside its implementation, including Kafka and outbox configuration.
- Move code into a shared package when multiple areas actually use it.
- Keep Docker, Compose, and Gradle entry points in the repository root.
- Exclude local environment files, build output, IDE metadata, and Windows `*:Zone.Identifier` files from Git.

## HTTP API

| Method | Path | Behavior |
| --- | --- | --- |
| `POST` | `/api/products` | Create a local product and schedule synchronization |
| `GET` | `/api/products/{id}` | Read a product by its local UUID |
| `GET` | `/api/counterparties` | List counterparties from MoySklad |
| `GET` | `/api/counterparties/{id}` | Read a counterparty from MoySklad |
| `POST` | `/api/counterparties` | Create a counterparty in MoySklad |
| `PUT` | `/api/counterparties/{id}` | Update a counterparty in MoySklad |
| `DELETE` | `/api/counterparties/{id}` | Delete a counterparty in MoySklad |
| `GET` | `/api/organizations` | List organizations from MoySklad |
| `GET` | `/api/organizations/{id}` | Read an organization from MoySklad |

Counterparty and organization IDs refer to MoySklad resources. Request and response definitions live in each area's `api.dto` package.

## Running with Docker Compose

Create a `.env` file in the repository root and replace the placeholders:

```dotenv
MS_TOKEN=<moysklad-access-token>
MS_API_BASE_URL=<moysklad-api-base-url>
PGSQL_USER=moysklad
PGSQL_PASSWORD=<local-database-password>
```

The file is ignored by Git. Compose reads these values, and the application also imports `.env` when launched locally from the repository root.

```sh
docker compose up -d --build
docker compose logs -f app
```

| Service | Host address | Address inside Compose |
| --- | --- | --- |
| Application | `localhost:8080` | `app:8080` |
| PostgreSQL | `localhost:5433` | `postgres:5432` |
| Kafka | `localhost:9092` | `kafka:19092` |
| Redis | `localhost:6379` | `redis:6379` |

Compose starts a single Kafka broker in KRaft mode. The application waits for PostgreSQL and Kafka health checks; Redis is optional. PostgreSQL data is kept in the `postgres-data` volume, while Redis persistence is disabled. Hibernate currently manages schema changes through `spring.jpa.hibernate.ddl-auto=update`.

The Docker build uses JDK 26 to run Gradle and JDK 27 to compile the application. The runtime image contains JRE 27, runs as a non-root user, and uses an extracted layered Spring Boot JAR. Image builds skip tests; run them separately.

To stop the stack while retaining the PostgreSQL volume:

```sh
docker compose down
```

## Running locally

Install JDK 27 as the compilation toolchain and use a JVM compatible with the Gradle Wrapper to run Gradle. The Docker build provides a reference setup with JDK 26 for Gradle. Start the infrastructure services:

```sh
docker compose up -d postgres kafka redis
```

Run from the repository root, selecting the toolchain path if Gradle does not discover it automatically:

```sh
PGSQL_PORT=5433 ./gradlew \
  -Porg.gradle.java.installations.paths=/path/to/jdk-27 \
  bootRun
```

For an IDE launch, run `MoySkladApiApplication` with JDK 27, set the working directory to the repository root, and set `PGSQL_PORT=5433` when using the Compose database. If `PGSQL_HOST_PORT` is customized, use that port instead.

### Configuration

Defaults are defined in [application.properties](src/main/resources/application.properties). Compose overrides database, Redis, and Kafka addresses for container networking.

| Environment variable | Default for a local application | Purpose |
| --- | --- | --- |
| `MS_TOKEN` | Required | MoySklad bearer token |
| `MS_API_BASE_URL` | Required | MoySklad API base URL |
| `PGSQL_USER`, `PGSQL_PASSWORD` | Required | PostgreSQL credentials |
| `PGSQL_HOST` | `localhost` | PostgreSQL host |
| `PGSQL_PORT` | `5432` | Port used by the application |
| `PGSQL_DB` | `moysklad_app_db` | Database name |
| `PGSQL_HOST_PORT` | `5433` in Compose | Published database port; set `PGSQL_PORT` separately for local launches |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka bootstrap address |
| `REDIS_HOST`, `REDIS_PORT` | `localhost`, `6379` | Redis connection; Compose also uses `REDIS_PORT` as the published port |
| `REDIS_CONNECT_TIMEOUT` | `2s` | Redis connection timeout |
| `REDIS_TIMEOUT` | `1s` | Redis command timeout |
| `PRODUCT_CACHE_TTL` | `5m` | Product snapshot lifetime |
| `PRODUCT_CACHE_GROUP_ID` | `moysklad-product-cache` | Cache refresh consumer group |

Synchronization uses the topics `moysklad.product-sync`, `moysklad.product-cache-refresh`, and `moysklad.product-sync.dlt`. The outbox relay polls every second, processes batches of up to 50 events, and waits up to 10 seconds for each Kafka send. Synchronization retries default to five retries, starting at one second with exponential backoff capped at 30 seconds. These settings are configurable under `app.kafka`, `app.outbox.relay`, and `app.product-sync.retry`.

## Build and tests

```sh
./gradlew test bootJar
```

If needed, pass `-Porg.gradle.java.installations.paths=/path/to/jdk-27` as shown above. The executable JAR is written to `build/libs/`, and the HTML test report to `build/reports/tests/test/index.html`.

Tests cover service and strategy behavior, HTTP validation and errors, application context startup, Kafka synchronization, Redis caching, and PostgreSQL synchronization concurrency. Test settings live in [src/test/resources/application.properties](src/test/resources/application.properties).

- Ordinary application tests use H2 and disable background Kafka listeners and the outbox relay by default.
- Kafka integration tests use an embedded broker.
- Redis cache tests use Testcontainers with `redis:8.10.3-alpine`.
- Synchronization concurrency tests use Testcontainers with `postgres:17-alpine`.

The full suite requires Docker accessible to the JVM running the tests, plus access to the container images. Container tests fail during initialization if Testcontainers cannot connect to Docker.
