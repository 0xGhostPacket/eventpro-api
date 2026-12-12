# EventPro Ticketing REST API — Technical Documentation & Postman Guide

## 1. Overview & Tech Stack

**EventPro** is a production-hardened event management and ticketing REST API built with:
- **Java 21** & **Spring Boot 3.4.5** (Web MVC, Data JPA, Validation, Scheduling, Security)
- **PostgreSQL 15+** (via Docker Compose for local development)
- **JWT Authentication (`jjwt` 0.12.6)** with HS256 Access Tokens (15 min) and SHA-256 hashed Refresh Tokens (7–14 days)
- **Lombok** & **MapStruct 1.6.3**
- **Springdoc OpenAPI / Swagger UI** (enabled in `dev`, disabled in `prod`)
- **JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers (PostgreSQL)**

### Package-by-Layer Architecture (`com.eventpro.api`)
- `controller/` — Thin REST controllers with `@Valid` DTOs, `@PreAuthorize`, and OpenAPI annotations
- `service/` — Transactional business logic, pessimistic locking, IDOR ownership verification, and `@Scheduled` expiration job
- `repository/` — Spring Data JPA interfaces with `LockModeType.PESSIMISTIC_WRITE` queries
- `entity/` & `entity/enums/` — JPA domain model (`InheritanceType.JOINED` for `User` hierarchy)
- `dto/` — Immutable Java `record` request/response DTOs (passwords and token hashes are never exposed)
- `mapper/` — MapStruct compile-time mappers
- `security/` — `SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `AuthenticatedUserProvider`
- `advice/` & `exception/` — `GlobalExceptionHandler` returning standardized `ErrorResponse` JSON

---

## 2. Features & Business Rules

### 2.1 Authentication & Token Lifecycle (`/api/auth/**`)
- **Public Registration (`POST /api/auth/register`):** Allows `CLIENT` and `ORGANISATEUR` only; `ADMIN` and `AGENT` are rejected (`400 Bad Request`). Passwords are encoded with **BCrypt**.
- **Login (`POST /api/auth/login`):** Authenticates via `AuthenticationManager` and issues a 15-minute HS256 Access Token + 256-bit `SecureRandom` Refresh Token.
- **Refresh Token Rotation (`POST /api/auth/refresh`):** Stores only the **SHA-256 hex hash** of each Refresh Token in `refresh_tokens`. Locks the row with `PESSIMISTIC_WRITE`, revokes the old token, and issues a new pair. Reused, revoked, or expired tokens return `401 Unauthorized`.
- **Logout (`POST /api/auth/logout`):** Revokes the submitted Refresh Token (`204 No Content`).

### 2.2 Role-Based Access Control (RBAC) & IDOR Protection
Four roles: `CLIENT`, `ORGANISATEUR`, `AGENT`, `ADMIN`.
- Enforced at three layers: URL `requestMatchers` in `SecurityConfig`, `@PreAuthorize` on controllers, and **service-layer ownership checks** using `AuthenticatedUserProvider` (never trusting client-supplied IDs).
- Cross-client reservation/payment/refund access or cross-organizer event modification returns `403 Forbidden`.

### 2.3 User Management (`/api/users/**`, `ADMIN` only)
- Paginated & sorted listing (`GET /api/users`, `/clients`, `/organizers`, `/agents`), lookup (`GET /api/users/{id}`), creation (`POST`), update (`PUT /api/users/{id}`), and deletion (`DELETE /api/users/{id}`) with duplicate email prevention.

### 2.4 Events & Promotions (`/api/events/**`, `/api/ticket-categories`, `/api/promotions/**`)
- Public users can view `PUBLISHED` events (`GET /api/events`, `GET /api/events/{id}`).
- `ORGANISATEUR` (owner) or `ADMIN` can create `DRAFT` events, attach ticket categories (`unitPrice`, `totalQuantity`, `maxQuotaPerClient`), publish (`>= 1` category and valid chronological dates required), and cancel (`CANCELLED` automatically refunds 100% of `CONFIRMED` reservations and cancels tickets).
- Promotions support `PERCENTAGE` and `FIXED_AMOUNT` discounts with date window, organizer scope, and `usageLimit`.

### 2.5 Reservations & Expiration (`/api/reservations/**`)
- Reserves tickets only for `PUBLISHED` events within `[salesOpeningDate, salesClosingDate]`.
- Locks `TicketCategoryPerEvent` rows in ascending ID order (`PESSIMISTIC_WRITE`) to prevent deadlocks and overselling.
- Enforces `availablePlaces >= requestedQuantity` and client quota (`PENDING_PAYMENT + CONFIRMED + requested <= maxQuotaPerClient`).
- Holds tickets for **10 minutes**; `ReservationExpirationScheduler` runs every **30 seconds** to expire unpaid reservations, release `reservedPlaces`, and decrement `promotion.usedCount`.

### 2.6 Idempotent Payments, Check-In & Refunds
- **Payments (`POST /api/payments`):** Supports `Idempotency-Key` header (or body field). Same key + same reservation/amount replays the existing response; same key + different payload throws `409 Conflict`. Confirms reservation and generates unique `TKT-...` tickets.
- **Check-In (`POST /api/check-in` or `/api/tickets/check-in`):** `AGENT` or `ADMIN` validates `VALID` → `USED`. Re-scanning a `USED` ticket returns `409 Conflict`.
- **Refunds (`POST /api/refunds`):** `CLIENT` (owner) or `ADMIN` receives a 100% refund if requested `>= 48 hours` before `event.startDate` and no ticket is `USED`. Requests `< 48 hours` before the event are rejected with `409 Conflict`.

### 2.7 Production Hardening (`dev` & `prod` Profiles)
- Secrets & DB credentials externalized via `SPRING_DATASOURCE_*`, `JWT_SECRET`, `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS`.
- In `prod` (`SPRING_PROFILES_ACTIVE=prod`): Swagger UI, `/v3/api-docs`, H2 console, SQL logging, and stack traces are disabled; CORS allows only explicit origins with `Authorization` header.

---

## 3. Running Locally Before Testing

1. **Start PostgreSQL:**
   ```powershell
   docker compose up -d
   ```
2. **Set `JWT_SECRET` (minimum 32 bytes / 256 bits) and run the API (`dev` profile):**
   ```powershell
   $env:JWT_SECRET = "ZGV2LW9ubHktMjU2LWJpdC1zZWNyZXQta2V5LWZvci1ldmVudHByby1hcGk="
   mvn spring-boot:run
   ```

---

## 4. Step-by-Step Postman Testing Guide

### Setup a Postman Environment
Create a Postman Environment named **EventPro Local** with variables:
- `baseUrl` = `http://localhost:8080`
- `accessToken` = *(leave empty — set after login/register)*
- `refreshToken` = *(leave empty — set after login/register)*

For every protected request below, open the **Authorization** tab → Type: **Bearer Token** → Token: `{{accessToken}}`.

---

### Step 1: Register an Organizer & a Client (Public)

#### 1.1 Register Organizer (`id` = `1`)
- **POST** `{{baseUrl}}/api/auth/register`
- **Headers:** `Content-Type: application/json`
- **Body (raw JSON):**
  ```json
  {
    "name": "Amina El Fassi",
    "email": "amina@atlas-events.ma",
    "password": "StrongPassword123!",
    "role": "ORGANISATEUR",
    "organizationName": "Atlas Events"
  }
  ```
- **Expected:** `201 Created` returning `accessToken`, `refreshToken`, `userId`, `role: "ORGANISATEUR"`.  
  *(Save `accessToken` into your environment as the Organizer token.)*

#### 1.2 Register Client (`id` = `2`)
- **POST** `{{baseUrl}}/api/auth/register`
- **Body (raw JSON):**
  ```json
  {
    "name": "Youssef",
    "email": "youssef@mail.ma",
    "password": "StrongPassword123!",
    "role": "CLIENT",
    "phone": "+212600000001"
  }
  ```
- **Expected:** `201 Created` (`role: "CLIENT"`).

#### 1.3 Negative Test — Reject `ADMIN` Registration
- **POST** `{{baseUrl}}/api/auth/register`
- **Body:** Same as above with `"role": "ADMIN"`
- **Expected:** `400 Bad Request` (`Public registration is only allowed for CLIENT and ORGANISATEUR roles`).

---

### Step 2: Login (`POST /api/auth/login`)
- **POST** `{{baseUrl}}/api/auth/login`
- **Body:**
  ```json
  {
    "email": "amina@atlas-events.ma",
    "password": "StrongPassword123!"
  }
  ```
- **Expected:** `200 OK` with fresh `accessToken` and `refreshToken`. Set `{{accessToken}}` to this Organizer token.

---

### Step 3: Create Category, Event & Promotion (As `ORGANISATEUR`)

1. **Create Ticket Category:**
   - **POST** `{{baseUrl}}/api/ticket-categories` (Bearer `{{accessToken}}`)
   - **Body:** `{"name": "VIP"}`
   - **Expected:** `201 Created` (`id: 1`).

2. **Create Event (`DRAFT`):**
   - **POST** `{{baseUrl}}/api/events` (Bearer `{{accessToken}}`)
   - **Body:**
     ```json
     {
       "organizerId": 1,
       "title": "Casablanca Tech Summit",
       "description": "Annual engineering conference",
       "location": "Casablanca",
       "salesOpeningDate": "2026-01-01T00:00:00Z",
       "salesClosingDate": "2027-12-20T18:00:00Z",
       "startDate": "2027-12-21T09:00:00Z",
       "endDate": "2027-12-21T18:00:00Z"
     }
     ```
   - **Expected:** `201 Created` (`id: 1`, `status: "DRAFT"`).

3. **Attach Category to Event:**
   - **POST** `{{baseUrl}}/api/events/1/categories` (Bearer `{{accessToken}}`)
   - **Body:**
     ```json
     {
       "categoryId": 1,
       "unitPrice": 500.00,
       "totalQuantity": 10,
       "maxQuotaPerClient": 4
     }
     ```
   - **Expected:** `201 Created` (`availablePlaces: 10`).

4. **Publish Event:**
   - **POST** `{{baseUrl}}/api/events/1/publish` (Bearer `{{accessToken}}`)
   - **Expected:** `200 OK` (`status: "PUBLISHED"`).

5. **Create Promotion:**
   - **POST** `{{baseUrl}}/api/promotions` (Bearer `{{accessToken}}`)
   - **Body:**
     ```json
     {
       "code": "TECH20",
       "discountType": "PERCENTAGE",
       "discountValue": 20.00,
       "startDate": "2026-01-01T00:00:00Z",
       "endDate": "2027-12-31T23:59:59Z",
       "usageLimit": 50,
       "organizerId": 1
     }
     ```
   - **Expected:** `201 Created`.

---

### Step 4: Reserve & Pay (Login as `CLIENT`)

1. **Login as Client (`youssef@mail.ma`):**
   - **POST** `{{baseUrl}}/api/auth/login` → update `{{accessToken}}` and `{{refreshToken}}` to the Client's tokens.

2. **Negative RBAC Test (Client trying Organizer action):**
   - **POST** `{{baseUrl}}/api/events` (Bearer Client `{{accessToken}}`)
   - **Expected:** `403 Forbidden`.

3. **Create Reservation (`id: 1`):**
   - **POST** `{{baseUrl}}/api/reservations` (Bearer Client `{{accessToken}}`)
   - **Body:**
     ```json
     {
       "clientId": 2,
       "lines": [
         { "ticketCategoryPerEventId": 1, "quantity": 2 }
       ],
       "promoCode": "TECH20"
     }
     ```
   - **Expected:** `201 Created` (`subtotalAmount: 1000.00`, `discountAmount: 200.00`, `totalAmount: 800.00`).

4. **Pay Idempotently (`id: 1`):**
   - **POST** `{{baseUrl}}/api/payments` (Bearer Client `{{accessToken}}`)
   - **Headers:** `Idempotency-Key: pay-res-1-attempt-1`
   - **Body:**
     ```json
     {
       "reservationId": 1,
       "amount": 800.00
     }
     ```
   - **Expected:** `201 Created` with 2 issued tickets (`TKT-...`). Send the exact same request again to verify idempotent replay, or change `amount` to `500.00` to verify `409 Conflict`.

---

### Step 5: Refund, Refresh Token Rotation & Logout

1. **Request Refund (`>= 48h` before event):**
   - **POST** `{{baseUrl}}/api/refunds` (Bearer Client `{{accessToken}}`)
   - **Body:**
     ```json
     {
       "paymentId": 1,
       "clientId": 2,
       "reason": "Unable to attend"
     }
     ```
   - **Expected:** `201 Created` (`status: "APPROVED"`).

2. **Rotate Refresh Token:**
   - **POST** `{{baseUrl}}/api/auth/refresh`
   - **Body:** `{"refreshToken": "{{refreshToken}}"}`
   - **Expected:** `200 OK` with a new `accessToken` + `refreshToken`. Re-sending the old `refreshToken` returns `401 Unauthorized`.

3. **Logout:**
   - **POST** `{{baseUrl}}/api/auth/logout`
   - **Body:** `{"refreshToken": "<newRefreshToken>"}`
   - **Expected:** `204 No Content`. Calling `/api/auth/refresh` afterward returns `401 Unauthorized`.
