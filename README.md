# EventPro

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
