# Flight Ticket Booking API

A lightweight REST API for booking flight tickets, built with Spring Boot 3 and Java 17.
It handles seat reservation with overbooking prevention, uses in-memory storage, and returns
structured error responses following RFC 9457 (Problem Details).

---

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher

Verify with:
```bash
java -version
mvn -version
```

---

## How to run

```bash
mvn spring-boot:run
```

The service starts on **http://localhost:8080**.

Three flights are pre-loaded at startup:

| Flight | Seats |
|--------|-------|
| AA100  | 150   |
| BA200  | 100   |
| LH300  | 200   |

## How to run tests

```bash
mvn test
```

---

## API reference

### Register a flight

```bash
curl -X POST http://localhost:8080/api/flights \
  -H "Content-Type: application/json" \
  -d '{"flightNumber": "EK500", "totalSeats": 300}'
```

**Responses**

| Status | Meaning |
|--------|---------|
| 201 Created | Flight registered successfully |
| 400 Bad Request | Missing or invalid fields |
| 409 Conflict | Flight number already exists |

**201 example response**
```json
{
  "flightNumber": "EK500",
  "totalSeats": 300,
  "availableSeats": 300
}
```

---

### Get flight availability

```bash
curl http://localhost:8080/api/flights/AA100
```

**Responses**

| Status | Meaning |
|--------|---------|
| 200 OK | Flight found |
| 404 Not Found | No flight with that number |

**200 example response**
```json
{
  "flightNumber": "AA100",
  "totalSeats": 150,
  "availableSeats": 150
}
```

---

### Book seats

```bash
curl -X POST http://localhost:8080/api/bookings \
  -H "Content-Type: application/json" \
  -d '{
    "flightNumber": "AA100",
    "passengerName": "Jane Doe",
    "passengerEmail": "jane@example.com",
    "numberOfSeats": 2
  }'
```

**Responses**

| Status | Meaning |
|--------|---------|
| 201 Created | Booking confirmed |
| 400 Bad Request | Missing or invalid fields |
| 404 Not Found | Flight does not exist |
| 409 Conflict | Not enough seats available |

**201 example response**
```json
{
  "bookingId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "flightNumber": "AA100",
  "passengerName": "Jane Doe",
  "passengerEmail": "jane@example.com",
  "numberOfSeats": 2,
  "status": "CONFIRMED",
  "createdAt": "2026-06-08T10:30:00"
}
```

**409 example response** (overbooking attempt)
```json
{
  "type": "/errors/insufficient-seats",
  "title": "Insufficient Seats",
  "status": 409,
  "detail": "Insufficient seats on flight AA100: requested 5, available 2",
  "flightNumber": "AA100",
  "availableSeats": 2,
  "requestedSeats": 5
}
```

---

### Cancel a booking

```bash
curl -X DELETE http://localhost:8080/api/bookings/a1b2c3d4-e5f6-7890-abcd-ef1234567890
```

Cancellation restores the seats to the flight's available pool.

**Responses**

| Status | Meaning |
|--------|---------|
| 204 No Content | Booking cancelled, seats restored |
| 404 Not Found | Booking ID not recognised |
| 409 Conflict | Booking was already cancelled |

---

## Design decisions

### Per-flight locking with `ReentrantLock`

Overbooking prevention requires that the seat availability check and the seat decrement happen atomically. A naive `synchronized` method on the service would create a single global lock, serialising all booking requests across all flights.

Instead, a `ConcurrentHashMap<String, ReentrantLock>` maintains one lock per flight number. Concurrent bookings on different flights proceed in parallel; only bookings targeting the same flight are serialised. This scales linearly with the number of distinct flights being booked concurrently.

### RFC 9457 Problem Details for error responses

All error responses follow [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`). This gives clients a consistent, machine-readable error structure with a `type` URI, a human-readable `title`, and an HTTP `status` field — without inventing a custom error envelope. The 409 response for overbooking also includes extension fields (`flightNumber`, `availableSeats`, `requestedSeats`) so clients can react programmatically without string-parsing the message.

### Cancellation endpoint

`DELETE /api/bookings/{bookingId}` was added beyond the minimum requirement because booking without cancellation is rarely a complete business model, and leaving it out would make the API difficult to test in realistic scenarios. Cancellation also exercises the seat-restoration path, which validates that the locking strategy is symmetric.

### In-memory storage with `ConcurrentHashMap`

Flights and bookings are stored in `ConcurrentHashMap` instances. This satisfies the single-instance, no-database constraint while remaining safe for concurrent access at the map level. Mutable state on `Flight` and `Booking` objects is guarded by the per-flight `ReentrantLock`.

---

## What I would improve with more time

**Persistent storage**
Replace the in-memory maps with JPA entities backed by PostgreSQL. Add Flyway for schema migrations so the database evolves safely across deployments. The current implementation loses all bookings on restart, which is unacceptable in production.

**Distributed locking**
The per-flight `ReentrantLock` only works within a single JVM. Running two instances of the service would allow concurrent bookings on the same flight to bypass the lock and overbook. The fix is either a database-level pessimistic lock (`SELECT ... FOR UPDATE`) or a distributed lock via Redis (e.g. Redisson `RLock`), depending on the infrastructure available.

**Booking retrieval APIs**
The task explicitly excluded retrieval endpoints to keep scope tight. In practice, clients need `GET /api/bookings/{bookingId}` to confirm a booking and `GET /api/flights/{flightNumber}/bookings` (paginated) for operational tooling.

**Idempotency keys**
A client retrying a timed-out booking request will create duplicate bookings. The standard remedy is an idempotency key header (`Idempotency-Key: <uuid>`): the server records the key on first success and returns the cached response on retry, without creating a second booking.

**Cancellation policies**
Real booking systems enforce rules around cancellation — for example, no cancellation within 24 hours of departure, or partial refunds on late cancellations. These would be modelled as a `CancellationPolicy` attached to the flight, evaluated in the cancel path.

**OpenAPI / Swagger documentation**
Adding `springdoc-openapi-starter-webmvc-ui` would auto-generate interactive API docs at `/swagger-ui.html`, making it far easier for consumers to explore and test the API without reading a README.

**Authentication and authorisation**
All endpoints are currently open. Production deployment would need Spring Security with JWT (or an API gateway handling auth), and role-based access control — for example, only airline staff can register flights, while passengers can only manage their own bookings.

**Observability**
Add Spring Boot Actuator for health and readiness probes. Emit structured JSON logs (Logstash encoder) with a `bookingId` / `flightNumber` MDC context on every request, so distributed traces can be correlated. Expose Micrometer metrics (booking rate, seat utilisation per flight, cancellation rate) to Prometheus.

**Input validation hardening**
Flight numbers could be validated against IATA format (`[A-Z]{2}[0-9]{3,4}`) rather than accepting any non-blank string. Passenger names could reject suspiciously short or long input.
