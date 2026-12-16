# EventPro

![EventPro API Banner](assets/eventpro-banner.jpg)

**EventPro** is an event management and ticketing application that allows organizers to create and manage events while enabling customers to discover events, reserve tickets, and manage their bookings.

The application provides a centralized platform for managing the complete event ticketing process, from event creation to ticket validation.

## Objectives

- Simplify event creation and management.
- Make event discovery and ticket reservations easier for customers.
- Ensure accurate ticket availability and reservation management.
- Provide a reliable ticket validation process.
- Manage payments, promotions, cancellations, and refunds.

## User Roles

EventPro supports four main user roles:

| Role | Description |
|---|---|
| **ADMIN** | Manages the platform, users, and overall activities. |
| **ORGANIZER** | Creates and manages events, ticket categories, and event-related information. |
| **CLIENT** | Browses events, reserves tickets, and manages personal bookings. |
| **AGENT** | Validates tickets and manages event entry. |

## Main Features

### Event Management
- Create, update, publish, and cancel events.
- Manage event descriptions, dates, locations, and available capacity.
- Organize tickets into different categories.
- Monitor ticket sales and reservations.

### Event Discovery
- Browse available events.
- View event details, dates, locations, and ticket categories.
- Discover available tickets and their prices.

### Ticket Reservations
- Reserve tickets for available events.
- Temporarily hold ticket availability during the reservation process.
- Complete or cancel reservations.
- Prevent tickets from being reserved beyond the available capacity.

### Payments
- Process ticket payments.
- Track payment status.
- Handle successful, failed, and cancelled payments.
- Prevent duplicate payment processing.

### Promotions
- Apply promotional codes when making reservations.
- Support discounts and promotional offers.
- Validate promotional code eligibility.

### Digital Tickets
- Generate a unique QR code for each confirmed ticket.
- Allow customers to access their tickets.
- Validate tickets at the event entrance.
- Prevent the same ticket from being used more than once.

### Refunds and Cancellations
- Allow eligible customers to request refunds.
- Automatically apply the refund policy.
- Process full refunds when an organizer cancels an event.
- Track refund requests and their statuses.

## Important Business Rules

- A reservation temporarily holds the requested tickets for **10 minutes**.
- If the reservation is not completed within this period, the tickets become available again.
- A reservation cannot exceed the remaining ticket capacity.
- A ticket is issued only after successful payment.
- Each ticket has a unique QR code.
- A validated ticket cannot be used again.
- Customers are eligible for a full refund when requesting cancellation at least **48 hours before the event**.
- Customer refund requests made less than 48 hours before the event are not eligible for a refund.
- If an organizer cancels an event, customers receive a full refund.

## Application Workflow

1. An organizer creates and publishes an event.
2. Customers browse available events.
3. A customer selects an event and chooses the desired tickets.
4. The reservation temporarily holds the selected tickets for 10 minutes.
5. The customer completes the payment.
6. Once payment is successful, the reservation is confirmed and digital tickets are generated.
7. The customer presents the QR code at the event entrance.
8. An agent validates the ticket.
9. The ticket is marked as used and cannot be validated again.

## Project Scope

EventPro covers the main activities involved in event ticketing:

- Event and ticket management.
- Customer reservations.
- Payment processing.
- Promotional offers.
- Digital ticket generation.
- Entry validation.
- Refunds and event cancellations.
- User and role management.

## Project Goal

The goal of EventPro is to provide a reliable and straightforward event ticketing experience for customers, organizers, administrators, and event agents, while ensuring that reservations, payments, and ticket validation follow clearly defined business rules.


---

## Getting Started

### Prerequisites
- Java 21+
- Maven 3.9+ (or Maven Wrapper)
- Docker & Docker Compose (for local PostgreSQL 15+ and Testcontainers)

### 1. Start PostgreSQL
```bash
docker compose up -d
```

### 2. Run the Application
```bash
mvn spring-boot:run
```

### 3. Swagger UI & OpenAPI
- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

### 4. Run Tests
```bash
mvn test
```

---

## `curl` End-to-End Walkthrough

### 1. Register an Organizer, Client, and Control Agent
```bash
curl -s -X POST http://localhost:8080/api/users/organizers \
  -H "Content-Type: application/json" \
  -d '{"name":"Amina","email":"amina@org.ma","organizationName":"Atlas Events"}'

curl -s -X POST http://localhost:8080/api/users/clients \
  -H "Content-Type: application/json" \
  -d '{"name":"Youssef","email":"youssef@mail.ma","phone":"+212600000001"}'

curl -s -X POST http://localhost:8080/api/users/agents \
  -H "Content-Type: application/json" \
  -d '{"name":"Karim","email":"karim@gate.ma"}'
```

