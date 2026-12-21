# API practice

Start PostgreSQL and the application (see README).

    curl -i -X POST http://localhost:8080/api/products \
      -H 'Content-Type: application/json' \
      -d '{"sku":"BOOK-01","name":"Sample book","price":12.50,"stock":5}'

Use the returned UUID as PRODUCT_ID in the following request.

    curl -i -X POST http://localhost:8080/api/orders \
      -H 'Content-Type: application/json' -H 'Idempotency-Key: practice-001' \
      -d '{"customerRef":"sample-1","items":[{"productId":"PRODUCT_ID","quantity":2}]}'

Expect 201, total 25.00, and stock 3. Repeat identical POST: 200 and same order ID, stock stays 3.
Change quantity with same key: 409. Use a new key with quantity 4: 409 without stock mutation.
GET /api/products, /api/products/{uuid}, /api/orders/{uuid}. Invalid body/key: 400. Unknown product/order: 404. Duplicate SKU: 409.

Keys are global for this local unauthenticated exercise; in real applications scope them to the authenticated client.
