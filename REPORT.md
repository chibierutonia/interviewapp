# InterviewApp – Application Report

A simulated **car rental system**: customers search for cars for a given period, hold one for 10 minutes,
book it with their details, and can cancel reservations and bookings. Built on a Java + Spring Boot + Angular template.

---

## 1. What the application does and how to run it

### Functionality

| Area | Behaviour |
|------|-----------|
| **Search** (main page) | Pick a pick-up date/time, a duration (1–30 days, in 1-day steps) and an optional car type (Sedan / SUV / Van / any). Only cars free for the **whole** period are listed, each with a stock photo. |
| **Reserve** | Clicking a car places a **10-minute hold** and opens the booking page. If someone else took the car first, the user gets a message and the list refreshes. |
| **Book** | The booking page has a live countdown and a form: name, phone, email, payment type (Smiles or Monopoly money) and extras (wash after use, Christmas lights). |
| **Cancel** | A reservation can be cancelled any time. A booking can be cancelled until pick-up, after a confirmation step. A cancelled rental frees the car immediately and is kept for the record. |
| **Reserved & booked list** | The main page lists all current reservations and bookings; each entry links to its booking page. |

The fleet is fixed: **3 Sedans, 4 SUVs, 5 Vans** (seeded at start-up; plates `SED-001`…`VAN-005`).
A car booked for 2 days next week is still available tomorrow – availability is evaluated **per period**, not as a single flag.

### Running it

Prerequisites: Java 21, Maven, Node.js ≥ 20.19 (or ≥ 22.12), Angular CLI 21.

```bash
# Backend  → http://localhost:8080   (H2 console: /h2-console, JDBC URL jdbc:h2:mem:interviewappdb, user sa)
cd InterviewAppServer && mvn spring-boot:run

# Frontend → http://localhost:4200
cd InterviewAppClient && npm install && npm start

# Tests / build
cd InterviewAppServer && mvn test
cd InterviewAppClient && npx ng build        # type-check + build
cd InterviewAppClient && npx ng test --watch=false
```

Start the backend first. Data lives in memory only – restarting the server resets everything to the freshly seeded fleet.

### REST API

| Method | URL | Purpose |
|--------|-----|---------|
| GET | `/api/cars`, `/api/cars/{id}` | Fleet with current status |
| GET | `/api/cars/available?startDateTime=…&days=…[&type=…]` | Cars free for the whole period |
| GET | `/api/rentals` | Current reservations and bookings that have not ended |
| POST | `/api/rentals` | Reserve (10-minute hold); 409 if taken |
| GET | `/api/rentals/{id}` | One rental, incl. `holdSecondsRemaining`, `cancellable` |
| POST | `/api/rentals/{id}/book` | Book a reservation; 409 if expired / booked / cancelled |
| POST | `/api/rentals/{id}/cancel` | Cancel; 409 if already cancelled or the rental has started |

Errors are RFC 9457 `ProblemDetail` JSON (404 not found, 409 conflict, 400 validation).

---

## 2. Tech stack

| Layer | Technology |
|-------|------------|
| Backend | Java 21, Spring Boot 3.4 (Web, Data JPA, Validation, DevTools), Hibernate |
| Database | H2 in-memory; schema from `schema.sql`, Hibernate set to `validate` |
| Backend tests | JUnit 5, Mockito, AssertJ, `@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest` (concurrency) |
| Frontend | Angular 21 (standalone components, signals, reactive forms, new `@if/@for/@let` control flow), TypeScript 5.9, RxJS 7.8, SCSS |
| Frontend tests | Jasmine (spec files exist under `src/app`) |
| Build | Maven multi-module (root `pom.xml`), Angular CLI |
| Assets | Three CC0 stock photos from Wikimedia Commons (`public/images/cars/`, sources in `CREDITS.md`) |

---

## 3. Architecture and design decisions

### Layout
- **Backend** – `model` → `dao` → `service` → `endpoint` (controllers, `dto` records, `ApiExceptionHandler`), plus `config`.
- **Frontend** – `models` (classes with behavior), `services` (HTTP only), `components` (UI); structure mandated by the brief.

### Decisions and the alternatives not taken

