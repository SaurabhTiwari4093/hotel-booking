# Hotel Booking Service

A Spring Boot backend for a hotel booking platform. Owners onboard properties. Guests search, book, pay and cancel.
Persistence is in-memory behind repository interfaces, and the payment gateway is mocked behind its own port.

**Stack:** Java 21, Spring Boot 4.2, Maven (wrapper included), springdoc-openapi for Swagger.

## Build and run

```bash
./mvnw test             # 186 tests, about 10 seconds
./mvnw spring-boot:run  # http://localhost:8080
```

The only requirement is JDK 21 or newer: the Maven wrapper downloads Maven itself. On Windows, run `mvnw.cmd`
instead of `./mvnw`.

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

The app starts with demo data: a chain with two properties (Bengaluru, Goa) and an independent homestay in Bengaluru.
The homestay has **one room**, so double-booking is easy to try.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/owners` | Register an owner account (an independent hotel or a chain) |
| GET | `/api/owners/{ownerId}` | Get an owner |
| POST | `/api/owners/{ownerId}/properties` | Onboard a property with room types, amenities and rates |
| GET | `/api/owners/{ownerId}/properties` | List an owner's properties |
| GET | `/api/properties/search` | Search by dates and guests, in a city, a locality or everywhere; filter by price, amenities, stars |
| GET | `/api/properties/{propertyId}` | Property details |
| POST | `/api/bookings` | Hold a room; the booking waits for payment for 15 minutes |
| GET | `/api/bookings/{bookingId}` | Booking details |
| POST | `/api/bookings/{bookingId}/payments` | Pay (`Idempotency-Key` header required) |
| POST | `/api/bookings/{bookingId}/cancel` | Cancel, refund per policy, release the room |

Every error is an RFC 9457 problem response (`application/problem+json`) with a stable `errorCode`:

| Status | `errorCode` | When |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | A field breaks a rule: a past check-in, too many guests, a bad UPI id |
| 400 | `INVALID_REQUEST` | The request can't be read: malformed or oversized JSON, a wrong type in the body, a missing header |
| 404 | `NOT_FOUND` | An unknown id or route |
| 409 | `ROOM_UNAVAILABLE`, `INVALID_BOOKING_STATE`, `BOOKING_HOLD_EXPIRED`, `CANCELLATION_WINDOW_CLOSED` | A business rule says no |
| 405, 406, 415 | `INVALID_REQUEST` | A method the path doesn't support, an `Accept` it can't serve, or a body that isn't JSON |
| 502 | `PAYMENT_GATEWAY_UNAVAILABLE` | The gateway failed; the same request can be sent again safely |
| 500 | `INTERNAL_ERROR` | Anything unexpected; details stay in the log |

## Try it

The mock gateway declines any payment whose reference contains `decline` in any case, for example `tok_decline`,
`decline@upi` or wallet id `decline`. Everything else is approved. The mock never times out, so the 502 path is
exercised only in tests. A declined attempt is recorded and the guest can retry with a new `Idempotency-Key` until
the hold ends; there is no separate failed state on the booking.

```bash
CHECK_IN=$(date -v+10d +%F); CHECK_OUT=$(date -v+12d +%F)   # GNU date: date -d '+10 days' +%F

# 1. Discover: Bengaluru, 2 guests, with optional filters
curl "localhost:8080/api/properties/search?city=Bengaluru&checkIn=$CHECK_IN&checkOut=$CHECK_OUT&guests=2&minStarRating=3&amenities=WIFI"
# Or by locality alone, or browse every city by leaving both out
curl "localhost:8080/api/properties/search?locality=Indiranagar&checkIn=$CHECK_IN&checkOut=$CHECK_OUT&guests=2"
curl "localhost:8080/api/properties/search?checkIn=$CHECK_IN&checkOut=$CHECK_OUT&guests=2"

# 2. Book: use propertyId and roomTypeId from the search result (Green Leaf Homestay)
curl -X POST localhost:8080/api/bookings -H 'Content-Type: application/json' -d '{
  "propertyId": "<propertyId>", "roomTypeId": "<roomTypeId>",
  "guestName": "Asha", "guests": 2, "checkIn": "'$CHECK_IN'", "checkOut": "'$CHECK_OUT'"}'
# The same request again returns 409 ROOM_UNAVAILABLE: the homestay's only room is taken.

