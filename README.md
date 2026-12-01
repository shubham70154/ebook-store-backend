# E-Book Store Backend

Spring Boot REST API for an e-book store. It provides user registration and HTTP Basic authentication, an admin book catalog, customer carts, checkout with inventory reservation, payments, pagination, and automatic expiry of unpaid reservations.

## Technology

- Java 21
- Spring Boot 4
- Spring Web MVC
- Spring Security with HTTP Basic authentication
- Spring Data JPA
- H2 in-memory database
- Hibernate
- Lombok
- MapStruct
- Bean Validation
- SpringDoc OpenAPI / Swagger UI
- Maven Wrapper
- JUnit 5 and Mockito

## Application features

### Authentication and authorization

- Public customer registration.
- HTTP Basic authentication.
- `CUSTOMER` role for cart, order, and payment APIs.
- `ADMIN` role for book administration and H2 console access.
- Registration and duplicate account validation.
- BCrypt password hashing.
- Environment-driven administrator bootstrap.

The `/api/auth/login` endpoint currently returns the authenticated user; it does not issue a JWT or other token. HTTP Basic credentials must be supplied with each protected request.

### Book catalog

- Public paginated book listing.
- Public paginated book search.
- Public book details lookup.
- Admin create, update, and deactivate operations.
- Active/inactive book inventory state.

### Cart

- One cart per user.
- Add, update, remove, and clear cart items.
- Pessimistic write locking for cart mutations and cart creation.
- Stock quantity validation before cart changes.

### Orders and checkout

- Idempotency-key based checkout.
- Pessimistic user and book locking.
- Cart item ordering by book ID to reduce lock deadlocks.
- Inventory reservation for 15 minutes.
- Automatic pending order creation.
- Cart clearing after successful checkout.
- Pessimistic locking for concurrent checkout attempts.

### Payments

- CREDIT_CARD and DEBIT_CARD payment strategies.
- Existing payment lookup for idempotent payment processing.
- Payment success records an order as `PAID`.
- Payment failure marks the order `PAYMENT_FAILED` and restores reserved inventory.
- Inventory and order status changes remain in the payment transaction.

### Reservation expiry

- A scheduled job runs every 60 seconds by default.
- It finds `PENDING_PAYMENT` orders whose reservation deadline passed.
- It locks the order and affected books.
- It restores reserved quantities and marks the order `EXPIRED`.

## Application startup

### Prerequisites

- JDK 21
- Windows PowerShell or a Unix shell
- No separate database installation is required when using the default H2 configuration

### Start on Windows

```powershell
Set-Location C:\MyLearning\Java\Kata\ebook-store-backend

.\mvnw.cmd spring-boot:run
```

Or run the application through the JetBrains IDE main class:

```text
com.ebookstore.EbookStoreBackendApplication
```

### Start on Unix/Linux or macOS

```bash
./mvnw spring-boot:run
```

If `mvnw` is not executable:

```bash
chmod 755 mvnw
./mvnw spring-boot:run
```

### Build and tests

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
```

Unix/Linux:

```bash
./mvnw test
./mvnw package
```

The application listens on:

```text
http://localhost:8080
```

## Environment variables

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:h2:mem:ebookstoredb;DB_CLOSE_ON_EXIT=FALSE` | JDBC database URL |
| `DB_USERNAME` | `sa` | Database username |
| `DB_PASSWORD` | `ebook@123` | Database password |
| `H2_CONSOLE_ENABLED` | `true` | Enables/disables the H2 web console |
| `APP_ADMIN_USERNAME` | `admin` | Administrator username for startup bootstrap |
| `APP_ADMIN_EMAIL` | `admin@ebook.com` | Administrator email for startup bootstrap |
| `APP_ADMIN_PASSWORD` | `Admin@123` | Plaintext administrator password; the application stores a BCrypt hash |
| `order.reservation-expiry.fixed-delay-ms` | `60000` | Reservation expiry scheduler interval in milliseconds |

The reservation expiry setting is also a Spring property and can be supplied as:

```text
ORDER_RESERVATION_EXPIRY_FIXED_DELAY_MS=60000
```

Spring relaxed binding allows hyphen-separated names to be expressed with environment-friendly uppercase underscores.

