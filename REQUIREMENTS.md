# Car Rental App: Requirements

## Functional requirements

**Fleet and search**
- The fleet is fixed at 12 cars: 3 Sedans, 4 SUVs and 5 Vans. It is seeded at startup.
- The user can list the fleet and view a single car, each with its status for the relevant period.
- The user can search for available cars by start date/time, duration (1–30 days) and an optional car type. "Any" type is allowed.
- Search results only include cars free for the whole requested period.
- Each result shows a photo for its car type.
- A car's status (`AVAILABLE`, `RESERVED` or `BOOKED`) is derived per period from active rentals. It is never stored on the car.

**Reservation**
- The user can reserve a car by clicking it in the results. This creates a `RESERVED` rental for `[start, start + days)`.
- A reservation holds the car for 10 minutes.
- The reservation page shows a countdown of the remaining hold time.
- If the car is already taken for an overlapping period, the system rejects the reservation with `409`.
- Back-to-back rentals are allowed. The end of one rental is exclusive, so another can start at that moment.
- Expired holds stop blocking the car immediately. A scheduled job deletes them later.

**Booking**
- The user can book a reservation before the hold expires. They provide:
  - name
  - phone, which must match `^\+?[0-9 ()-]{6,20}$`
  - email
  - payment type (`SMILES` or `MONOPOLY_MONEY`)
  - optional extras (`WASH_AFTER_USE`, `CHRISTMAS_LIGHTS`)
- Booking is rejected with `409` if the reservation has expired, is already booked or is cancelled.

**Cancellation**
- A reservation can be cancelled at any time.
- A booking can be cancelled only until pick-up (the start time).
- Cancelling frees the car immediately.
- Cancelled rentals are kept for the record, including customer details if they were booked.
- The rental detail response includes a `cancellable` flag.

**Rental overview**
- The main page lists current reservations (unexpired) and bookings that have not yet ended, soonest first.
- Clicking an entry opens `/booking/:rentalId`, where the user can book, view or cancel it.

**Error handling**
- Malformed JSON, bad dates or parameters, and out-of-range values return `400`.
- Missing resources return `404`.
- Conflicts return `409`.
- All errors are RFC 9457 `ProblemDetail` responses.
- The client shows these errors to the user.

## Non-functional requirements

**Correctness and concurrency**
- Rentals of one car must never overlap, even under concurrent requests.
- Reserve, book and cancel lock the car row first (`PESSIMISTIC_WRITE`, `findByIdForUpdate`) and only then check or load rentals.
- H2 `LOCK_TIMEOUT` is 5000 ms, so a blocked transaction fails instead of waiting forever.
- `RentalConcurrencyTest` and `FleetCapacityTest` guard these rules.

**Time handling**
- All server time comes from the injected `Clock` bean. Nothing calls `now()` directly, so tests can use a fixed clock.
- The server sends `holdSecondsRemaining`. The client countdown must not depend on the browser clock.
- Dates are local date/time in the server's time zone.

**Data and persistence**
- The database is H2 in-memory, so data is lost on restart. This is acceptable for a simulation.
- The schema lives in `schema.sql`, and Hibernate only validates it (`ddl-auto=validate`).
- Entity changes require a matching `schema.sql` change.
- The H2 console is enabled for local use only (`web-allow-others=false`).

**Maintainability and architecture**
- The backend has strict layers: endpoint → service → dao → model. Controllers never touch repositories, and DTOs are records in `endpoint/dto`.
- Domain behaviour sits on model classes (`Rental.book`, `Rental.cancel`), and services stay thin.
- The frontend uses standalone components, signals, reactive forms, `@if/@for` control flow and strict templates.
- HTTP calls live only in `services/`.

**Validation consistency**
- Validation is duplicated on client and server and must be kept in sync.
- Validation messages are explicit English strings, regardless of the system locale (which may be Polish).

**Testability and quality**
- New backend behaviour needs tests in the matching package. Existing tests cover:
  - model
  - DAO
  - service
  - controller
  - error handling
  - concurrency
- The frontend has Karma/Jasmine specs with shared fixtures in `testing/`.
- `mvn test` must pass before backend work is considered done.

**Compatibility and runtime**
- The stack is Java 21, Spring Boot 3.4, Angular 21, Node ≥ 20.19 or ≥ 22.12, and Maven.
- The backend runs on port 8080 and the frontend dev server on 4200.

**Usability and presentation**
- The UI is responsive, with a search form, results list with photos, rental list and booking page.
- Car photos are CC0 and attributed in `CREDITS.md`.

**Observability**
- App logging is at `DEBUG` level, and SQL logging is on for development.

**Documentation**
- `README.md` must be updated whenever the API or project structure changes.

**Not currently covered**
- There is no authentication or authorization.
- Payment is simulated only.
- There is no persistence beyond the process lifetime.
- There is no i18n; the UI is English only.
