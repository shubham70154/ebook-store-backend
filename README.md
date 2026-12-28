# E-Book Store Backend

This repository contains the Spring Boot backend for an online e-book store. It provides the APIs for customer
registration, browsing books, managing a cart, checkout, payment simulation, and order history.

The React frontend is maintained separately. The backend is organized into controllers, services, and repositories, with
the business rules kept in the service and domain layers.

## What the application does

### Authentication and users

- Customer registration with request validation.
- Password hashing using BCrypt.
- HTTP Basic authentication for protected endpoints.
- Two application roles: `CUSTOMER` and `ADMIN`.
- A customer cart is created or retrieved through the cart workflow.
- Optional administrator creation during application startup using environment variables.
- CSRF protection is currently disabled in the Spring Security configuration.

The login endpoint returns the currently authenticated user's details. It does not issue a JWT or create an application
login token. The frontend sends HTTP Basic credentials when calling protected endpoints.

### Book catalogue and inventory

- Public, paginated book listing.
- Public book details and keyword search.
- Admin-only book creation, update, and deactivation.
- Separate `totalQuantity` and `availableQuantity` values.
- Validation to prevent invalid stock quantities.
- Pessimistic locking for inventory operations that need to coordinate concurrent requests.

### Shopping cart

- One cart per customer.
- Add a book to the cart.
- Update or remove a cart item.
- Clear the cart.
- Calculate item totals and cart subtotal.
- Persist carts and cart items in the database.
- Validate that a book is active and has sufficient stock before adding it to the cart.

Adding a book to a cart does not reserve stock. Stock is reserved during checkout.

### Checkout and orders

- Checkout requires an `Idempotency-Key` request header.
- Prevents duplicate orders for the same customer and idempotency key.
- Validates the cart before checkout.
- Locks the customer and books while creating the order.
- Reserves available inventory.
- Stores book details and prices in order items as an order-time snapshot.
- Creates an order with `PENDING_PAYMENT` status.
- Clears the cart after the order is saved.
- Provides paginated order history and order details for the signed-in customer.

The current checkout service uses a 15-minute reservation period. The YAML exposes `ORDER_RESERVATION_MINUTES`, but the
service currently uses a constant, so changing that environment variable does not change checkout expiry until the
property is wired into the service.

### Payments

- Payment processing through a `PaymentStrategy` abstraction.
- Supported methods: `CREDIT_CARD` and `DEBIT_CARD`.
- Demo payment strategies return simulated successful payment results.
- A successful payment changes the order status to `PAID`.
- The payment service also handles a failed strategy result by marking the order as `PAYMENT_FAILED` and releasing
  reserved inventory.
- Existing payment records are checked before processing another payment request.

This project does not connect to a real payment gateway. The payment strategies are for demonstrating the application
flow and the Strategy pattern.

### Reservation expiry

- A scheduled task checks for expired pending-payment orders.
- The default scheduler interval is 60 seconds.
- Expired orders are locked before they are processed.
- Reserved quantities are returned to book inventory.
- The order status changes to `EXPIRED`.

## Technologies used

| Area                  | Technology                                          |
|-----------------------|-----------------------------------------------------|
| Language              | Java 21                                             |
| Framework             | Spring Boot 4.1.2                                   |
| REST API              | Spring Web MVC                                      |
| Security              | Spring Security, HTTP Basic, BCrypt (CSRF disabled) |
| Persistence           | Spring Data JPA, Hibernate                          |
| Database              | H2 in-memory database by default                    |
| Validation            | Jakarta Bean Validation                             |
| Object mapping        | MapStruct                                           |
| Boilerplate reduction | Lombok                                              |
| API documentation     | Springdoc OpenAPI / Swagger UI                      |
| Build                 | Maven                                               |
| Testing               | JUnit 5, Mockito, Spring Boot Test                  |

## Running the application

You need **Java 21** and **Maven** installed. The default H2 database runs in memory, so there is no separate database
to install.

Open a terminal in the backend project folder (the folder containing `pom.xml`) and run:

```bash
mvn clean
mvn compile
mvn test
mvn spring-boot:run
```

