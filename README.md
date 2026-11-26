# Flash-Sale & Order Provisioning Engine

A high-concurrency backend order provisioning engine built with **Java 17**, **Spring Boot 3**, **PostgreSQL**, and **Redis**. Designed to prevent inventory overselling under flash-sale traffic spikes while computing real-time dynamic pricing based on inventory scarcity and purchase velocity.

## Key Engineering Highlights

* **Zero Overselling Under Contention:** Combines a **Redis distributed mutex** (`SET NX PX` + atomic Lua compare-and-delete unlock) with PostgreSQL row-level **Pessimistic Write Locking** (`SELECT ... FOR UPDATE`) and database `CHECK (available_stock >= 0)` constraints.
* **Correct Lock-to-Transaction Ordering:** Isolates `@Transactional` execution inside `OrderTransactionExecutor` so the PostgreSQL commit completes *before* the outer orchestrator releases the Redis lock and invalidates cache.
* **Dynamic Scarcity & Velocity Pricing:** Calculates unit prices dynamically using a convex inventory-depletion curve (up to +25%) plus a rolling 60-second purchase-velocity surge (up to +20%), strictly capped at `1.45x` base price.
* **Idempotent Order Provisioning:** Enforces unique `idempotency_key` constraints with fast-path and in-lock lookups so network retries never create duplicate orders or double-deduct stock.
* **Resilient Cache-Aside Pattern:** Serves hot product lookups from Redis with automatic PostgreSQL fallback on cache miss or Redis outage, plus post-commit cache invalidation.
* **Indexed SQL Performance:** Composite B-Tree index on `orders(product_id, created_at DESC)` turns the rolling-window velocity aggregation into an index range scan.

## Quick Start

```bash
docker compose up -d
mvn test
mvn spring-boot:run
cd ~/flash-sale-order-engine
docker compose up -d && docker ps
