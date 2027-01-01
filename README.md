# FlashGuard — Distributed Flash-Sale Inventory Reservation System

A runnable Java 21 / Spring Boot reference backend demonstrating inventory correctness under concurrent purchase attempts.

## Implemented

* Atomic conditional inventory decrement in the database.
* Reservation lifecycle: `HELD -> CONFIRMED | CANCELLED | EXPIRED`.
* Idempotency key for retry-safe reservation requests.
* Scheduled expiry and stock release for abandoned holds.
* PostgreSQL Docker setup, H2 test profile, Actuator health endpoint.
* JUnit concurrency test: 100 simultaneous attempts against 10 units; asserts exactly 10 successful reservations and no overselling.

## Architecture

FlashGuard follows a layered architecture within a single deployable Spring Boot application.

```text
             Client (Postman / cURL)
                       |
                       v
              REST API Controller
                       |
                       v
                Service Layer
          (FlashSaleService)
                       |
            +----------+----------+
            |                     |
            v                     v
     Inventory Repository  Reservation Repository
            |                     |
            +----------+----------+
                       |
                       v
                Database
              (H2 / PostgreSQL)
```

### Key design considerations

- **Atomic inventory updates:** Prevent overselling during concurrent reservation attempts.
- **Idempotency:** Avoid duplicate reservations when clients retry requests.
- **Pessimistic locking:** Protect reservation state transitions.
- **Reservation expiry:** Release inventory held by expired reservations.
- **Transaction management:** Maintain consistency across database operations.

```


## Architecture and scope

This repository is a **single deployable modular service** with clear inventory and reservation boundaries. It is intentionally not misrepresented as three independently deployed microservices. A production evolution can extract Order, Inventory and Payment services, add a transactional outbox + Kafka, and integrate a real payment provider. The current `confirm` endpoint simulates the post-payment confirmation boundary; it does not charge money.

## Run locally

Requirements: Java 21, Maven 3.9+, Docker (optional).

```bash
mvn test
mvn spring-boot:run
```

Default local profile uses in-memory H2. For PostgreSQL:

```bash
docker compose up --build
```

App: http://localhost:8080  
Health: http://localhost:8080/actuator/health

## API quick start

```bash

# 1. Add inventory
curl -X POST http://localhost:8080/api/inventory \
  -H "Content-Type: application/json" \
  -d '{"sku":"IPHONE-15","quantity":10}'

# 2. Create a reservation
curl -X POST http://localhost:8080/api/reservations \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: order-001" \
  -d '{"sku":"IPHONE-15","quantity":1}'

# 3. Confirm the reservation
# Replace 1 with the actual ID returned in step 2.
curl -X POST http://localhost:8080/api/reservations/1/confirm

# 4. Check inventory
curl http://localhost:8080/api/inventory/IPHONE-15

```

Reservation holds expire after five minutes. In real deployments, configure expiry, database credentials, TLS, authentication, rate limits, migrations (Flyway), observability and backup policies.

## Benchmarking

Do not claim throughput or p95 latency until measured on a documented machine and workload. The concurrency test validates correctness, not production throughput. Record hardware, JVM, database, request mix, warm-up, sample size, throughput and p50/p95/p99 latency for reproducible performance claims.

## Design decisions

* Database conditional update is the correctness boundary; an application-level lock alone is insufficient across multiple instances.
* Idempotency keys make client retries safe for the same reservation request.
* Expiring holds prevent abandoned checkouts from permanently consuming stock.
* PostgreSQL is the source of truth for inventory.