That's enough to clean the previous build, compile the code, run the tests, and start the API.

The application is available at:

```text
http://localhost:8080
```

To create a runnable JAR instead of starting the app directly:

```bash
mvn clean package
java -jar target/ebook-store-backend-0.0.1-SNAPSHOT.jar
```

## Configuration

The application reads configuration from `src/main/resources/application.yml`. The current configuration uses
environment-variable placeholders so local defaults can be overridden at startup.

| Environment variable                | Default                                           | Purpose                                                                                                                                   |
|-------------------------------------|---------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------|
| `SERVER_PORT`                       | `8080`                                            | HTTP server port.                                                                                                                         |
| `DB_URL`                            | `jdbc:h2:mem:ebookstoredb;DB_CLOSE_ON_EXIT=FALSE` | JDBC URL.                                                                                                                                 |
| `DB_DRIVER`                         | `org.h2.Driver`                                   | JDBC driver class.                                                                                                                        |
| `DB_USERNAME`                       | `sa`                                              | Database username.                                                                                                                        |
| `DB_PASSWORD`                       | Empty                                             | Database password.                                                                                                                        |
| `H2_CONSOLE_ENABLED`                | `false`                                           | Enables or disables the H2 console.                                                                                                       |
| `JPA_DDL_AUTO`                      | `update`                                          | Hibernate schema handling.                                                                                                                |
| `JPA_SHOW_SQL`                      | `false`                                           | Enables Hibernate SQL logging through JPA.                                                                                                |
| `APP_ADMIN_USERNAME`                | Empty                                             | Initial administrator username.                                                                                                           |
| `APP_ADMIN_EMAIL`                   | Empty                                             | Initial administrator email.                                                                                                              |
| `APP_ADMIN_PASSWORD`                | Empty                                             | Initial administrator password.                                                                                                           |
| `APP_CORS_ALLOWED_ORIGIN`           | `http://localhost:5173`                           | Declared CORS origin setting. **Currently not wired into `SecurityConfig`; the allowed origin is hard-coded as `http://localhost:5173`.** |
| `ORDER_RESERVATION_MINUTES`         | `15`                                              | Declared reservation duration. **Currently not wired into `OrderServiceImpl`; checkout uses a hard-coded 15-minute constant.**            |
| `ORDER_RESERVATION_EXPIRY_DELAY_MS` | `60000`                                           | Scheduler fixed delay in milliseconds; this property is read by `ExpiredReservationScheduler`.                                            |

The YAML also sets `spring.sql.init.mode: always` directly, so `data.sql` is run during application startup. It is not
currently exposed through an environment-variable placeholder.

### Initial administrator

The administrator bootstrap creates an admin only when all three values are nonblank:

```text
APP_ADMIN_USERNAME
APP_ADMIN_EMAIL
APP_ADMIN_PASSWORD
```

If any of the three values is blank, administrator creation is skipped. The current `AdminBootstrap` does not fail
startup when only some values are supplied. The password is encoded with BCrypt before it is saved.

For example, in PowerShell:

```powershell
$env:APP_ADMIN_USERNAME = "storeadmin"
$env:APP_ADMIN_EMAIL = "admin@example.com"
$env:APP_ADMIN_PASSWORD = "ChangeThisPassword123"
mvn spring-boot:run
```

On macOS/Linux, set the same variables with `export` before running `mvn spring-boot:run`.

Use a unique secret outside local development. Do not commit real credentials to source control.

### H2 database and sample data

The default database is in-memory:

```text
jdbc:h2:mem:ebookstoredb;DB_CLOSE_ON_EXIT=FALSE
```

The application uses `data.sql` to insert the `CUSTOMER` and `ADMIN` roles and a small set of sample books. With the
supplied `spring.sql.init.mode: always` setting, the script runs during application startup. Its insert statements check
whether the role or sample book already exists before inserting it.

Because the default database is in-memory, data is lost when the application stops.

The H2 console is disabled by default. To enable it for local development:

```powershell
$env:H2_CONSOLE_ENABLED = "true"
```

Then open:

```text
http://localhost:8080/h2-console
```