| Decision | Why | Alternative rejected |
|----------|-----|----------------------|
| **Car status is derived per period from rentals**, never stored on the car | A car booked later in the week can still be taken earlier. A stored status can't express that; derived status is always consistent with the data. | A `status` column on `cars` – simple, but wrong for future periods and needs cleanup jobs to stay correct. |
| **Separate `rentals` table** with RESERVED → BOOKED / CANCELLED, plus `rental_extras` | One row type covers hold, booking and cancellation history; cancelled rentals are kept for the record. | Separate reservation and booking tables – duplicates columns and complicates "convert hold to booking". |
| **Half-open periods `[start, start + days)`** | Back-to-back rentals (return and pick-up at the same moment) are legal; overlap test is a simple `start < otherEnd && end > otherStart`. | Closed intervals – would forbid hand-overs. |
| **Pessimistic row lock on the car** (`SELECT … FOR UPDATE`, `@Lock(PESSIMISTIC_WRITE)`) before every reserve / book / cancel | Chosen due to potentially costly conflicts and retries. A check-then-insert on rentals races without a lock; locking the *car* row serialises writes per car while different cars proceed in parallel. For book/cancel the rental is loaded **after** the lock so the expiry check and the change are atomic. `RentalConcurrencyTest` (8 threads) fails without the lock. | Optimistic locking (`@Version`) – needs retries and can't protect "no row exists yet" for new inserts. Also not read-heavy workloads. |
| **Expired holds are ignored by queries immediately**; a scheduled job deletes them later (1-minute grace) | The car frees itself at the exact expiry moment without waiting for the job; the grace stops cleanup competing with a booking started just before expiry. | Relying on the job alone – cars would stay blocked for up to a minute. |
| **Injected `Clock`** | Deterministic tests for hold expiry and "can't cancel after pick-up". | `LocalDateTime.now()` calls – untestable timing. |
| **Server sends `holdSecondsRemaining`** | The countdown doesn't depend on the browser's clock being correct. | Sending an absolute expiry time – wrong whenever client and server clocks differ. |
| **`schema.sql` + `ddl-auto=validate`** | The schema (CHECK constraints, FK cascade, overlap-lookup index) is explicit and reviewable, and Hibernate catches entity drift at start-up. | `ddl-auto=update/create` – hides schema decisions and can't express constraints cleanly. |
| **Behaviour on model classes** (`Rental.book/cancel/isCancellable`, `RentalPeriod`, `CarType.getFleetSize()`) | Object-oriented design; rules live next to the data, services stay thin and mocking-friendly. | Anemic entities with logic in services. |
| **Validation on both client and server** | Instant feedback in the form, and the API stays safe for any caller. | Server-only validation – poor UX; client-only – unsafe. |
| **Reserve on click, then navigate to a separate booking page** | Matches the requested flow and makes the hold real, so the countdown and the guarantee are honest. | Passing choices to the booking page and reserving at submit – the car could vanish while the user types. |
| **Booking page keyed by rental ID in the route** (`/booking/:rentalId`) | Refresh, bookmark and the "reserved & booked" list all work; state is on the server, not in the client. | Client-side state – unsafe and lost on refresh, unless additional session holding features are implemented - out of scope here. |
| **Last search criteria kept in a small service** | Returning from the booking page re-runs the search so availability is current. | Router state / query params – more plumbing for little gain here. |

---

## 4. Known issues and unfinished features

| Item | Why it was left out |
|------|---------------------|
| **No authentication or users.** Anyone can open any rental by ID, and the main-page list shows **every** customer's name. | Out of scope for a simulation. A real system must scope data per customer. |
| **No real payment.** Payment type is only recorded ("Smiles", "Monopoly money"). | Pricing and payment system would additionally expand DB schema and codebase for little demonstration gain. |
| **Customer data stored in `rentals` table** - due to lack of user profile feature. | Out of scope for a simulation. User's contact and payment data would usually be stored in his/her profile in a separate table, and could be called for when needed. |
| **H2 is in-memory** – all data is lost on restart. | Decidedly more convenient for a demonstration interview app. |
| **Pessimistic locking is per node.** Correctness across several server instances relies on the shared DB row lock, which H2 in-memory can't provide. | Single instance by design; production would use a server database (PostgreSQL etc.), where the same code works unchanged. |
| **Expired reservations are deleted** rather than archived, so no history of abandoned holds. | Keeps the table small. Also no point with demo H2 DB.|
| **Photos are shared per type**, so every car type card shows the same model. | Per-car images need schema and sourcing work; trivial. |
| **No pagination or filtering** on the reserved/booked list. | The fleet is 12 cars, so the list is naturally short. Definitely an important feature in a full version, but overengineered for demo app.|
| **Main-page list isn't live.** It loads when the page opens; it doesn't update while the page is open (countdowns and other users' changes). | Avoided polling/WebSocket complexity; reloading on navigation covers the main flow. |
| **Pick-up time is not restricted to opening hours**; the search form allows any time and no time-zone handling is done (all times are local, server and browser assumed to share a zone). | Simplified for a simulation. |
| **Verbose logging and `show-sql=true`** are left on. | Useful while developing; should be turned off for production. |
| **Dev-only CORS**: controllers allow `http://localhost:4200` through `@CrossOrigin`. | Fine for local development; needs configuration per environment. |

---

## 5. Ideas for future features and next improvements

### Highest value next
1. **Authentication and per-customer data** – accounts, "My bookings" instead of the global list, and authorization on cancel/view.
2. **Persistent database (PostgreSQL) with migrations** (Flyway) in place of H2 + `schema.sql`, plus a Docker Compose file; add a DB-level protection against overlap (exclusion constraint on `tstzrange` in PostgreSQL) as a second safety net behind the lock.
3. **Run the frontend tests and add CI** (GitHub Actions: `mvn test`, `ng build`, `ng test`) so regressions are caught automatically.
4. **End-to-end tests** (Playwright) covering search → reserve → book → cancel, including two browsers racing for the last car.

### Product features
- **Pricing**: daily rate per car type, extras costs, a total shown on the booking page, and a fictional-currency wallet for Smiles/Monopoly money.
- **Edit a booking** (change dates or extras) – with the same lock-first rule.
- **Opening hours and buffers** between rentals (cleaning time); business-day rules for pick-up.
- **Email/notification** on booking and cancellation (simulated outbox is enough).
- **Per-car photos and details** (seats, transmission, mileage) – image field on `cars`.
- **Admin view**: fleet management, add/retire cars, block a car for maintenance.
- **Calendar view** per car showing occupied periods.

### Technical improvements
- **Live updates** of the reserved/booked list and car availability (SSE or WebSocket), including a countdown on list entries.
- **Time zones**: store `Instant`/`OffsetDateTime` and show times in the user's zone.
- **Pagination/filters** on `/api/rentals` once data grows.
- **Production profile**: quieter logging, no `show-sql`, no H2 console, externalised CORS origin, actuator health checks.
- **API docs** (springdoc/OpenAPI) and a generated TypeScript client instead of handwritten DTO mapping.
- **Idempotency / retry safety** for reserve and book requests (double-click, flaky network).
- **Accessibility pass** (focus management after navigation, live-region announcements for the countdown).
