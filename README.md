# E-commerce Backend

Project 7 · Build a PostgreSQL-backed checkout API with atomic reservation, price snapshots, idempotency and safe concurrent ordering.

## Starter branch

Implement the TODOs in the supplied service or processing classes. Tests compile but intentionally fail until implemented.

## Learning workflow

The **main** branch contains the tested reference. The **starter** branch contains commented TODOs in key business methods. Read LEARNING.md and API.md before implementing. Make your own branch from starter, work milestone by milestone, and consult main only after attempting the task. Starter tests are expected to fail until implemented.

Requirements: Java 17+, Maven 3.9 recommended, Git, Docker with Compose v2. These projects use Spring Boot 4.0.10 and real local infrastructure. Docker downloads images; Maven downloads dependencies on first run.

    git clone https://github.com/unknown-creator001/spring-boot-ecommerce-backend.git
    cd spring-boot-ecommerce-backend
    git switch starter
    git switch -c my-learning

    docker compose up -d --wait
    mvn test
    mvn spring-boot:run

API: http://localhost:8080. See API.md for product and checkout requests. Flyway creates the database schema from versioned SQL.

Run mvn verify to compile, integrate-test and package. Run main to inspect the reference. GitHub Actions verifies main and compiles starter. Stop containers when finished (down -v deletes local test data).

## Boundaries

Single service, one PostgreSQL database, no card payments, auth, tax, currency conversion or shipping. Inventory is reserved at checkout; cancellation/release is an extension. Synthetic prices use one teaching currency.

This is an educational, localhost-only project. Use synthetic data and never expose it publicly with demo credentials. Do not mistake the reference for a deployed production service.
