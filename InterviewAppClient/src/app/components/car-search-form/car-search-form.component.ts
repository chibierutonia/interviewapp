import { Component, ElementRef, Injector, OnInit, afterNextRender, computed, inject, input, output } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ALL_CAR_TYPES, CAR_TYPE_LABELS, CarType } from '../../models/car-type.model';
import { CarSearchCriteria } from '../../models/car-search-criteria.model';
import { RentalPeriod } from '../../models/rental-period.model';

/** Rejects datetime-local values that lie in the past. */
function notInPastValidator(control: AbstractControl<string>): ValidationErrors | null {
  if (!control.value) {
    return null;
  }
  const start = RentalPeriod.parseLocalDateTime(control.value);
  if (Number.isNaN(start.getTime())) {
    return { invalidDate: true };
  }
  // Compare at minute precision, which is what the input offers.
  const now = new Date();
  now.setSeconds(0, 0);
  return start < now ? { inPast: true } : null;
}

/** The next full hour from now – a sensible default pick-up time. */
function nextFullHour(): Date {
  const date = new Date();
  date.setHours(date.getHours() + 1, 0, 0, 0);
  return date;
}

/**
 * Component layer – CarSearchFormComponent.
 *
 * Collects the rental start date/time, duration (in days) and optional car
 * type, and emits a {@link CarSearchCriteria} when the user clicks Search.
 */
@Component({
  selector: 'app-car-search-form',
  standalone: true,
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './car-search-form.component.html',
  styleUrl: './car-search-form.component.scss'
})
export class CarSearchFormComponent implements OnInit {

  /** Disables the Search button while a search is in progress. */
  readonly searching = input(false);

  /** Criteria to pre-fill the form with (e.g. the previous search), if any. */
  readonly initialCriteria = input<CarSearchCriteria | null>(null);

  /** Emitted with valid criteria when the form is submitted. */
  readonly search = output<CarSearchCriteria>();

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  readonly carTypes = ALL_CAR_TYPES;
  readonly carTypeLabels = CAR_TYPE_LABELS;
  readonly durationOptions = Array.from(
    { length: RentalPeriod.MAX_DAYS - RentalPeriod.MIN_DAYS + 1 },
    (_, i) => RentalPeriod.MIN_DAYS + i
  );
  readonly minStartDateTime = RentalPeriod.formatLocalDateTime(new Date());

  readonly form = new FormGroup({
    startDateTime: new FormControl(RentalPeriod.formatLocalDateTime(nextFullHour()), {
      nonNullable: true,
      validators: [Validators.required, notInPastValidator]
    }),
    durationDays: new FormControl(RentalPeriod.MIN_DAYS, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(RentalPeriod.MIN_DAYS), Validators.max(RentalPeriod.MAX_DAYS)]
    }),
    carType: new FormControl<CarType | null>(null)
  });

  private readonly formValue = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  /** The return date/time implied by the current pick-up time and duration, or null while the pick-up time is invalid. */
  readonly returnDateTime = computed<Date | null>(() => {
    const { startDateTime, durationDays } = this.formValue();
    if (!startDateTime || durationDays === undefined) {
      return null;
    }
    const start = RentalPeriod.parseLocalDateTime(startDateTime);
    if (Number.isNaN(start.getTime())) {
      return null;
    }
    return new RentalPeriod(start, durationDays).end;
  });

  ngOnInit(): void {
    const initial = this.initialCriteria();
    if (initial !== null) {
      this.form.setValue({
        startDateTime: RentalPeriod.formatLocalDateTime(initial.period.start),
        durationDays: initial.period.days,
        carType: initial.carType
      });
    }
  }

  onSubmit(): void {
    // Re-validate: the start time may have slipped into the past since it was entered.
    this.form.controls.startDateTime.updateValueAndValidity();
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      // Once the error message is rendered, move focus to the offending field.
      afterNextRender(
        () => this.host.nativeElement.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus(),
        { injector: this.injector }
      );
      return;
    }
    const { startDateTime, durationDays, carType } = this.form.getRawValue();
    const period = new RentalPeriod(RentalPeriod.parseLocalDateTime(startDateTime), durationDays);
    this.search.emit(new CarSearchCriteria(period, carType));
  }
}
