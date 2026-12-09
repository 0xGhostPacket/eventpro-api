# EventPro Ticketing REST API — Step-by-Step Testing Guide

This guide walks you through starting the EventPro API locally and testing every endpoint and business rule from start to finish.

> **Base URL:** `http://localhost:8080`  
> **Swagger UI:** `http://localhost:8080/swagger-ui.html`  
> **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

---

## Step 0: Start PostgreSQL & the Application

1. **Start PostgreSQL** using Docker Compose:
   ```bash
   docker compose up -d
   ```
   *(Default database/user/password: `eventpro` / `eventpro` / `eventpro` on port `5432`.)*

2. **Start the Spring Boot API**:
   ```bash
   mvn spring-boot:run
   ```
   Wait until you see `Started EventProApiApplication` in the logs.

3. **Open Swagger UI** in your browser at `http://localhost:8080/swagger-ui.html` if you prefer clicking **Try it out** instead of running `curl`.

---

## Step 1: Register Users (Organizer, Client, Control Agent)

### 1.1 Create an Organizer (expected `id: 1`)
```bash
curl -i -X POST http://localhost:8080/api/users/organizers \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Amina",
    "email": "amina@atlas-events.ma",
    "organizationName": "Atlas Events"
  }'
```
**Expected:** `201 Created` with `"role": "ORGANIZER"`.

### 1.2 Create a Client (expected `id: 2`)
```bash
curl -i -X POST http://localhost:8080/api/users/clients \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Youssef",
    "email": "youssef@mail.ma",
    "phone": "+212600000001"
  }'
```
**Expected:** `201 Created` with `"role": "CLIENT"`.

### 1.3 Create a Control Agent (expected `id: 3`)
```bash
curl -i -X POST http://localhost:8080/api/users/agents \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Karim",
    "email": "karim@gate.ma"
  }'
```
**Expected:** `201 Created` with `"role": "AGENT"`.

### 1.4 Verify User Lookup & Duplicate Email Validation
```bash
curl -s http://localhost:8080/api/users
```
Try registering the same email again to verify `409 Conflict`:
```bash
curl -i -X POST http://localhost:8080/api/users/clients \
  -H "Content-Type: application/json" \
  -d '{"name":"Dup","email":"youssef@mail.ma","phone":"+212600000002"}'
```

---

## Step 2: Create Ticket Categories

```bash
curl -i -X POST http://localhost:8080/api/ticket-categories \
  -H "Content-Type: application/json" \
  -d '{"name": "VIP"}'
```
**Expected:** `201 Created` with `id: 1`, `"name": "VIP"`.

List all categories:
```bash
curl -s http://localhost:8080/api/ticket-categories
```

---

## Step 3: Create, Configure & Publish an Event

> **Important:** Make sure `salesOpeningDate` is in the **past** (or current time), and `salesClosingDate <= startDate < endDate` are in the **future** (at least 48+ hours ahead if you want to test the happy-path refund later).

### 3.1 Create Event in `DRAFT` Status (expected `id: 1`)
```bash
curl -i -X POST http://localhost:8080/api/events \
  -H "Content-Type: application/json" \
  -d '{
    "organizerId": 1,
    "title": "Casablanca Tech Summit",
    "description": "Annual engineering conference",
    "location": "Casablanca",
    "salesOpeningDate": "2026-01-01T00:00:00Z",
    "salesClosingDate": "2027-12-20T18:00:00Z",
    "startDate": "2027-12-21T09:00:00Z",
    "endDate": "2027-12-21T18:00:00Z"
  }'
```
**Expected:** `201 Created` with `"status": "DRAFT"`.

### 3.2 Verify Publish Fails Without Categories (`409 Conflict`)
```bash
curl -i -X POST http://localhost:8080/api/events/1/publish
```
**Expected:** `409 Conflict` (an event requires at least 1 ticket category before publishing).

### 3.3 Attach Ticket Category to Event (`TicketCategoryPerEvent` `id: 1`)
```bash
curl -i -X POST http://localhost:8080/api/events/1/categories \
  -H "Content-Type: application/json" \
  -d '{
    "categoryId": 1,
    "unitPrice": 500.00,
    "totalQuantity": 10,
    "maxQuotaPerClient": 4
  }'
```
**Expected:** `201 Created` with `availablePlaces: 10`.

### 3.4 Publish the Event
```bash
curl -i -X POST http://localhost:8080/api/events/1/publish
```
**Expected:** `200 OK` with `"status": "PUBLISHED"`.

List published events:
```bash
curl -s "http://localhost:8080/api/events?status=PUBLISHED"
```

---

## Step 4: Create a Promotional Code

```bash
curl -i -X POST http://localhost:8080/api/promotions \
  -H "Content-Type: application/json" \
  -d '{
    "code": "TECH20",
    "discountType": "PERCENTAGE",
    "discountValue": 20.00,
    "startDate": "2026-01-01T00:00:00Z",
    "endDate": "2027-12-31T23:59:59Z",
    "usageLimit": 50,
    "organizerId": 1
  }'
```
**Expected:** `201 Created`.

Lookup promotion by code:
```bash
curl -s http://localhost:8080/api/promotions/TECH20
```

---

## Step 5: Reserve Tickets (10-Minute Hold)

