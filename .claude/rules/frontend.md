---
paths:
  - "InterviewAppClient/**"
---

# Frontend rules

- Standalone components with `signal`/`computed`/`input`/`output`; no NgModules.
- HTTP only in `services/`; map JSON to model classes there. Shared types and behaviour belong in `models/`.
- Template control flow `@if/@for/@let`; keep `strictTemplates` clean.
- Show server errors via `api-error.ts`; handle 409 (car taken / expired / already cancelled) explicitly.
- Shared styles (`.type-badge`, `.car-photo`) live in `src/styles.scss`; component styles stay in the component's `.scss`.
- Run `npx ng build` before declaring frontend work done.
