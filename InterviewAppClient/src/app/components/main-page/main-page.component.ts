import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { Subject, catchError, of, switchMap, tap } from 'rxjs';
import { Car } from '../../models/car.model';
import { CarSearchCriteria } from '../../models/car-search-criteria.model';
import { apiErrorMessage, isConflict } from '../../services/api-error';
import { CarSearchStateService } from '../../services/car-search-state.service';
import { CarService } from '../../services/car.service';
import { RentalService } from '../../services/rental.service';
import { CarSearchFormComponent } from '../car-search-form/car-search-form.component';
import { CarResultsComponent } from '../car-results/car-results.component';
import { RentalListComponent } from '../rental-list/rental-list.component';
import { Rental } from '../../models/rental.model';

/**
 * Component layer – MainPageComponent.
 *
 * The main (home) page of the Car Rental app: lets the user search for cars
 * that are available for a given rental period and (optional) car type.
 * Clicking a car reserves it for 10 minutes and opens the booking page.
 * Below, current reservations and bookings link to their booking pages,
 * where they can be completed or cancelled.
 */
@Component({
  selector: 'app-main-page',
  standalone: true,
  imports: [CarSearchFormComponent, CarResultsComponent, RentalListComponent],
  template: `
    <div class="container">
      <h1>Car Rental</h1>
      <p class="subtitle">Choose when you want to pick up the car, for how long, and which type you need.</p>

      <app-car-search-form [searching]="loading()" [initialCriteria]="searchState.lastCriteria()"
                           (search)="onSearch($event)" />

      <section class="results-section" aria-live="polite" [attr.aria-busy]="loading()">
        @if (loading()) {
          <p class="status">Searching for available cars…</p>
        } @else if (error()) {
          <p class="status error" role="alert">{{ error() }}</p>
        } @else if (searchedCriteria(); as criteria) {
          <h2>Available cars</h2>
          @if (reserveError()) {
            <p class="status error" role="alert">{{ reserveError() }}</p>
          }
          <app-car-results [criteria]="criteria" [cars]="cars()" [reservingCarId]="reservingCarId()"
                           (carSelected)="onCarSelected($event)" />
        }
      </section>

      <section class="rentals-section" aria-labelledby="rentals-heading" [attr.aria-busy]="rentalsLoading()">
        <h2 id="rentals-heading">Reserved &amp; booked cars</h2>
        @if (rentalsLoading()) {
          <p class="status">Loading reservations and bookings…</p>
        } @else if (rentalsError()) {
          <p class="status error" role="alert">{{ rentalsError() }}</p>
        } @else {
          <app-rental-list [rentals]="rentals()" />
        }
      </section>
    </div>
  `,
  styles: [`
    .subtitle {
      color: #555;
      margin-bottom: 1.5rem;
    }

    .results-section,
    .rentals-section {
      margin-top: 2rem;

      h2 {
        border-bottom: 2px solid #1a237e;
        padding-bottom: 0.5rem;
      }
    }

    .status {
      color: #666;
      font-style: italic;
      margin-bottom: 1rem;
    }

    .status.error {
      color: #c62828;
    }
  `]
})
export class MainPageComponent implements OnInit {

  private readonly carService = inject(CarService);
  private readonly rentalService = inject(RentalService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly searchState = inject(CarSearchStateService);

  /** Search requests; switchMap cancels a still-running search when a new one starts. */
  private readonly searches = new Subject<CarSearchCriteria>();

  readonly cars = signal<Car[]>([]);
  readonly searchedCriteria = signal<CarSearchCriteria | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly reservingCarId = signal<number | null>(null);
  readonly reserveError = signal<string | null>(null);

  readonly rentals = signal<Rental[]>([]);
  readonly rentalsLoading = signal(true);
  readonly rentalsError = signal<string | null>(null);

  constructor() {
    this.searches.pipe(
      tap(criteria => {
        this.searchState.lastCriteria.set(criteria);
        this.loading.set(true);
        this.error.set(null);
      }),
      switchMap(criteria => this.carService.searchAvailable(criteria).pipe(
        tap(cars => {
          this.cars.set(cars);
          this.searchedCriteria.set(criteria);
        }),
        catchError(err => {
          console.error('Error searching for cars:', err);
          this.error.set(apiErrorMessage(err, 'Could not search for cars. Please try again.'));
          return of(null);
        })
      )),
      takeUntilDestroyed()
    ).subscribe(() => this.loading.set(false));
  }

  ngOnInit(): void {
    this.loadRentals();

    // Returning to the page (e.g. from the booking page): repeat the last search
    // so the results reflect current availability.
    const last = this.searchState.lastCriteria();
    if (last !== null && last.period.start > new Date()) {
      this.onSearch(last);
    }
  }

  /** Loads the current reservations and bookings (reloaded each time the page opens). */
  private loadRentals(): void {
    this.rentalsLoading.set(true);
    this.rentalsError.set(null);
    this.rentalService.getActive().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: rentals => {
        this.rentals.set(rentals);
        this.rentalsLoading.set(false);
      },
      error: err => {
        console.error('Error loading rentals:', err);
        this.rentalsError.set(apiErrorMessage(err, 'Could not load reservations and bookings.'));
        this.rentalsLoading.set(false);
      }
    });
  }

  onSearch(criteria: CarSearchCriteria): void {
    this.reserveError.set(null);
    this.searches.next(criteria);
  }

  /** Reserves the chosen car and opens its booking page. */
  onCarSelected(car: Car): void {
    const criteria = this.searchedCriteria();
    if (criteria === null || this.reservingCarId() !== null) {
      return;
    }
    this.reservingCarId.set(car.id);
    this.reserveError.set(null);

    this.rentalService.reserve(car, criteria.period).subscribe({
      next: rental => {
        // Keep reservingCarId set: the cards stay disabled until navigation replaces
        // this page, so a second click cannot try to reserve the car again.
        this.router.navigate(['/booking', rental.id]);
      },
      error: err => {
        this.reservingCarId.set(null);
        if (isConflict(err)) {
          // Someone else got there first – refresh the list.
          this.searches.next(criteria);
          this.reserveError.set(`Sorry, ${car.licensePlate} was just taken by another customer. The list has been refreshed.`);
        } else {
          this.reserveError.set(apiErrorMessage(err, 'Could not reserve the car. Please try again.'));
        }
      }
    });
  }
}
