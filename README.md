# FlashGuard — Distributed Flash-Sale Inventory Reservation System

A runnable Java 21 / Spring Boot reference backend demonstrating inventory correctness under concurrent purchase attempts.

## Implemented

* Atomic conditional inventory decrement in the database.
* Reservation lifecycle: `HELD -> CONFIRMED | CANCELLED | EXPIRED`.
* Idempotency key for retry-safe reservation requests.
* Scheduled expiry and stock release for abandoned holds.
* PostgreSQL Docker setup, H2 test profile, Actuator health endpoint.
* JUnit concurrency test: 100 simultaneous attempts against 10 units; asserts exactly 10 successful reservations and no overselling.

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
curl -X POST localhost:8080/api/inventory -H 'Content-Type: application/json' -d '{"sku":"PHONE-1","quantity":100}'
curl -X POST localhost:8080/api/reservations -H 'Content-Type: application/json' -H 'Idempotency-Key: checkout-001' -d '{"sku":"PHONE-1","quantity":1}'
curl -X POST localhost:8080/api/reservations/1/confirm
```

Reservation holds expire after five minutes. In real deployments, configure expiry, database credentials, TLS, authentication, rate limits, migrations (Flyway), observability and backup policies.

## Benchmarking

Do not claim throughput or p95 latency until measured on a documented machine and workload. The concurrency test validates correctness, not production throughput. Record hardware, JVM, database, request mix, warm-up, sample size, throughput and p50/p95/p99 latency for reproducible performance claims.

## Design decisions

* Database conditional update is the correctness boundary; an application-level lock alone is insufficient across multiple instances.
* Idempotency keys make client retries safe for the same reservation request.
* Expiring holds prevent abandoned checkouts from permanently consuming stock.
* PostgreSQL is the source of truth for inventory.