# 3. Pay: a decline answers 200 with status DECLINED and leaves the booking payable; success confirms it
curl -X POST localhost:8080/api/bookings/<bookingId>/payments -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: attempt-1' -d '{"method": {"type": "UPI", "vpa": "decline@upi"}}'
curl -X POST localhost:8080/api/bookings/<bookingId>/payments -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: attempt-2' -d '{"method": {"type": "CARD", "cardToken": "tok_visa"}}'
# Repeating attempt-2 returns the same payment, now with the booking's current status, without charging again.
# A wallet is {"type": "WALLET", "provider": "paytm", "walletId": "w-123"}.

# 4. Cancel: refund per policy; the room is searchable again
curl -X POST localhost:8080/api/bookings/<bookingId>/cancel

# 5. Onboard: one owner account, one or many properties
curl -X POST localhost:8080/api/owners -H 'Content-Type: application/json' -d '{"name": "Solo Inn"}'
curl -X POST localhost:8080/api/owners/<ownerId>/properties -H 'Content-Type: application/json' -d '{
  "name": "Solo Inn", "location": {"city": "Pune", "locality": "Baner"}, "starRating": 3,
  "amenities": ["WIFI"], "roomTypes": [{"name": "Standard", "capacity": 2, "totalRooms": 5, "nightlyRate": 1800}]}'
```

## Design

```
api             REST controllers, request/response records, error mapping
 └─ application  use-case services + ports (PaymentGateway, LockManager)
     └─ domain   entities, value objects, business rules, repository interfaces (no Spring, no Jackson)