Use the JDBC URL, username, and password configured through `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. Access to the
console is restricted to the `ADMIN` role. Disable it outside local development.

### JPA schema handling

The supplied configuration uses:

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: ${JPA_DDL_AUTO:update}
    open-in-view: false
```

`update` is convenient during local development. For a deployed environment, use a database migration tool and set
`JPA_DDL_AUTO=validate` after the schema is managed by migrations.

## How the backend is structured

The frontend and backend are separate applications. The React application calls the backend through REST endpoints and
exchanges JSON request and response bodies.

```mermaid
flowchart LR
    UI["React Frontend"] -->|" HTTP / JSON "| CORS["CORS Configuration"]
    CORS --> SEC["Spring Security Filter Chain"]
    SEC --> CTRL["REST Controllers"]
    CTRL --> SVC["Service Layer"]
    SVC --> MAP["MapStruct Mappers"]
    SVC --> REPO["Spring Data JPA Repositories"]
    REPO --> DB[("H2 Database")]
    SCHED["Reservation Expiry Scheduler"] --> REPO
    SVC --> DOMAIN["Domain Entities"]
    DOMAIN --> REPO
```

### Request flow

1. The React frontend sends an HTTP request to the backend.
2. Spring Security checks authentication and authorization. CSRF is disabled in the current configuration.
3. The matching controller validates the request and calls a service.
4. The service applies the business rules and coordinates repository operations.
5. Repositories use Spring Data JPA and Hibernate to read or update the database.
6. MapStruct converts entities into response DTOs.
7. The controller returns the response to the frontend.

Controllers do not contain the main business logic. The service layer coordinates the use cases, while entities protect
rules that belong to the domain model.

## Package structure

```text
src
├── main
│   ├── java/com/ebookstore
│   │   ├── auth
│   │   │   ├── config
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   ├── entity
│   │   │   ├── mapper
│   │   │   ├── repository
│   │   │   └── service
│   │   ├── book
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   ├── entity
│   │   │   ├── mapper
│   │   │   ├── repository
│   │   │   └── service
│   │   ├── cart
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   ├── entity
│   │   │   ├── mapper
│   │   │   ├── repository
│   │   │   └── service
│   │   ├── config
│   │   ├── exception
│   │   ├── order
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   ├── entity
│   │   │   ├── mapper
│   │   │   ├── repository
│   │   │   ├── scheduler
│   │   │   └── service
│   │   ├── payment
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   ├── entity
│   │   │   ├── mapper
│   │   │   ├── repository
│   │   │   └── service
│   │   │       └── strategy
│   │   └── security
│   └── resources
│       ├── application.yml
│       └── data.sql
└── test
    └── java/com/ebookstore
```

The feature packages keep related controllers, services, repositories, entities, DTOs, and mappers together. Shared
configuration and exception handling live under `config` and `exception`.

## Important application flows

### Customer registration and authentication

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant React
    participant Security as Spring Security
    participant Auth as AuthController
    participant Service as AuthService
    participant DB as Repositories / H2
    Customer ->> React: Submit registration details
    React ->> Auth: POST /api/v1/auth/register
    Auth ->> Service: register(request)
    Service ->> DB: Check duplicate username/email
    Service ->> DB: Load CUSTOMER role
    Service ->> DB: Save customer
    DB -->> Service: Saved user
    Service -->> Auth: UserResponseDto
    Auth -->> React: 201 Created
    Customer ->> React: Sign in
    React ->> Security: Request with HTTP Basic credentials
    Security -->> React: Authentication result
    React ->> Auth: POST /api/v1/auth/login
    Auth -->> React: Current user details
