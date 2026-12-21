# Project 7 — Transactional e-commerce checkout

## Architecture and core concepts

    Client -> Controller -> CheckoutService (@Transactional)
                               -> CommerceRepository -> PostgreSQL
                                           Flyway -> schema

Read the SQL migration first. Columns, CHECK constraints, primary/foreign keys and UNIQUE enforce invariants independent of Java. Flyway records applied versions; add a new migration rather than modifying a deployed one. JdbcTemplate uses parameter binding and participates in the same transaction.

## Milestone 1 — Catalog and migration

Run docker compose up -d --wait. Start application, inspect database:
    docker compose exec postgres psql -U learner -d commerce -c '\dt'

Implement createProduct/products/product. Understand UUID keys, numeric precision and constraint translation. Try duplicate SKU and invalid quantities.

## Milestone 2 — Atomic checkout

Implement place in starter. Claim the request key, lock each product, validate stock, reserve, insert line price snapshots, compute total, update header, return order. All within one transaction. Simulate second item failing: even earlier changes and the key claim must roll back. Explain why trusting client prices would be wrong.

## Milestone 3 — Idempotency and concurrency

Canonicalize items and fingerprint payload. A unique key prevents concurrent duplicate inserts. PostgreSQL READ COMMITTED means a new SELECT observes the committed winner. Return previous order for equivalent payload, conflict for different payload. Lock sorted product IDs to reduce deadlock risk. Run CheckoutTest, including concurrent same-key and competing stock tests.

## Milestone 4 — Production reasoning

Inspect SQL and explain locking duration, connection pool exhaustion and why remote calls should not happen inside checkout transaction. Verify every HTTP status using API.md. Add tests for missing key, duplicate line and two-item rollback. Explain why idempotency is not authentication.

## Extensions

- Add order cancellation with state transitions and stock release in one transaction.
- Add pagination and product price updates while preserving snapshots.
- Add a transactional outbox to publish OrderPlaced after commit (next project).
- Add auth-scoped idempotency keys and retention policy.

## Completion gate

- [ ] Run tests against PostgreSQL, not merely an in-memory mock.
- [ ] Explain isolation, rollback, locks, unique constraints and replay behavior.
- [ ] Demonstrate same key does not duplicate stock changes.
- [ ] Extend at least one feature and write your own tests.
