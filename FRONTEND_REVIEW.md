# Frontend review – InterviewAppClient

Scope: the Angular 21 client only. No backend contract was changed, and I found no incompatibility between client and API.

## Summary

The client was already in good shape. It uses standalone components, signals, reactive forms and `@if/@for`. HTTP calls live only in `services/`, and server errors go through `api-error.ts`. The domain rules are respected: 409 is handled explicitly, the countdown comes from `holdSecondsRemaining`, and duplicate submits are guarded. I found one failing test suite, a handful of accessibility problems and some duplication. All of them are fixed below.

## Findings and changes

### Correctness and tests
| # | Finding | Priority | Change |
|---|---------|----------|--------|
| 1 | **8 of 45 tests failed before I touched anything.** `MainPageComponent.spec` mocked `RentalService` without `getActive`, which `ngOnInit` calls. | High | The mock now includes `getActive`, and the spec provides a router. |
| 2 | The services had no tests, so the contract with the backend (query parameter names, local date-time format, request bodies) was unchecked. | Medium | Added `car.service.spec.ts` and `rental.service.spec.ts` using `HttpTestingController`. |
| 3 | `RentalListComponent` and the rentals load error had no tests. | Medium | Added `rental-list.component.spec.ts` and two main-page specs. |

### Error handling and usability
| # | Finding | Change |
|---|---------|--------|
| 4 | If loading the rentals list failed (backend down), the only way to recover was a full page reload. | The error now has a "Try again" button (`MainPageComponent.loadRentals()`). |
| 5 | The same dead end existed on the booking page, while the 10-minute hold kept running. | The booking page has a "Try again" button. It is not shown for a malformed link. `validRentalId` is now a `computed`, which replaces the inline parsing. |
| 6 | The hard-coded `http://localhost:8080` URL appeared in three places: two services and the error message. | New `services/api-config.ts` (`API_BASE_URL`, `API_URL`). |
| 7 | The `favicon.ico` referenced in `index.html` did not exist, so every page load produced a 404. | Added `public/favicon.svg` and pointed the link at it. |
| 8 | A long e-mail address could overflow the `<dl>` on narrow screens. | `dd { overflow-wrap: anywhere }`. |

### Accessibility
| # | Finding | Change |
|---|---------|--------|
| 10 | The focus ring on inputs was `#90caf9` on white (1.75:1), below the 3:1 minimum for UI components. | `:focus-visible` outline `#1976d2` (4.6:1), and the input border is `#757575`. Invalid fields are styled from `aria-invalid` instead of `ng-invalid.ng-touched`, so the visual state and the announced state can't diverge. |
| 11 | After an invalid submit, focus stayed on the button and the user had to hunt for the error. | Focus moves to the first invalid field on both forms. This applies to the payment radios too. |
| 12 | The cancel-booking confirmation was a `role="alertdialog"` with no focus handling. The clicked button vanished and focus was lost. | It is now a labelled `role="group"`. Focus moves to "Keep booking" when it opens, and back to "Cancel booking" if kept. |
| 13 | After booking or cancelling, the form was replaced by the result and nothing moved focus, so screen-reader users got no clear signal. | Focus moves to the `<h1>` (`tabindex="-1"`). |
| 14 | The "reservation has expired" message appeared without being announced. | Added `role="alert"`. |
| 15 | Car cards read as "Sedan SED-001 Sedan SED-001 Reserve →", because the photo's alt text duplicated the visible text. The rental links used an `aria-label` that hid the dates and status. | The stock photos are decorative (`alt=""`). The `aria-label` was removed, so the full link content is read. |

### Maintainability
| # | Finding | Change |
|---|---------|--------|
| 16 | `.status`, `.plate`, `.field*` and `.button` were copied across 3–4 component stylesheets, with slight drift between the copies. | Moved to `styles.scss`, as the frontend rules ask for shared styles. Components keep only their layout. |
| 17 | `AppComponent` had an unused `title` field and `styles: []`. | Removed. |

## Checks run

- `npx ng build`: succeeds, with no template or type errors.
- `npx ng test --watch=false --browsers=ChromeHeadless`: **60 of 60 pass**. Before my changes it was 37 of 45, with 8 failing.
- Not run: manual browser testing against the live backend, and an automated accessibility audit (axe or Lighthouse). The contrast ratios were computed by script.

## Remaining risks and suggestions (not done)

- **Time zones.** The client sends the browser's local `yyyy-MM-ddTHH:mm` as a `LocalDateTime`, and the server validates it against its own `Clock`. If the browser and the server are in different zones, "in the past" checks and availability could be off. The API has no offset or zone field. This is a contract question, so I did not change it.
- **Booking page and route changes.** `loadRental()` runs once from `ngOnInit`. Navigating directly from `/booking/1` to `/booking/2` would reuse the component and show stale data. The UI never does that, but an `effect` on `rentalId` would fix it.
- **Idle timer.** The 1-second `now` timer keeps running after a booking is confirmed. It is harmless, but it keeps the zone busy and is why the booking spec avoids `whenStable()`.
- **Search form `min`.** `minStartDateTime` is computed once at construction, so it goes stale on a long-open tab. The validator re-checks on submit, so no invalid search is sent.
- **Date format.** `'EEE d MMM y, HH:mm'` is repeated across templates. A `DATE_PIPE_DEFAULT_OPTIONS` provider would centralise it. I left it because the saving is small.
- **API base URL.** It is still a constant. Deploying anywhere other than localhost would need a proxy or a build-time environment file.
- **Live region.** The results section wraps the whole result list in `aria-live="polite"`. A dedicated, shorter status message would be quieter for screen readers.
- **Pre-existing, outside the frontend.** The git status shows staged-then-deleted `Item*` files, which are unrelated to this review. `REPORT.md` is also modified and partly staged. I left both alone.