### 5.1 Create a Reservation with Promo Code
Reserving 2 VIP tickets (`2 * 500.00 = 1000.00`, minus `20%` = `800.00`):
```bash
curl -i -X POST http://localhost:8080/api/reservations \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": 2,
    "lines": [
      { "ticketCategoryPerEventId": 1, "quantity": 2 }
    ],
    "promoCode": "TECH20"
  }'
```
**Expected:** `201 Created` with:
- `"status": "PENDING_PAYMENT"`
- `"subtotalAmount": 1000.00`
- `"discountAmount": 200.00`
- `"totalAmount": 800.00`
- `"expirationDate"` = `creationDate + 10 minutes`

### 5.2 Test Client Quota Enforcement (`409 Conflict`)
Since `maxQuotaPerClient` is `4` and client `2` already holds `2`, requesting `3` more must fail:
```bash
curl -i -X POST http://localhost:8080/api/reservations \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": 2,
    "lines": [
      { "ticketCategoryPerEventId": 1, "quantity": 3 }
    ]
  }'
```
**Expected:** `409 Conflict` (`Client quota exceeded...`).

---

## Step 6: Process Payment Idempotently & Issue Tickets

### 6.1 Pay for Reservation `1` (amount `800.00`)
```bash
curl -i -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: pay-res-1-attempt-1" \
  -d '{
    "reservationId": 1,
    "amount": 800.00
  }'
```
**Expected:** `201 Created` with `"status": "SUCCESS"` and `2` generated tickets in `"tickets"` (each with `"code": "TKT-..."` and `"status": "VALID"`).  
*Copy one of the `TKT-...` codes from the response for Step 7.*

### 6.2 Test Idempotent Replay (Same Key + Same Payload)
Run the exact same command again:
```bash
curl -i -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: pay-res-1-attempt-1" \
  -d '{
    "reservationId": 1,
    "amount": 800.00
  }'
```
**Expected:** Returns the exact same `PaymentResponse` without double-charging or creating duplicate tickets.

### 6.3 Test Idempotency Conflict (Same Key + Different Amount)
```bash
curl -i -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: pay-res-1-attempt-1" \
  -d '{
    "reservationId": 1,
    "amount": 500.00
  }'
```
**Expected:** `409 Conflict` (`IdempotencyConflictException`).

---

## Step 7: Ticket Lookup & Gate Check-In

### 7.1 List Client Tickets
```bash
curl -s "http://localhost:8080/api/tickets?clientId=2"
```

### 7.2 Check In a Ticket (`VALID` -> `USED`)
Replace `TKT-XXXXXXXXXXXX` with a real code from Step 6.1:
```bash
curl -i -X POST http://localhost:8080/api/check-in \
  -H "Content-Type: application/json" \
  -d '{
    "ticketCode": "TKT-XXXXXXXXXXXX",
    "agentId": 3
  }'
```
**Expected:** `200 OK` with `"status": "USED"` and `"controlDate"` populated.

### 7.3 Prevent Double Check-In (`409 Conflict`)
Run the same check-in request a second time:
```bash
curl -i -X POST http://localhost:8080/api/check-in \
  -H "Content-Type: application/json" \
  -d '{
    "ticketCode": "TKT-XXXXXXXXXXXX",
    "agentId": 3
  }'
```
**Expected:** `409 Conflict` (`TicketAlreadyUsedException`).

---

## Step 8: Test Refund Rules (48-Hour Cutoff & Used Ticket Guard)

1. Because one ticket in reservation `1` was already marked `USED` in Step 7, requesting a refund for payment `1` must fail with `409 Conflict`:
   ```bash
   curl -i -X POST http://localhost:8080/api/refunds \
     -H "Content-Type: application/json" \
     -d '{
       "paymentId": 1,
       "clientId": 2,
       "reason": "Testing used ticket guard"
     }'
   ```
   **Expected:** `409 Conflict` (`Cannot refund a reservation with already used tickets`).

2. To test an **approved 100% refund**, create a second reservation (`id: 2`), pay for it (`paymentId: 2`), do **not** check in any of its tickets, and request a refund while the event is `> 48 hours` away:
   ```bash
   curl -i -X POST http://localhost:8080/api/refunds \
     -H "Content-Type: application/json" \
     -d '{
       "paymentId": 2,
       "clientId": 2,
       "reason": "Change of plans"
     }'
   ```
   **Expected:** `201 Created` with `"status": "APPROVED"`, `"amount"` = full paid amount, reservation becomes `REFUNDED`, tickets become `CANCELLED`, and `soldPlaces` is released back to `availablePlaces`.

---

## Step 9: Test Reservation Cancellation & 10-Minute Expiration

- **Manual Cancel (while `PENDING_PAYMENT`):**
  ```bash
  curl -i -X POST "http://localhost:8080/api/reservations/3/cancel?clientId=2"
  ```
  **Expected:** `200 OK` with `"status": "CANCELLED"` and reserved stock released.

- **Automatic Expiration:**  
  If a `PENDING_PAYMENT` reservation is left unpaid for more than `10 minutes`, `ReservationExpirationScheduler` (running every 30 seconds) transitions it to `EXPIRED`, releases `reservedPlaces`, and decrements `promotion.usedCount`.

---

## Step 10: Test Event Cancellation (Automatic 100% Refunds)

Cancel event `1`:
```bash
curl -i -X POST http://localhost:8080/api/events/1/cancel
```
**Expected:** `200 OK` with `"status": "CANCELLED"`.  
All remaining `CONFIRMED` reservations for event `1` are automatically marked `REFUNDED` with `APPROVED` refunds, all `VALID` tickets are marked `CANCELLED`, and all `PENDING_PAYMENT` reservations are cancelled.
