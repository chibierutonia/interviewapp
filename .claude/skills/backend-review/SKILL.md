---
name: backend-review
description: Review and improve the backend only of this Car Rental application.
---

Backend review
The system reserves cars by type (Sedan, SUV, or Van), with a configurable fleet limit per type, pickup date/time, and rental duration in days. A booking must be rejected when it would exceed the available fleet during any part of its rental period.
1. Inspect the domain model, reservation/availability logic, API, persistence layer, configuration, and tests.
2. Verify interval handling and capacity calculations. In particular, check peak simultaneous bookings—not merely the total number of reservations that overlap. Confirm whether rental days mean 24-hour periods or calendar days, and keep the implementation consistent with the project's stated rules.
3. Check validation, date/time and timezone handling, boundary cases, clear API errors, and separation of domain logic from infrastructure.
4. Assess concurrent booking safety. Ensure availability checking and reservation creation cannot race and overbook the fleet; explain or implement the appropriate transactional/locking approach for the actual persistence technology.
5. Add or update unit and integration tests for capacity limits, overlapping and adjacent reservations, invalid input, boundaries, and concurrency where practical.
6. Implement focused improvements, run the available tests and checks, and fix failures caused by your changes.
   Finish with a concise report: key findings, changes made, tests/checks run, and any remaining risks. Do not claim a check passed unless you ran it.