```

`POST /api/v1/auth/login` is protected by HTTP Basic authentication. The credentials are checked by Spring Security; the
endpoint returns the current user's profile and roles. It does not create a JWT. CSRF is disabled in the current
security configuration.

### Checkout and inventory reservation

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant React
    participant Controller as OrderController
    participant Service as OrderService
    participant UserRepo as UserRepository
    participant CartRepo as CartRepository
    participant BookRepo as BookRepository
    participant OrderRepo as OrderRepository
    participant DB as H2 Database
    Customer ->> React: Click Checkout
    React ->> Controller: POST /api/v1/orders/checkout
    Note over React, Controller: HTTP Basic + Idempotency-Key
    Controller ->> Service: checkout(username, key)
    Service ->> UserRepo: Lock customer row
    Service ->> OrderRepo: Find existing order for key
    alt Order already exists
        OrderRepo -->> Service: Existing order
        Service -->> Controller: Existing order response
    else New checkout
        Service ->> CartRepo: Load customer cart
        Service ->> BookRepo: Lock books in ascending ID order
        Service ->> Service: Validate active books and available quantity
        Service ->> Service: Reserve inventory and create order items
        Service ->> OrderRepo: Save pending-payment order
        Service ->> CartRepo: Clear cart
        Service -->> Controller: Order response
    end
    Controller -->> React: 201 Created
```

Checkout creates an order with `PENDING_PAYMENT` status and a reservation expiry time. The default reservation duration
is 15 minutes. The inventory update, order creation, and cart clearing are performed within a transaction.

### Payment processing

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant React
    participant Controller as PaymentController
    participant Service as PaymentService
    participant Strategy as PaymentStrategy
    participant DB as Repositories / H2
    Customer ->> React: Choose payment method
    React ->> Controller: POST /api/v1/payments/{orderId}/process
    Note over React, Controller: HTTP Basic
    Controller ->> Service: processPayment(username, orderId, method)
    Service ->> DB: Lock and load customer's order
    Service ->> DB: Check existing payment
    Service ->> DB: Validate status and reservation expiry
    Service ->> Strategy: Process order
    alt Payment successful
        Strategy -->> Service: SUCCESS result
        Service ->> DB: Mark order PAID and save payment
    else Payment strategy returns failure
        Strategy -->> Service: FAILED result
        Service ->> DB: Mark order PAYMENT_FAILED
        Service ->> DB: Release reserved inventory
        Service ->> DB: Save failed payment
    end
    Service -->> Controller: PaymentResponseDto
    Controller -->> React: Payment response
```

The included card strategies currently simulate successful payments. The failure branch is handled by the payment
service, but the current demo strategies do not call an external provider or generate a real payment failure.

### Automatic reservation expiry

```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as ExpiredReservationScheduler
    participant OrderRepo as OrderRepository
    participant BookRepo as BookRepository
    participant DB as H2 Database
    Scheduler ->> OrderRepo: Find expired PENDING_PAYMENT orders
    OrderRepo -->> Scheduler: Expired orders
    loop For each expired order
        Scheduler ->> OrderRepo: Lock order
        Scheduler ->> BookRepo: Lock books in ascending ID order
        Scheduler ->> DB: Restore reserved quantities
        Scheduler ->> DB: Mark order EXPIRED
    end
    Note over Scheduler, DB: Changes run in a transaction