infrastructure   in-memory repositories, mock gateway, in-process locks, config, scheduler, demo data
```

Dependencies point inward. The domain imports no framework code, and the application layer never imports
infrastructure or API code.

**Domain model**
- `Owner 1 → n Property`. A standalone hotel is an owner with one property, so there is one onboarding path.
- `Property` (catalogue) and `RoomInventory` (rooms reserved per night, per room type) are separate aggregates.
  Bookings lock only the inventory of one room type; search and onboarding never wait on them.
- `Booking` lifecycle: `PENDING_PAYMENT → CONFIRMED → CANCELLING → CANCELLED`, plus
  `PENDING_PAYMENT → CANCELLED | EXPIRED`. `CANCELLING` means the guest has cancelled and the refund is still owed.
  All moves are listed in `BookingStatus` and enforced by `Booking`.
- Value objects (`Money`, `StayDates`, `Location`, `StarRating`) and typed ids validate themselves on construction.

**Extension points** (interfaces where variation is expected)

| Seam | Implementations | Adding one means |
| --- | --- | --- |
| `SearchFilter` | locality, price range, amenities, star rating | a class, a query parameter and one `if` in `PropertySearchRequest` |
| `PaymentMethod` | card, UPI, wallet | a domain record, a request record, and one entry each in `@JsonSubTypes` and the OpenAPI discriminator |
| `PricingStrategy` | standard, weekend (+20% on Friday and Saturday nights) | a class, a constant in `PricingProperties.Strategy` and a switch case in `BusinessPolicyConfig`; any setting it takes is a field in `PricingProperties` and a key in `application.yml` |
| `CancellationPolicy` | flexible, non-refundable | a class, a constant in `CancellationProperties.Policy` and a switch case in `BusinessPolicyConfig`; settings as for pricing |
| Repositories, `PaymentGateway`, `LockManager` | in-memory, mock, in-process | a new adapter bean, with the old one removed or made conditional (`@Profile`, `@ConditionalOnProperty`); services don't change |

Application services are concrete classes: each has one implementation, so an interface would add nothing.

Property kinds (hotel, homestay, villa) have no type of their own: no flow in the brief treats them differently.
A whole-villa rental is a room type with one room. Listing kinds would be one enum field on `Property` plus a
`SearchFilter`; a kind becomes a subtype only when its rules differ. Booking types are the same: today a booking is
one room type for whole nights. A multi-room or day-use booking changes how inventory is reserved, so the seam is
`RoomInventory.reserve` (a room count, or part-day slots) plus a field on `Booking`, not a subclass.

**Correctness and concurrency**
- Double-booking: `RoomInventory` counts rooms reserved per night. A stay is available only if every night has a
  free room. Reserving checks all nights, then updates all of them, under a lock on that room type.
- Pay, cancel and expire for one booking run under that booking's lock. Lock order is booking, then room type.
- Unpaid holds expire after 15 minutes, and a scheduled sweep returns their rooms to inventory within a minute
  (payment rejects an expired hold at once; search sees the room again after the sweep). The sweep skips a
  booking whose lock is busy, because it is being paid or cancelled. One slow gateway call can't stall expiry
  for everyone else, and the next sweep picks the booking up if it is still unpaid.
- Payments are idempotent per `(booking, Idempotency-Key)`. A repeated key returns the payment it created, and
  the gateway gets a key derived from both, so a retry after a timeout can't double-charge.
- Cancelling a paid booking first saves it as `CANCELLING` with the date, then sends the refund, then marks it
  `CANCELLED` and releases the room. If the gateway fails, the cancellation stands, visible to the hotel, and the
  guest retries. The retry is judged on the first attempt's date, so it gets the same refund on any later day. The
  refund carries an idempotency key derived from the booking, so if the gateway refunded but the response was
  lost, the retry gets that same refund back instead of a second one.
- Inputs are bounded before any work: stays of at most 30 nights starting at most 365 days ahead, amounts of at most
  12 digits and 2 decimals, nightly rates of at most ₹1 crore (₹10,000,000), single-line text of at most 200
  characters (no control codes, line breaks or direction overrides), at most 50 room types per property, and JSON
  bodies of at most 64 KB. JSON is read strictly where a loose reading would change a value: no floats or text for
  integers, no numbers for enums, no timestamps for dates, and no key sent twice. (A number where text belongs, such
  as `"name": 5`, is read as `"5"`.)
- Tests cover the race handling. Some race many threads: 20 simultaneous bookings for the last room give exactly
  one success, and 10 simultaneous payments give one charge. Removing a lock makes these fail, though a race
  can pass by luck on a single run. Others are deterministic: a helper thread holds a lock, so the test controls
  the order. A booking must wait for the room type's lock, a cancellation must wait for a payment in flight, and
  the sweep must skip a booking whose lock is busy. Every concurrency test has a timeout, so a lock that is never
  released fails the build instead of hanging it.
- Mutation testing with PIT (run once by hand, not part of the build) kills 89% of the mutants in `domain` and
  `application`. The survivors change only a `toString` used in messages or a log line, or remove a defensive
  check that an earlier layer already makes.

**Known gap: payment timeouts.** If the gateway charges the card but the response is lost, the service records
nothing. A retry with the same `Idempotency-Key` before the hold ends recovers this: the gateway returns the
original charge, and the booking is confirmed. Nothing recovers it if the hold ends first, or if the guest cancels
the unpaid booking before retrying: the guest has paid for a booking that is expired or cancelled. The fix is to save
a `PENDING` payment before calling the gateway, have the sweep and cancellation wait for or refund a pending
payment, and add a reconciliation job that asks the gateway for the outcome of each one. I left this out to keep
the payment flow small; it is the first item below.

## Assumptions

- A booking is one room of one room type, and guests must fit that room's capacity. A guest is identified by name
  only, since there is no authentication.
- Single currency (INR) with tax-inclusive prices. All properties are in India, so "today" is the Asia/Kolkata date.
- A stay covers the nights from check-in up to check-out, so back-to-back stays share the changeover day.
- Check-in can't be in the past or more than 365 days ahead; stays are at most 30 nights.
- Search returns only properties with a room free for every night. The price filter compares the average nightly
  price, and results are sorted cheapest first. City and locality match case-insensitively.
- A paid booking can be cancelled until the day before check-in; an unpaid hold can be released at any time while
  it lasts. One policy applies platform-wide (configurable). The default flexible policy refunds in full when
  cancelled 2 or more days before check-in and 50% the day before.
- Card details are tokenised by the client, so the service never sees a card number; a `cardToken` that looks like
  a card number is rejected.
- No authentication (out of scope). Single instance, because locks are in-process.
- Settings live in `src/main/resources/application.yml`: hold duration, booking limits, pricing strategy,
  cancellation policy, demo data. A mistyped strategy or policy name stops startup and lists the valid values.

## With more time

- Close the payment-timeout gap above: a `PENDING` payment saved before the gateway call, plus a reconciliation
  job. A gateway webhook would complete the same pending payment when the provider supports one.
- Database adapters (PostgreSQL + JPA). Reserve inventory with one conditional
  `UPDATE ... SET reserved = reserved + 1 WHERE ... AND reserved < total`, which also removes the need for
  in-process locks across instances.
- Refunds through an outbox with retries, so a cancellation never waits on the gateway.
- Store a hash of each request with its idempotency key, and reject a reused key with a different body.
- Per-property cancellation policies and rate plans; composable pricing rules (seasonal, occupancy-based).
- Multi-room bookings; pagination and sorting in search; editing properties and room counts.
- Authentication with owner/guest ownership checks; an ArchUnit test to enforce the layering.