## Environment variable examples

### PowerShell

```powershell
$env:DB_URL="jdbc:h2:mem:ebookstoredb;DB_CLOSE_ON_EXIT=FALSE"
$env:DB_USERNAME="sa"
$env:DB_PASSWORD="ebook@123"

$env:H2_CONSOLE_ENABLED="true"
$env:APP_ADMIN_USERNAME="admin"
$env:APP_ADMIN_EMAIL="admin@ebook.com"
$env:APP_ADMIN_PASSWORD="Admin@123"

.\mvnw.cmd spring-boot:run
```

### Unix/Linux/macOS

```bash
export DB_URL='jdbc:h2:mem:ebookstoredb;DB_CLOSE_ON_EXIT=FALSE'
export DB_USERNAME='sa'
export DB_PASSWORD='ebook@123'

export H2_CONSOLE_ENABLED='true'
export APP_ADMIN_USERNAME='admin'
export APP_ADMIN_EMAIL='admin@ebook.com'
export APP_ADMIN_PASSWORD='Admin@123'

./mvnw spring-boot:run
```

`APP_ADMIN_PASSWORD` must be a plaintext password. `AdminBootstrap` encodes it with BCrypt before saving it. Do not place a BCrypt hash in this environment variable.

For production-like environments:

- Do not use the default H2 database.
- Set `H2_CONSOLE_ENABLED=false`.
- Use environment secrets or a secret manager.
- Replace default administrator credentials.
- Replace HTTP Basic with JWT or sessions if stateless bearer authentication is required.

## H2 database and console

The default database is in-memory. Restarting the application recreates it, and `data.sql` adds the role and sample-book seed data.

Open:

```text
http://localhost:8080/h2-console
```

The in-memory connection details are:

```text
JDBC URL: jdbc:h2:mem:ebookstoredb
Username: sa
Password: ebook@123
```

The console is restricted to users with the `ADMIN` role in Spring Security. H2 console access should be disabled outside local development.

## Swagger/OpenAPI

Swagger UI:

```text
http://localhost:8080/swagger-ui.html
```

OpenAPI document:

```text
http://localhost:8080/v3/api-docs
```

## Main API endpoints

### Authentication

```text
POST /api/auth/register
POST /api/auth/login
```

Registration example:

```http
POST /api/auth/register
Content-Type: application/json

{
  "username": "customer1",
  "email": "customer1@example.com",
  "password": "password123"
}
```

Login/example Basic authentication:

```text
Authorization: Basic base64(username:password)
```

Example:

```http
POST /api/auth/login
Authorization: Basic Y3VzdG9tZXIxOnBhc3N3b3JkMTIz
```

### Books

```text
GET  /api/books?page=0&size=20
GET  /api/books/search?keyword=Java&page=0&size=20
GET  /api/books/{id}
POST /api/admin/books
PUT  /api/admin/books/{id}
DELETE /api/admin/books/{id}
```

Public book listing and search responses use Spring `Page` JSON with fields such as:

```json
{
  "content": [],
  "pageable": {},
  "totalElements": 0,
  "totalPages": 0,
  "size": 20,
  "number": 0
}
```

Frontend clients should read results from `content`, not as a direct array.

### Cart

All cart endpoints require the `CUSTOMER` role.

```text
GET    /api/cart
POST   /api/cart/items
PUT    /api/cart/items/{itemId}
DELETE /api/cart/items/{itemId}
DELETE /api/cart
```

Add item example:

```http
POST /api/cart/items
Authorization: Basic customer-credentials
Content-Type: application/json

{
  "bookId": 1,
  "quantity": 2
}
```

Update item example:

```http
PUT /api/cart/items/10
Authorization: Basic customer-credentials
Content-Type: application/json

{
  "quantity": 3
}
```

### Orders

All order endpoints require the `CUSTOMER` role.

```text
POST /api/orders/checkout
GET  /api/orders?page=0&size=20
GET  /api/orders/{orderId}
```

Checkout example:

```http
POST /api/orders/checkout
Authorization: Basic customer-credentials
Idempotency-Key: checkout-key-001
```

`Idempotency-Key` must be nonblank and no longer than 100 characters.

Repeated checkout requests using the same key return the existing order for that user.