```

The scheduler runs with a fixed delay configured by `order.reservation-expiry.fixed-delay-ms`. The default is 60,000
milliseconds (60 seconds).

## API endpoints

The default API base URL is:

```text
http://localhost:8080
```

Swagger UI:

```text
http://localhost:8080/swagger-ui.html
```

OpenAPI JSON:

```text
http://localhost:8080/v3/api-docs
```

### Authentication

| Method | Endpoint                | Access        | Description                                                                      |
|--------|-------------------------|---------------|----------------------------------------------------------------------------------|
| `POST` | `/api/v1/auth/register` | Public        | Registers a customer.                                                            |
| `POST` | `/api/v1/auth/login`    | Authenticated | Returns the currently authenticated user's details. Uses HTTP Basic credentials. |

Registration request:

```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "username": "customer1",
  "email": "customer1@example.com",
  "password": "Customer@123"
}
```

The registration endpoint creates a `CUSTOMER` account. The response contains the user's ID, username, email, and roles.
It does not contain the password.

### Books

Book listing and lookup endpoints are public.

| Method | Endpoint                                           | Access | Description            |
|--------|----------------------------------------------------|--------|------------------------|
| `GET`  | `/api/v1/books?page=0&size=20`                     | Public | Lists active books.    |
| `GET`  | `/api/v1/books/{id}`                               | Public | Gets one active book.  |
| `GET`  | `/api/v1/books/search?keyword=java&page=0&size=20` | Public | Searches active books. |

Pagination defaults to page `0` and size `20`. The maximum page size is `100`. Results are sorted by creation time in
descending order.

### Admin book management

All endpoints in this section require the `ADMIN` role.

| Method   | Endpoint                   | Description           |
|----------|----------------------------|-----------------------|
| `POST`   | `/api/v1/admin/books`      | Creates a book.       |
| `PUT`    | `/api/v1/admin/books/{id}` | Updates book details. |
| `DELETE` | `/api/v1/admin/books/{id}` | Deactivates a book.   |

Create book request:

```json
{
  "title": "Spring in Action",
  "author": "Craig Walls",
  "description": "A practical guide to Spring.",
  "price": 720.00,
  "totalQuantity": 20,
  "category": "Programming",
  "coverImageUrl": null
}
```

### Cart

All cart endpoints require the `CUSTOMER` role.

| Method   | Endpoint                      | Description                          |
|----------|-------------------------------|--------------------------------------|
| `GET`    | `/api/v1/cart`                | Gets the signed-in customer's cart.  |
| `POST`   | `/api/v1/cart/items`          | Adds a book to the cart.             |
| `PUT`    | `/api/v1/cart/items/{itemId}` | Changes the quantity of a cart item. |
| `DELETE` | `/api/v1/cart/items/{itemId}` | Removes a cart item.                 |
| `DELETE` | `/api/v1/cart`                | Clears the cart.                     |

Add cart item request:

```json
{
  "bookId": 1,
  "quantity": 2
}
```

Update cart item request:

```json
{
  "quantity": 3
}
```

The cart response includes the cart ID, items, total quantity, and subtotal. Each item includes book information,
quantity, unit price, line total, and availability.

### Orders

All order endpoints require the `CUSTOMER` role.

| Method | Endpoint                        | Description                                         |
|--------|---------------------------------|-----------------------------------------------------|
| `POST` | `/api/v1/orders/checkout`       | Creates an order from the current cart.             |
| `GET`  | `/api/v1/orders?page=0&size=20` | Gets the signed-in customer's order history.        |
| `GET`  | `/api/v1/orders/{orderId}`      | Gets one order belonging to the signed-in customer. |

Checkout requires an idempotency key:

```http
POST /api/v1/orders/checkout
Idempotency-Key: checkout-2026-0001
```

The key must be nonblank and no longer than 100 characters. Repeating checkout with the same key for the same customer
returns the existing order instead of creating another one.

Order statuses:

| Status            | Meaning                                           |
|-------------------|---------------------------------------------------|
| `PENDING_PAYMENT` | Checkout is complete and payment is awaited.      |
| `PAID`            | Payment succeeded.                                |
| `PAYMENT_FAILED`  | Payment processing returned a failure.            |
| `EXPIRED`         | The reservation expired before payment completed. |

### Payments

All payment endpoints require the `CUSTOMER` role.

| Method | Endpoint                             | Description                                 |
|--------|--------------------------------------|---------------------------------------------|
| `POST` | `/api/v1/payments/{orderId}/process` | Processes payment for the customer's order. |

Payment request:

```json
{
  "paymentMethod": "CREDIT_CARD"
}
```

Supported payment methods:

```text
CREDIT_CARD
DEBIT_CARD
```

Payment statuses are `SUCCESS` and `FAILED`. Payment is simulated; no card number, CVV, or real payment credentials are
accepted by this API.

## Calling the API from the React frontend

The current backend uses stateless HTTP Basic authentication. CSRF protection is explicitly disabled in `SecurityConfig`
using `csrf(AbstractHttpConfigurer::disable)`. Therefore, the frontend does not need to call a CSRF initialization
endpoint or send an `X-XSRF-TOKEN` header.

For protected endpoints, send the `Authorization: Basic ...` header. Public book browsing and customer registration do
not require authentication. The `/api/v1/auth/login` endpoint itself is protected by HTTP Basic and returns the
authenticated user's profile; it does not issue a JWT or create a login session.

Example request from a React application:

```javascript
const credentials = btoa(`${username}:${password}`);

