# InterviewApp – Car Rental simulation

Multi-module Maven project: Spring Boot 3.4 / Java 21 backend (`InterviewAppServer`, H2 in-memory)
and Angular 21 / TypeScript frontend (`InterviewAppClient`). See `../README.md` for structure and API table.

## Commands

| Task | Command |
|------|---------|
| Run backend (http://localhost:8080) | `cd InterviewAppServer && mvn spring-boot:run` |
| Backend tests | `cd InterviewAppServer && mvn test` (needs network the first time for plugins) |
| Run frontend (http://localhost:4200) | `cd InterviewAppClient && npm start` |
| Frontend build / type-check | `cd InterviewAppClient && npx ng build` |
| Frontend tests | `cd InterviewAppClient && npx ng test --watch=false` |

Ports 4200 / 8080 may already be used by the user's own dev servers – reuse them instead of starting another.

## Architecture

Backend layers (`com.interviewapp.server`): `model` (entities, records, enums) → `dao` (Spring Data JPA) →
`service` → `endpoint` (controllers, `dto/` records, `ApiExceptionHandler` → RFC 9457 `ProblemDetail`).
Frontend (`src/app`): `models` (classes/enums with behaviour), `services` (HTTP only), `components` (UI).

Domain rules – do not break these:
- Fleet is fixed: 3 Sedans, 4 SUVs, 5 Vans (`CarType.getFleetSize()`, seeded by `DataSeederConfig`).
- A `Rental` claims one car for the half-open period `[start, start + days)`; days 1–30.
  Status: `RESERVED` (10-minute hold) → `BOOKED`, or `CANCELLED`. Back-to-back rentals are allowed.
- Car status (AVAILABLE/RESERVED/BOOKED) is **derived per period** from active rentals, never stored on the car.
  Active = BOOKED, or RESERVED with an unexpired hold.
- Rentals of one car must never overlap. Reserve, book and cancel **must lock the car row first**
  (`CarRepository.findByIdForUpdate`, `PESSIMISTIC_WRITE`) and only then check/load rentals.
  `RentalConcurrencyTest` guards this.
- Time comes from the injected `Clock` bean – never call `Instant.now()`/`LocalDateTime.now()` directly.
- The server sends `holdSecondsRemaining`; the client countdown must not rely on the browser clock.
- Schema is `schema.sql` (`ddl-auto=validate`): entity changes require a matching `schema.sql` change.
- Validation is duplicated on client and server (e.g. phone regex `^\+?[0-9 ()-]{6,20}$`); keep them in sync.
  Validation messages are explicit English strings (the system locale may be Polish).

## Conventions
- OO style: put behaviour on model classes (`Rental.book/cancel`, `Car.imageUrl`), keep services thin.
- Angular: standalone components, signals, reactive forms, `@if/@for` control flow, strict templates.
  Route params arrive via `withComponentInputBinding()`. Components in `components/`, models in `models/`, API calls only in `services/`.
- Car photos are per type, in `../InterviewAppClient/public/images/cars` (CC0, see `CREDITS.md` there).
- New backend behaviour needs tests in the matching `src/test` package; update `../README.md` when the API or structure changes.
- Do not commit unless asked.

## Gotchas
- Windows: large multi-file writes with shell heredocs break on mixed quotes – use the dedicated file tools.
- `.car-photo` images: a `height` attribute does not size them; CSS `aspect-ratio` + `height: auto` decides.

## Claude config
- `rules` – path-scoped rules (backend, frontend)
- `skills` – `backend-review`, `frontend-review`
- `settings.json` – shared permissions; personal overrides go in `.claude/settings.local.json` (gitignored)