### Payments

Payment endpoints require the `CUSTOMER` role.

```text
POST /api/payments/{orderId}/process
```

Example:

```http
POST /api/payments/20/process
Authorization: Basic customer-credentials
Content-Type: application/json

{
  "paymentMethod": "CREDIT_CARD"
}
```

Supported payment methods:

```text
CREDIT_CARD
DEBIT_CARD
```

The current payment strategies demonstrate success processing. They do not call a real payment gateway.

## Checkout flow

1. Validate the Idempotency-Key.
2. Lock the authenticated customer row.
3. Search for an existing order with the same user and key.
4. Load and validate the cart.
5. Create a pending order with a 15-minute reservation deadline.
6. Sort cart items by book ID.
7. Pessimistically lock each book.
8. Validate availability and reservation quantity.
9. Reduce available book quantity.
10. Add snapshot information to order items.
11. Save the order and order items.
12. Clear the cart.
13. Return the order response.

If any step throws a transaction exception, the order, inventory reservation, and cart changes rollback together.

## Payment flow

1. Lock and load the order owned by the authenticated user.
2. Return an existing payment if one is already present.
3. Verify that the order is pending payment.
4. Verify that the reservation has not expired.
5. Resolve the payment strategy.
6. Process the payment result.
7. On success:
   - Mark the order paid.
   - Persist a successful payment.
8. On failure:
   - Mark the order payment-failed.
   - Lock and restore reserved book quantities.
   - Persist a failed payment.

## Expired reservation flow

1. The scheduler finds pending orders with a deadline at or before the current time.
2. It locks each expired order and its order items.
3. It locks each affected book.
4. It restores the reserved quantity.
5. It marks the order expired.

The scheduler uses fixed-delay scheduling and can be configured using `order.reservation-expiry.fixed-delay-ms` or `ORDER_RESERVATION_EXPIRY_FIXED_DELAY_MS`.

## Concurrency protection

Pessimistic write locking is used for:

- Checkout customer rows.
- Checkout books.
- Cart user and cart rows.
- Payment orders and books.
- Expired order and book processing.

Database unique constraints also protect:

- Username and email uniqueness.
- One cart per user.
- One cart item per cart/book pair.
- Idempotency keys per user.
- One payment per order.

## Error response format

Errors use a standardized JSON structure:

```json
{
  "timestamp": "2026-12-01T10:00:00",
  "status": 409,
  "message": "The request conflicts with the current state",
  "errors": {}
}
```

Validation failures include field-specific errors:

```json
{
  "timestamp": "2026-12-01T10:00:00",
  "status": 400,
  "message": "Validation failed",
  "errors": {
    "email": "Please provide a valid email address"
  }
}
```

## Project structure

```text
src/main/java/com/ebookstore/
  auth/       Registration and user lookup
  book/       Book catalog and administration
  cart/       Cart aggregate and operations
  order/      Orders, checkout components, and expiry scheduler
  payment/    Payment processing, strategies, and outcome handling
  security/   Authentication and authorization handlers
  config/     Security and application configuration
  exception/  Domain exceptions and global handler

src/main/resources/
  application.yml
  data.sql

src/test/java/
  Unit, service, and functional tests
```

## Tests

Run:

```powershell
.\mvnw.cmd test
```

Test coverage includes:

- Registration validation and duplicate checks.
- HTTP Basic authentication.
- Role authorization.
- Public and admin book operations.
- Cart operations.
- Empty-cart checkout.
- Idempotent checkout.
- Insufficient stock.
- Successful payment behavior.
- Failed payment inventory release.
- Expired reservation inventory release.
- Concurrent idempotency service behavior.

## CORS

The backend currently permits browser requests from:

```text
http://localhost:5173
```

Allowed methods:

```text
GET, POST, PUT, DELETE, OPTIONS
```

Allowed headers include:

```text
Authorization
Content-Type
Idempotency-Key
```

## Security notes

- HTTP Basic credentials are base64-encoded, not encrypted.
- Use HTTPS in deployed environments.
- The H2 console should be disabled outside local development.
- Replace default database and administrator credentials.
- Store secrets outside source control.
- Consider JWT or server sessions if HTTP Basic behavior is insufficient for the frontend architecture.