const response = await fetch("http://localhost:8080/api/v1/cart", {
    method: "GET",
    headers: {
        Authorization: `Basic ${credentials}`
    }
});
```

Example state-changing request:

```javascript
await fetch("http://localhost:8080/api/v1/cart/items", {
    method: "POST",
    headers: {
        "Content-Type": "application/json",
        Authorization: `Basic ${credentials}`
    },
    body: JSON.stringify({
        bookId: 1,
        quantity: 2
    })
});
```

**Security note:** CSRF is disabled in the current implementation. This is a deliberate description of the current code,
not a general recommendation for browser-based production authentication. Before production use, review the
authentication model and enable an appropriate CSRF strategy if credentials are automatically attached by the browser.
Do not store real production passwords in browser local storage.

## Design choices

The project uses patterns where they solve a real problem in the application.

| Pattern / concept    | Where it is used                                                                                              | Why it is used                                                                    |
|----------------------|---------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------|
| Layered architecture | Controllers, services, repositories                                                                           | Separates HTTP, business logic, and persistence responsibilities.                 |
| Repository pattern   | `BookRepository`, `CartRepository`, `OrderRepository`, and others                                             | Keeps database access behind repository interfaces.                               |
| Strategy pattern     | `PaymentStrategy`, `CreditCardPaymentStrategy`, `DebitCardPaymentStrategy`                                    | Allows payment methods to have separate implementations behind one contract.      |
| Factory method       | Static creation methods such as `Book.create()`, `Cart.createFor()`, `Order.create()`, and `Payment.create()` | Keeps object creation and initial validation close to the entity.                 |
| Data Mapper          | MapStruct mapper interfaces                                                                                   | Converts entities to response DTOs without exposing JPA entities through the API. |
| Dependency injection | Constructor injection through Spring                                                                          | Supplies collaborators and makes services easier to test.                         |
| DTO pattern          | Request and response DTOs                                                                                     | Defines the API contract independently of persistence entities.                   |

### Strategy pattern in payment processing

`PaymentServiceImpl` finds a `PaymentStrategy` by its `PaymentMethod`. Each strategy implements the same interface:

```java
public interface PaymentStrategy {

    PaymentMethod getPaymentMethod();

