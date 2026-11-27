# InterviewApp

A full-stack starter template with a **Java 21 / Spring Boot** backend and an **Angular 21 / TypeScript** frontend.

---

## Project Structure

```
InterviewApp/
├── pom.xml                          ← Root Maven POM (multi-module)
├── InterviewAppServer/              ← Backend module
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/interviewapp/server/
│       │   ├── InterviewAppServerApplication.java   ← Spring Boot entry point
│       │   ├── config/
│       │   │   ├── DataSeederConfig.java             ← Seeds the fleet (3 sedans, 4 SUVs, 5 vans)
│       │   │   └── TimeConfig.java                   ← Clock bean + scheduling
│       │   ├── model/                                ← Domain model / JPA entities
│       │   │   ├── Car.java, CarType.java, CarStatus.java
│       │   │   └── Rental.java, RentalStatus.java, RentalPeriod.java
│       │   ├── dao/CarRepository.java, RentalRepository.java   ← DAO layer (Spring Data JPA)
│       │   ├── service/CarService.java, RentalService.java     ← Service layer (+ exceptions)
│       │   └── endpoint/                             ← Endpoint (REST) layer
│       │       ├── CarController.java, RentalController.java
│       │       ├── ApiExceptionHandler.java          ← Exceptions → HTTP problem details
│       │       └── dto/                              ← Request/response records
│       ├── main/resources/
│       │   ├── application.properties                ← H2 & server config
│       │   └── schema.sql                            ← Database schema
│       └── test/java/com/interviewapp/server/
│           ├── model/RentalTest.java, RentalPeriodTest.java
│           ├── dao/CarRepositoryTest.java
│           ├── service/CarServiceTest.java, RentalServiceTest.java, RentalConcurrencyTest.java, FleetCapacityTest.java
│           └── endpoint/CarControllerTest.java, RentalControllerTest.java, ApiErrorHandlingTest.java
└── InterviewAppClient/              ← Frontend module
    ├── angular.json
    ├── package.json
    ├── tsconfig.json
    └── src/
        ├── index.html
        ├── main.ts
        ├── styles.scss
        └── app/
            ├── app.component.ts
            ├── app.config.ts
            ├── app.routes.ts
            ├── models/                            ← Model layer (Car, Rental, RentalPeriod, BookingDetails, …)
            ├── services/                          ← Service layer (CarService, RentalService – backend API calls)
            ├── testing/                           ← Shared fixtures for the *.spec.ts unit tests
            (public/images/cars/                   ← Stock photo per car type, CC0 – see CREDITS.md there)
            └── components/
                ├── main-page/main-page.component.ts   ← Component layer (home – car search)
                ├── car-search-form/                    ← Search form (date/time, duration, type)
                ├── car-results/                        ← Available cars list with photos (click to reserve)
                ├── rental-list/                        ← Reserved & booked cars on the main page (click to manage)
                └── booking-page/                       ← /booking/:rentalId – book, view or cancel
```

---

## Prerequisites

| Tool       | Required Version |
|------------|-----------------|
| Java       | 21              |
| Maven      | 5.x             |
| Node.js    | ≥ 20.19 or ≥ 22.12 |
| Angular CLI| 21.x            |

---

## Running the Backend

```bash
cd InterviewAppServer
mvn spring-boot:run
```

The server starts on **http://localhost:8080**.

### H2 Console
Browse to **http://localhost:8080/h2-console**
- JDBC URL: `jdbc:h2:mem:interviewappdb`
- Username: `sa`
- Password: *(empty)*

### REST API Endpoints

| Method | URL                                                        | Description                                          |
|--------|------------------------------------------------------------|------------------------------------------------------|
| GET    | `/api/cars`                                                | List the fleet with each car's current status        |
| GET    | `/api/cars/{id}`                                           | Get a car with its current status                    |
| GET    | `/api/cars/available?startDateTime=…&days=…[&type=…]`      | Cars free for the whole period (`type` omitted = any) |
| GET    | `/api/rentals`                                             | Current reservations (unexpired) and bookings not yet ended, soonest first |
| POST   | `/api/rentals` `{carId, startDateTime, days}`              | Reserve a car (10-minute hold); 409 if taken         |
| GET    | `/api/rentals/{id}`                                        | Get a rental (incl. `holdSecondsRemaining`, `cancellable`) |
| POST   | `/api/rentals/{id}/book` `{name, phone, email, paymentType, extras}` | Book a reservation; 409 if expired, booked or cancelled |
| POST   | `/api/rentals/{id}/cancel`                                 | Cancel a reservation, or a booking before pick-up; 409 otherwise |

`paymentType` is `SMILES` or `MONOPOLY_MONEY`; `extras` is a list of `WASH_AFTER_USE`, `CHRISTMAS_LIGHTS` (optional).

`startDateTime` is a local date/time in the server's time zone, e.g. `2026-12-01T10:00`; `days` is 1–30 (a day = same time of day, N calendar days later; the end is exclusive); `type` is `SEDAN`, `SUV` or `VAN`.
Invalid input (malformed JSON, bad dates/parameters, out-of-range values) returns `400` as an RFC 9457 problem; conflicts return `409`.

### Car rental model

- **cars** – the fixed fleet. **rentals** – a claim on one car for `[start, start + days)`:
  `RESERVED` (held for 10 minutes, `reserved_until`) → `BOOKED`, or `CANCELLED`.
  Reservations can be cancelled any time, bookings until pick-up; cancelled rentals are kept for the
  record (with the customer's details, if booked) but free the car immediately.
- A car's status (`AVAILABLE` / `RESERVED` / `BOOKED`) is derived per period from the active rentals
  overlapping it, so a car booked for two days next week can still be rented by someone else tomorrow.
  Expired reservations stop blocking the car immediately and are deleted by a scheduled job.
- **Pessimistic locking:** reserving, booking or cancelling first locks the car row (`SELECT … FOR UPDATE`), so
  writes for the same car are serialised and rental periods of one car can never overlap.

---

## Running the Frontend

```bash
cd InterviewAppClient
npm install
npm start
```

The dev server starts on **http://localhost:4200**.

---

## Running Backend Tests

```bash
cd InterviewAppServer
mvn test
```

## Running Frontend Tests

```bash
cd InterviewAppClient
npx ng test --watch=false --browsers=ChromeHeadless
```

Karma needs a Chromium-based browser; if Chrome is not installed, point `CHROME_BIN` at Edge
(e.g. `C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe`).
