---
paths:
  - "InterviewAppServer/**"
---

# Backend rules

- Layering: endpoint → service → dao → model. Controllers never touch repositories; DTOs live in `endpoint/dto`.
- Any code that creates, books or cancels a rental locks the car row first via `CarRepository.findByIdForUpdate`.
- Inject `Clock`; tests use a fixed clock (`@TestConfiguration`) – no wall-clock calls.
- Map domain exceptions in `ApiExceptionHandler` (404 not found, 409 conflicts, 400 validation).
- Changing an entity? Update `src/main/resources/schema.sql` (`ddl-auto=validate`) and the tests/fixtures in `TestData`.
- Run `mvn test` before declaring backend work done.
