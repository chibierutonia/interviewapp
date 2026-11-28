import { Component, DestroyRef, ElementRef, Injector, OnInit, afterNextRender, computed, inject, input, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { BookingDetails } from '../../models/booking-details.model';
import { Customer } from '../../models/customer.model';
import { ALL_EXTRA_FEATURES, EXTRA_FEATURE_LABELS, ExtraFeature } from '../../models/extra-feature.model';
import { ALL_PAYMENT_TYPES, PAYMENT_TYPE_LABELS, PaymentType } from '../../models/payment-type.model';
import { Rental } from '../../models/rental.model';
import { apiErrorMessage, isConflict } from '../../services/api-error';
import { RentalService } from '../../services/rental.service';

/** Rejects values that are empty or only whitespace. */
function notBlankValidator(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim().length === 0 ? { required: true } : null;
}

/** One checkbox per extra feature, all unchecked. */
function extrasControls(): Record<ExtraFeature, FormControl<boolean>> {
  return Object.fromEntries(
    ALL_EXTRA_FEATURES.map(feature => [feature, new FormControl(false, { nonNullable: true })])
  ) as Record<ExtraFeature, FormControl<boolean>>;
}

/**
 * Component layer – BookingPageComponent.
 *
 * Route: /booking/:rentalId
 *
 * Shown after the customer picks a car from the search results (which places
 * a 10-minute hold on it). Displays the rental summary and a countdown, and
 * collects the customer's contact details, payment type and extras to book
 * the car. After booking it shows the confirmation.
 *
 * Cancelling: a reservation can be released at any time (back to search);
 * a booking can be cancelled, after confirmation, until pick-up.
 */
@Component({
  selector: 'app-booking-page',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, RouterLink],
  templateUrl: './booking-page.component.html',
  styleUrl: './booking-page.component.scss'
})
export class BookingPageComponent implements OnInit {

  /** Bound from the :rentalId route parameter. */
  readonly rentalId = input.required<string>();

  private readonly rentalService = inject(RentalService);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  readonly rental = signal<Rental | null>(null);
  readonly loading = signal(true);
  readonly loadError = signal<string | null>(null);
  readonly submitting = signal(false);
  readonly cancelling = signal(false);
  readonly actionError = signal<string | null>(null);
  /** The customer clicked "Cancel booking" and is being asked to confirm. */
  readonly confirmingCancel = signal(false);

  private readonly heading = viewChild<ElementRef<HTMLElement>>('heading');
  private readonly cancelButton = viewChild<ElementRef<HTMLElement>>('cancelButton');
  private readonly keepButton = viewChild<ElementRef<HTMLElement>>('keepButton');

  /** The rental id from the route, or null when the link is malformed. */
  readonly validRentalId = computed(() => {
    const id = Number(this.rentalId());
    return Number.isInteger(id) && id > 0 ? id : null;
  });

  /** Ticks every second to drive the countdown. */
  private readonly now = signal(new Date());

  readonly holdRemainingMs = computed(() => this.rental()?.holdRemainingMs(this.now()) ?? 0);
  readonly expired = computed(() => this.rental()?.isExpired(this.now()) ?? false);
  readonly canCancelBooking = computed(() => this.rental()?.canCancelBooking(this.now()) ?? false);
  /** Countdown text, e.g. "9:05". */
  readonly countdown = computed(() => {
    const totalSeconds = Math.ceil(this.holdRemainingMs() / 1000);
    return `${Math.floor(totalSeconds / 60)}:${String(totalSeconds % 60).padStart(2, '0')}`;
  });

  readonly paymentTypes = ALL_PAYMENT_TYPES;
  readonly paymentTypeLabels = PAYMENT_TYPE_LABELS;
  readonly extraFeatures = ALL_EXTRA_FEATURES;
  readonly extraFeatureLabels = EXTRA_FEATURE_LABELS;
  readonly nameMaxLength = Customer.NAME_MAX_LENGTH;
  readonly emailMaxLength = Customer.EMAIL_MAX_LENGTH;

  readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [notBlankValidator, Validators.maxLength(Customer.NAME_MAX_LENGTH)]
    }),
    phone: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(Customer.PHONE_PATTERN)]
    }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(Customer.EMAIL_MAX_LENGTH)]
    }),
    paymentType: new FormControl<PaymentType | null>(null, Validators.required),
    extras: new FormGroup(extrasControls())
  });

  constructor() {
    const timer = setInterval(() => this.now.set(new Date()), 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  ngOnInit(): void {
    this.loadRental();
  }

  /** Whether a control should display its validation error. */
  showError(control: AbstractControl): boolean {
    return control.invalid && control.touched;
  }

  onSubmit(): void {
    const rental = this.rental();
    if (rental === null || this.expired() || this.submitting()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.afterRender(() => this.host.nativeElement.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
      return;
    }

    const { name, phone, email, paymentType, extras } = this.form.getRawValue();
    if (paymentType === null) {   // unreachable while the form is valid; narrows the type
      this.form.controls.paymentType.markAsTouched();
      return;
    }
    const chosenExtras = this.extraFeatures.filter(feature => extras[feature]);
    const details = new BookingDetails(new Customer(name, phone, email), paymentType, chosenExtras);

    this.submitting.set(true);
    this.actionError.set(null);
    this.rentalService.book(rental.id, details).subscribe({
      next: booked => {
        this.rental.set(booked);
        this.submitting.set(false);
        this.afterRender(() => this.heading()?.nativeElement.focus());
      },
      error: err => {
        this.submitting.set(false);
        this.actionError.set(apiErrorMessage(err, 'Booking failed. Please try again.'));
        // 409: the reservation expired or was booked/cancelled meanwhile – show its current
        // state. Any other failure (network, validation) keeps the form so the user can retry.
        if (isConflict(err)) {
          this.loadRental();
        }
      }
    });
  }

  /** Releases the reservation (hold) and returns to the search page. */
  onCancelReservation(): void {
    this.cancel(() => this.router.navigate(['/']));
  }

  /** First click on "Cancel booking": ask for confirmation. */
  onRequestCancelBooking(): void {
    this.actionError.set(null);
    this.confirmingCancel.set(true);
    this.afterRender(() => this.keepButton()?.nativeElement.focus());
  }

  onKeepBooking(): void {
    this.confirmingCancel.set(false);
    this.afterRender(() => this.cancelButton()?.nativeElement.focus());
  }

  /** Confirmed: cancels the booking and shows the cancellation on this page. */
  onConfirmCancelBooking(): void {
    this.cancel(cancelled => {
      this.rental.set(cancelled);
      this.afterRender(() => this.heading()?.nativeElement.focus());
    });
  }

  private cancel(onCancelled: (cancelled: Rental) => void): void {
    const rental = this.rental();
    if (rental === null || this.cancelling()) {
      return;
    }
    this.cancelling.set(true);
    this.actionError.set(null);
    this.rentalService.cancel(rental.id).subscribe({
      next: cancelled => {
        this.cancelling.set(false);
        this.confirmingCancel.set(false);
        onCancelled(cancelled);
      },
      error: err => {
        this.cancelling.set(false);
        this.confirmingCancel.set(false);
        this.actionError.set(apiErrorMessage(err, 'Cancelling failed. Please try again.'));
        // 409 (already cancelled, or the rental has started meanwhile) – show its current state.
        if (isConflict(err)) {
          this.loadRental();
        }
      }
    });
  }

  /** Runs the action once the pending state change has been rendered (e.g. to move focus to new content). */
  private afterRender(action: () => void): void {
    afterNextRender(action, { injector: this.injector });
  }

  /** Loads (or reloads) the rental; also behind the "Try again" button. */
  loadRental(): void {
    const id = this.validRentalId();
    if (id === null) {
      this.loading.set(false);
      this.loadError.set('This booking link is not valid.');
      return;
    }
    this.loading.set(true);
    this.loadError.set(null);
    this.rentalService.getById(id).subscribe({
      next: rental => {
        this.rental.set(rental);
        this.loading.set(false);
      },
      error: err => {
        this.loading.set(false);
        this.loadError.set(apiErrorMessage(err,
          'This reservation could not be found. It may have expired – please search again.'));
      }
    });
  }
}
