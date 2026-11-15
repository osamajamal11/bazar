# Part 1 design

## Architecture and interfaces
The existing Java Spring Boot services remain the foundation of this implementation. Existing repository history, Maven metadata, and attribution are preserved. There are three runtime Linux containers: frontend, catalog, and order. Multi-stage Docker builds compile and test Java 17 source with Maven, then copy the executable application into a JRE image. Build stages are not additional running services.

Only the frontend publishes a host port, 8083. The catalog listens internally on 8081 and order on 8082. Compose DNS provides stable service names; no container IP address is embedded in application code. Environment variables override the local development URLs. HTTP and JSON form the complete service boundary. There is no GUI, cache, replication, or load balancing.

Search and info requests enter the frontend and are forwarded to catalog. Search returns book IDs and titles for a topic; info returns title, quantity, and price. The four initial titles match the assignment: the DOS grade book and RPCs for Noobs belong to distributed systems; Xen and Cooking belong to undergraduate school. The existing seed SQL inserts only missing titles. IDs should be discovered by search when importing a preexisting database.

PUT /update/{id} forwards a catalog maintenance request. Quantity is an absolute replacement, and price is optional. Negative quantity and negative/nonfinite prices are rejected before writes. This maintenance API assumes a trusted lab environment. It must not be used by purchasers to decrement previously read quantities.

## Purchase flow and concurrency
POST /purchase/{id} reaches order, which calls catalog POST /api/catalog/reserve/{id}. The catalog executes:
```sql
UPDATE books SET quantity = quantity - 1
WHERE id = ? AND quantity > 0
```
An affected row is the authority for reservation success. SQLite serializes writes, and the condition and decrement are part of the same statement. With N copies and no administrative replenishment, at most N calls can reserve a copy. A concurrent caller cannot replace another caller's decrement with a stale quantity.

If no row changed, catalog looks up the ID to distinguish missing books (404) from exhausted stock (409). A successful reservation returns book details. Its displayed quantity may reflect subsequent reservations; it is not a promise of exclusive access to the remaining stock. Order writes its persistent order row only after receiving reservation success. After recording succeeds it prints exactly the message prefix “bought book ” followed by the title, and returns that message as JSON.

The previous implementation fetched quantity and wrote quantity minus one in a separate call. Multiple requests could read the same number and write the same replacement while all reporting successful purchases. The dedicated reservation operation removes that stale read dependency.

A single database connection per service limits simultaneous local SQLite access and avoids avoidable writer contention. A busy timeout allows transient lock contention to settle. These choices favor simplicity over high throughput; HTTP requests still execute concurrently and wait for their database turn. The integration test uses a barrier to release 24 purchase attempts together against seven available copies, checks exact success and conflict counts, and verifies zero final inventory.

## Storage and lifecycle
Catalog and order each own a SQLite file in a separate named volume mounted at /data. Schemas use CREATE TABLE IF NOT EXISTS. Catalog seeds use conditional insertion by title, so restarting does not restore original quantities or prices. Orders are append-only through the purchase path. No database file from the build context is copied into an image.

Compose restart policies recover exited processes. Dependency ordering starts services in the expected order but is not a readiness guarantee. Requests during startup can fail temporarily; the run instructions and integration client wait for catalog access through the frontend before testing. HTTP clients have bounded connection/read timeouts. There are no automatic purchase retries because a timeout can hide a successful mutation.

## Failure boundaries and tradeoffs
The catalog decrement and order insertion are separate durable operations in different services. They are NOT a cross-service atomic transaction. If catalog commits but its response is lost, order cannot know whether reservation succeeded. If order crashes or its database fails after a successful reservation, inventory can decrease without a corresponding order. A lost response after order insertion can lead a human retry to buy another copy. The system does not offer exactly-once purchase processing.

Order database errors return 503 with an explicit partial-outcome warning. Transport failures return 503 and warn that the purchase outcome may be unknown. HTTP errors received from upstream services retain their status through the frontend, including 404 and 409. Unexpected internal failures can still return 500. Reconciliation is manual; blindly restoring stock or retrying can create incorrect inventory or duplicate orders.

Absolute administrative stock changes concurrent with purchases can override business intent. Operators should coordinate maintenance; the concurrency guarantee assumes no concurrent stock replacement or replenishment. A combined quantity/price maintenance update currently uses two statements and is not all-or-nothing. Existing databases are not migrated to add constraints, and manual database edits can violate invariants.

SQLite keeps deployment small and meets the lab persistence requirement. It provides local durability but cannot coordinate remote commits. Named volumes survive container recreation but are not backups. The deployment has no authentication, TLS, or authorization on maintenance operations and is suitable for a trusted lab, not public production exposure.

## Possible improvements
An idempotency key stored durably with a reservation and an order would let clients safely identify retries. A reservation state machine with confirmation, expiration, and reconciliation could recover incomplete purchases, but would need careful handling of late messages and repeated actions. An outbox and idempotent consumer could make eventual order recording reliable without claiming a distributed ACID transaction.

Other improvements include explicit readiness checks, structured request IDs, atomic maintenance updates, database constraints with migrations, backups and restore testing, and authenticated maintenance endpoints. These are separate extensions; the delivered scope remains Part 1.
