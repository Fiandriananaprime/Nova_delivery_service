# NovaMarket Delivery Service

![Java 17](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white) ![Spring Boot 4](https://img.shields.io/badge/Spring-Boot-4-6DB33F?logo=springboot&logoColor=white) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white) ![Flyway](https://img.shields.io/badge/Flyway-CC0200?logo=flyway&logoColor=white) ![Redis](https://img.shields.io/badge/Redis-DC382D?logo=redis&logoColor=white) ![RabbitMQ](https://img.shields.io/badge/RabbitMQ-FF6600?logo=rabbitmq&logoColor=white) ![PostGIS](https://img.shields.io/badge/PostGIS-336791?logo=postgresql&logoColor=white) ![WebSocket](https://img.shields.io/badge/WebSocket-010101?logo=socketdotio&logoColor=white)

Delivery assignment, tracking, and delivery-agent workflow service. Built with Java 17, Spring Boot 4.1.1, Spring MVC, Spring Data JPA, PostgreSQL, Flyway, Redis, RabbitMQ, WebSocket, and PostGIS.

## Responsibilities

- List delivery orders assigned to the authenticated delivery agent.
- Retrieve an assigned order and update its delivery status.
- Manage delivery-agent availability and assignment workflows.
- Record delivery events and location updates.
- Provide tracking/event history.
- Register orders through a token-protected internal endpoint.
- Validate store ownership through the configured internal client.
- Notify the Order service about delivery status changes.

## API

The public controller is rooted at `/api` and exposes delivery-order operations. Internal order registration is handled by `/internal/orders/{orderId}/register` and requires `X-Internal-Service-Token`. Consult `DeliveryController` and `InternalDeliveryController` for exact methods and request DTOs.

## Requirements

- Java 17+
- Maven 3.9+
- PostgreSQL with PostGIS support
- Redis
- RabbitMQ
- Access to the Order service and trusted Store service integration

## Local setup

Configure `.env.example` values, then run:

```bash
./mvnw spring-boot:run
```

Windows:

```bat
mvnw.cmd spring-boot:run
```

Build and test:

```bash
./mvnw clean verify
```

Default port: `3007`.

## Configuration

Set database URL/credentials, Redis and RabbitMQ connection details, `ORDER_SERVICE_BASE_URL`, and the shared high-entropy `INTERNAL_SERVICE_TOKEN`. Configure service URLs and credentials for the Store ownership integration as required.

## Database

Flyway migrations live under `src/main/resources/db/migration`. The schema includes delivery orders, agents, locations, and delivery events. Hibernate validates the schema at startup.

## Security

The service must remain behind the API Gateway/private network. Internal registration requires constant-time token comparison. User/role headers are only trustworthy when injected by the authenticated gateway boundary.

## CI

GitHub Actions runs Maven verification and tests on Java 17. Keep integration credentials and database test fixtures separate from production.

## Shared gRPC contracts

- The local `.proto` copy was removed; the service consumes canonical contracts from `nova_grpc/proto` (version `0.6.1`).
- Verify with `./mvnw -q test`.
