# TESTING — Nova_delivery_service

## Stack and scope
- Java 17 / Spring Boot 4 / Maven, JUnit 5, Mockito, Spring mock servlet utilities, local JDK `HttpServer` for client tests, H2 for tests.
- Tests cover delivery workflow and status transitions, assignment/availability rules, event/location validation, buyer/seller/admin tracking scopes, controller auth/headers/ownership checks, internal registration token, gateway auth filter, HTTP clients, and delivery status callbacks.
- Verified on 2026-12-16: `mvn test` -> **24 tests, 0 failures, 0 errors, 0 skipped**.

## Commands
```bash
mvn test
mvn -Dtest=DeliveryServiceEdgeTest test
mvn -Dtest=DeliveryControllerTest test
```

## Test inventory
| File | Coverage |
| --- | --- |
| `DeliveryServiceEdgeTest.java` (new) | Order registration idempotency/conflict and tracking scopes; pending-reason validation; event payload validation incl. future location, mismatched type/status/reason, location persistence; assignment rules/idempotency/reassignment/terminal rejection; agent availability/suspension; pagination validation. |
| `DeliveryServiceWorkflowTest.java` (existing) | Spring Boot workflow: assignment/ownership, event/location tracking, invalid transitions, coordinate validation. |
| `DeliveryStatusTransitionsTest.java` (existing) | Allowed/forbidden delivery status transitions. |
| `controller/DeliveryControllerTest.java` (new) | Role/user header checks, UUID validation, agent status parsing, seller store ownership check, admin assign, buyer/admin tracking routing. |
| `controller/InternalDeliveryControllerTest.java` (new) | Internal registration token fail-closed/missing/wrong/valid. |
| `security/GatewayServiceAuthFilterTest.java` (new) | Health exemptions, short token 503, missing/wrong token 401, valid token pass-through. |
| `DeliveryClientsTest.java` (new) | `OrderStatusCallbackClient` payload/header/HTTP error/no-op; `StoreOwnershipClient` owned true/false, request path/header, invalid/error/unconfigured responses. |
| `NovaDeliveryServiceApplicationTests.java` (existing) | Spring context smoke test. |

## Endpoint map covered
- Delivery agent: `/api/delivery/orders` GET, `/:id` GET/PATCH, `/:id/events` POST, `/:id/tracking` GET, `/api/delivery/agents/me` GET/PATCH.
- Seller: `/api/seller/deliveries`, `/api/seller/deliveries/:id`.
- Admin: `/api/admin/delivery/agents` GET, `/api/admin/orders/:id/assign-delivery` POST, `/api/admin/orders/:id/tracking` GET.
- Buyer tracking: `/api/orders/:id/tracking`.
- Internal: `/internal/orders/:orderId/register` POST.
- Cross-service callbacks: `OrderStatusCallbackClient` posts to order service `/internal/delivery/status`; `StoreOwnershipClient` calls store service `/internal/stores/:storeId/ownership`.

## Mocks and isolation
- Controller/client unit tests use Mockito mocks and JDK `HttpServer` on an ephemeral `127.0.0.1` port.
- Spring service tests use the existing H2/Flyway test configuration and clean delivery tables before each test.
- No live order/store service, RabbitMQ/Redis, or production token is used.

## Known gaps and limitations
- No live Redis/RabbitMQ, WebSocket, or real order/store service integration.
- Controller tests call controller methods directly (plus filter tests) rather than full MockMvc route mappings.
- H2 tests exercise JPA/Flyway schema, not PostgreSQL/PostGIS-specific behavior.
- Spring Boot tests require context startup time (~25s); this is expected for local runs.
- UI is out of scope.

## Coverage method
- Surefire reports are under `target/surefire-reports`. JaCoCo is not configured yet.