### 2. Create a Ticket Category, Event, Attach Category, and Publish
```bash
curl -s -X POST http://localhost:8080/api/ticket-categories \
  -H "Content-Type: application/json" \
  -d '{"name":"VIP"}'

curl -s -X POST http://localhost:8080/api/events \
  -H "Content-Type: application/json" \
  -d '{
    "organizerId": 1,
    "title": "Casablanca Tech Summit",
    "description": "Annual conference",
    "location": "Casablanca",
    "salesOpeningDate": "2026-12-01T09:00:00Z",
    "salesClosingDate": "2026-12-20T18:00:00Z",
    "startDate": "2026-12-21T09:00:00Z",
    "endDate": "2026-12-21T18:00:00Z"
  }'

curl -s -X POST http://localhost:8080/api/events/1/categories \
  -H "Content-Type: application/json" \
  -d '{"categoryId":1,"unitPrice":500.00,"totalQuantity":100,"maxQuotaPerClient":4}'

curl -s -X POST http://localhost:8080/api/events/1/publish
```

### 3. Reserve Tickets (10-Minute Hold) & Pay Idempotently
```bash
curl -s -X POST http://localhost:8080/api/reservations \
  -H "Content-Type: application/json" \
  -d '{"clientId":2,"lines":[{"ticketCategoryPerEventId":1,"quantity":2}]}'

curl -s -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: pay-res-1-attempt-1" \
  -d '{"reservationId":1,"amount":1000.00}'
```

### 4. Check In at the Gate & Request a Refund (>= 48h Before Event)
```bash
curl -s -X POST http://localhost:8080/api/check-in \
  -H "Content-Type: application/json" \
  -d '{"ticketCode":"TKT-XXXXXXXXXXXX","agentId":3}'

curl -s -X POST http://localhost:8080/api/refunds \
  -H "Content-Type: application/json" \
  -d '{"paymentId":1,"clientId":2,"reason":"Unable to attend"}'
```


---

## Security & Environment Variables

| Variable | Description | Default (`dev`) | Required in `prod` |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Active Spring profile (`dev` or `prod`) | `dev` | Yes (`prod`) |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/eventpro_api_db` | Yes |
| `SPRING_DATASOURCE_USERNAME` | PostgreSQL username | `eventpro_api_user` | Yes |
| `SPRING_DATASOURCE_PASSWORD` | PostgreSQL password | `EventProApi_2026!` | Yes |
| `JWT_SECRET` | Base64 or UTF-8 secret (min 256 bits / 32 bytes) | *(none — must be set)* | Yes |
| `JWT_ACCESS_EXPIRATION_MS` | Access Token TTL in ms (15 min) | `900000` | Optional |
| `JWT_REFRESH_EXPIRATION_MS` | Refresh Token TTL in ms (7–14 days) | `604800000` (7 days) | Optional |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins | `http://localhost:3000,http://localhost:5173` | Yes |

### Generate a 256-bit JWT Secret (PowerShell)
```powershell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }) -as [byte[]])
```

---

## Postman Examples (Authentication & Protected Endpoints)

### 1. Register (`POST /api/auth/register`) — Public (`CLIENT` or `ORGANISATEUR` only)
```json
{
  "name": "Sara Bennani",
  "email": "sara@eventpro.ma",
  "password": "StrongPassword123!",
  "role": "CLIENT",
  "phone": "+212600000001"
}
```

### 2. Login (`POST /api/auth/login`) — Public
```json
{
  "email": "sara@eventpro.ma",
  "password": "StrongPassword123!"
}
```
Copy `accessToken` and `refreshToken` from the response.

### 3. Call Protected Endpoints
Add header in Postman (**Authorization → Bearer Token**):
```text
Authorization: Bearer <accessToken>
```
- **Organizer (`ORGANISATEUR`):** `POST /api/events`, `POST /api/events/1/publish`, `POST /api/promotions`
- **Client (`CLIENT`):** `POST /api/reservations`, `POST /api/payments`, `POST /api/refunds`
- **Agent (`AGENT`):** `POST /api/check-in`
- **Admin (`ADMIN`):** `GET /api/users?page=0&size=20&sort=id,asc`

### 4. Rotate Refresh Token (`POST /api/auth/refresh`) — Public
```json
{
  "refreshToken": "<refreshToken>"
}
```

### 5. Logout (`POST /api/auth/logout`) — Public
```json
{
  "refreshToken": "<refreshToken>"
}
```