    PaymentProcessingResult process(Order order);
}
```

The current implementations are:

- `CreditCardPaymentStrategy`
- `DebitCardPaymentStrategy`

The payment service does not need separate `if/else` branches for each payment implementation. A new method can be
introduced by implementing the same interface and registering it as a Spring component.

### Other design and engineering practices

- **Encapsulation:** entities expose business methods for operations such as reserving or releasing book quantity and
  changing order status.
- **Single Responsibility Principle:** controllers handle HTTP requests, services coordinate use cases, repositories
  handle persistence, and payment strategies handle payment-specific behaviour.
- **Open/Closed Principle:** payment processing can support another strategy without rewriting the payment service's
  selection flow.
- **Dependency Inversion:** services use interfaces such as `PaymentService`, `BookService`, and `PaymentStrategy` where
  an abstraction is useful.
- **Transaction management:** service methods use `@Transactional` to group related database changes.
- **Idempotency:** checkout uses a customer-scoped idempotency key to avoid creating duplicate orders for a repeated
  request.
- **Concurrency control:** repository-level pessimistic locks serialize selected operations that can happen
  concurrently. The current `Book` entity does not use JPA `@Version` optimistic locking.

The application is a layered monolith. It is not a microservices or event-driven architecture, and it does not use the
Saga pattern.

## Running the tests

The backend tests use JUnit 5, Mockito, and Spring Boot's test support. Run the complete test suite from the backend
project folder with:

```bash
mvn test
```

The test suite should cover the important behaviour in each feature:

- Authentication and registration validation.
- Book creation, lookup, and inventory rules.
- Cart operations and quantity validation.
- Checkout, idempotency, and inventory reservation.
- Payment success and failure handling.
- Expired reservation processing.
- Security rules and access by role.
- API validation and exception responses.

A passing test run confirms the tests that exist are passing; it does not by itself prove a particular code coverage
percentage. Use a coverage report when reporting coverage.

## HTTP responses

The API uses standard HTTP status codes. Common responses include:

| Status                      | Meaning                                                                                                       |
|-----------------------------|---------------------------------------------------------------------------------------------------------------|
| `200 OK`                    | Request completed successfully.                                                                               |
| `201 Created`               | A resource was created, such as a customer or order.                                                          |
| `204 No Content`            | Request completed without a response body.                                                                    |
| `400 Bad Request`           | Request validation or parameter error.                                                                        |
| `401 Unauthorized`          | Authentication is missing or invalid.                                                                         |
| `403 Forbidden`             | Authenticated user does not have permission to access the resource.                                           |
| `404 Not Found`             | Requested resource does not exist.                                                                            |
| `405 Method Not Allowed`    | HTTP method is not supported for the endpoint.                                                                |
| `409 Conflict`              | Business conflict, such as insufficient inventory or an order that cannot transition from its current status. |
| `500 Internal Server Error` | Unexpected server-side error.                                                                                 |

Validation and application errors are handled centrally by `GlobalExceptionHandler`. Security authentication and
access-denied errors are handled by the configured Spring Security handlers.

## Main domain objects

The main domain entities are:

- `User` and `Role`
- `Book`
- `Cart` and `CartItem`
- `Order` and `OrderItem`
- `Payment`

A cart belongs to a customer and contains cart items. Each cart item refers to a book and stores the requested quantity.

An order belongs to a customer and contains order items. Order items retain the book title, author, unit price, and
quantity used at checkout. This means the order history does not depend on later edits to the book catalogue.

A payment belongs to an order and records the amount, method, status, and transaction reference.

## Inventory and concurrent requests

The application keeps two inventory values on a book:

- `totalQuantity`: total stock maintained by the administrator.
- `availableQuantity`: stock that can currently be reserved.

Adding a book to a cart does not reserve stock. During checkout, the application locks the customer row and then locks
the required book rows, checks that each book is active and has enough available quantity, and reserves the requested
quantity. Checkout and reservation expiry process book IDs in ascending order before acquiring book locks. A consistent
lock order helps reduce the chance of deadlocks when concurrent operations involve overlapping books.

The current implementation uses **pessimistic database locks** through Spring Data JPA repository methods annotated with
`@Lock(LockModeType.PESSIMISTIC_WRITE)`. These locks are used for selected user, book, and order operations that must be
serialized.

## Logging

The application uses SLF4J logging through Lombok's `@Slf4j` annotation. Logs are added around important operations such
as registration, cart changes, checkout, payment processing, and reservation expiry.

Avoid logging passwords, Basic authentication headers, or other credentials.

## Current scope and limitations

- The backend is a single Spring Boot application with a layered architecture.
- The default database is an in-memory H2 database.
- Authentication uses HTTP Basic; the login endpoint does not issue JWTs.
- CSRF protection is disabled in the current Spring Security configuration.
- Payments are simulated and are not connected to a payment provider.
- The current credit-card and debit-card demo strategies return successful results.
- The reservation scheduler runs inside the application process.
- The React frontend is maintained separately and is not part of this backend repository.
- `APP_CORS_ALLOWED_ORIGIN` and `ORDER_RESERVATION_MINUTES` are present in YAML but are not yet consumed by the current
  Java configuration/service code.
- H2 and Hibernate's automatic schema update are intended for local development, not as a production database strategy.

## Application flow at a glance

The backend covers the main online bookstore workflow:

```text
Register Customer
       |
       v
Authenticate with HTTP Basic
       |
       v
Browse Books
       |
       v
Manage Shopping Cart
       |
       v
Checkout
       |
       v
Validate and Reserve Inventory
       |
       v
Create Pending Order
       |
       v
Process Payment
       |
       +----------------------+
       |                      |
       v                      v
     Paid              Payment Failed
                              |
                              v
                     Release Reserved Stock

Unpaid reservations are also released by the expiry scheduler.
```
