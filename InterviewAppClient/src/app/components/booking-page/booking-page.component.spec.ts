import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Router } from '@angular/router';
import { Observable, Subject, of, throwError } from 'rxjs';
import { ExtraFeature } from '../../models/extra-feature.model';
import { PaymentType } from '../../models/payment-type.model';
import { Rental, RentalStatus } from '../../models/rental.model';
import { RentalService } from '../../services/rental.service';
import { rental } from '../../testing/rental-fixtures';
import { BookingPageComponent } from './booking-page.component';

describe('BookingPageComponent', () => {

  let fixture: ComponentFixture<BookingPageComponent>;
  let component: BookingPageComponent;
  let service: jasmine.SpyObj<RentalService>;

  const customer = { name: 'Ann Smith', phone: '+48 123 456 789', email: 'ann@example.com' };
  const booked = () => rental({
    status: RentalStatus.BOOKED, holdSecondsRemaining: null, customer, paymentType: PaymentType.SMILES
  });

  const element = () => fixture.nativeElement as HTMLElement;
  const text = () => element().textContent ?? '';

  async function create(rentalId = '7', loaded: Observable<Rental> = of(rental())) {
    service.getById.and.returnValue(loaded);
    fixture = TestBed.createComponent(BookingPageComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('rentalId', rentalId);
    // No fixture.whenStable(): the countdown's setInterval keeps the zone unstable forever.
    // The mocked service emits synchronously, so one change-detection pass is enough.
    fixture.detectChanges();
  }

  function fillValidForm() {
    component.form.patchValue({
      name: customer.name, phone: customer.phone, email: customer.email, paymentType: PaymentType.SMILES
    });
  }

  beforeEach(async () => {
    service = jasmine.createSpyObj<RentalService>('RentalService', ['getById', 'book', 'cancel', 'reserve']);
    await TestBed.configureTestingModule({
      imports: [BookingPageComponent],
      providers: [provideRouter([]), { provide: RentalService, useValue: service }]
    }).compileComponents();
  });

  it('shows the summary, the hold countdown and the booking form for a reservation', async () => {
    await create();

    expect(service.getById).toHaveBeenCalledWith(7);
    expect(text()).toContain('Complete your booking');
    expect(text()).toContain('SED-001');
    expect(element().querySelector('[role="timer"]')?.textContent).toMatch(/^\d+:\d{2}$/);
    expect(element().querySelector('form.booking-form')).not.toBeNull();
  });

  it('rejects an invalid booking link without calling the backend', async () => {
    await create('abc');

    expect(service.getById).not.toHaveBeenCalled();
    expect(element().querySelector('[role="alert"]')?.textContent).toContain('not valid');
  });

  it('shows the server message when the reservation cannot be loaded', async () => {
    await create('7', throwError(() => new HttpErrorResponse({ status: 404, error: { detail: 'Rental 7 not found.' } })));

    expect(element().querySelector('[role="alert"]')?.textContent).toContain('Rental 7 not found.');
  });

  it('offers to try again when loading fails, and loads the rental on retry', async () => {
    await create('7', throwError(() => new HttpErrorResponse({ status: 0 })));
    const retry = () => Array.from(element().querySelectorAll('button')).find(b => b.textContent?.includes('Try again'));
    expect(retry()).toBeDefined();

    service.getById.and.returnValue(of(rental()));
    retry()!.click();
    fixture.detectChanges();

    expect(service.getById).toHaveBeenCalledTimes(2);
    expect(element().querySelector('[role="alert"]')).toBeNull();
    expect(element().querySelector('form.booking-form')).not.toBeNull();
  });

  it('does not offer to retry a malformed booking link', async () => {
    await create('abc');

    expect(element().querySelector('button')).toBeNull();
  });

  it('announces that the hold has expired', async () => {
    await create('7', of(rental({ holdSecondsRemaining: 0 })));

    expect(element().querySelector('[role="alert"]')?.textContent).toContain('has expired');
  });

  it('shows the expired state once the hold has run out', async () => {
    await create('7', of(rental({ holdSecondsRemaining: 0 })));

    expect(text()).toContain('has expired');
    expect(element().querySelector('form.booking-form')).toBeNull();
  });

  it('shows explicit validation errors and does not book an invalid form', async () => {
    await create();
    component.form.patchValue({ name: '  ', phone: 'abc', email: 'not-an-email' });
    element().querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(service.book).not.toHaveBeenCalled();
    expect(text()).toContain('Please enter your name.');
    expect(text()).toContain('Phone number must be 6–20 characters');
    expect(text()).toContain('Please enter a valid email address');
    expect(text()).toContain('Please choose a payment type.');
    expect(element().querySelector('#phone')!.getAttribute('aria-invalid')).toBe('true');
    expect(element().querySelector('#phone')!.getAttribute('aria-describedby')).toContain('phone-error');
  });

  it('moves focus to the first invalid field when submitting an invalid form', async () => {
    await create();
    element().querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(document.activeElement).toBe(element().querySelector('#name'));
  });

  it('books with the entered details and shows the confirmation', async () => {
    service.book.and.returnValue(of(booked()));
    await create();
    fillValidForm();
    component.form.controls.extras.controls[ExtraFeature.WASH_AFTER_USE].setValue(true);
    component.onSubmit();
    fixture.detectChanges();

    const [id, details] = service.book.calls.mostRecent().args;
    expect(id).toBe(7);
    expect(details.toRequestBody()).toEqual({
      ...customer, paymentType: PaymentType.SMILES, extras: [ExtraFeature.WASH_AFTER_USE]
    });
    expect(text()).toContain('Booking confirmed');
    expect(text()).toContain('is confirmed');
  });

  it('ignores a second submit while the first booking request is running', async () => {
    const pending = new Subject<Rental>();
    service.book.and.returnValue(pending);
    await create();
    fillValidForm();

    component.onSubmit();
    component.onSubmit();
    fixture.detectChanges();

    expect(service.book).toHaveBeenCalledTimes(1);
    const buttons = Array.from(element().querySelectorAll<HTMLButtonElement>('.actions button'));
    expect(buttons.every(b => b.disabled)).toBeTrue();
    expect(text()).toContain('Booking…');
  });

  it('keeps the form and the entered values when booking fails for a non-conflict reason', async () => {
    service.book.and.returnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
    await create();
    fillValidForm();
    component.onSubmit();
    fixture.detectChanges();

    expect(service.getById).toHaveBeenCalledTimes(1);   // no reload
    expect(element().querySelector('form.booking-form')).not.toBeNull();
    expect(element().querySelector('[role="alert"]')?.textContent).toContain('Could not reach the server');
    expect(component.form.controls.name.value).toBe(customer.name);
    expect(component.submitting()).toBeFalse();
  });

  it('reloads the current state when booking hits a 409 (e.g. the hold expired)', async () => {
    service.book.and.returnValue(throwError(() =>
      new HttpErrorResponse({ status: 409, error: { detail: 'The reservation has expired.' } })));
    await create();
    // Received a few seconds ago, so it is expired relative to the component's 1 s clock tick.
    service.getById.and.returnValue(of(rental({ holdSecondsRemaining: 0 }, new Date(Date.now() - 5000))));
    fillValidForm();
    component.onSubmit();
    fixture.detectChanges();

    expect(service.getById).toHaveBeenCalledTimes(2);
    expect(text()).toContain('The reservation has expired.');
    expect(element().querySelector('form.booking-form')).toBeNull();
  });

  it('releases the reservation and returns to the search page', async () => {
    service.cancel.and.returnValue(of(rental({ status: RentalStatus.CANCELLED, holdSecondsRemaining: null })));
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    await create();

    component.onCancelReservation();

    expect(service.cancel).toHaveBeenCalledWith(7);
    expect(navigate).toHaveBeenCalledWith(['/']);
  });

  it('asks for confirmation before cancelling a booking, then shows the cancellation', async () => {
    await create('7', of(booked()));
    service.cancel.and.returnValue(of(rental({
      status: RentalStatus.CANCELLED, holdSecondsRemaining: null, customer, paymentType: PaymentType.SMILES,
      cancelledAt: '2030-01-01T09:00:00Z'
    })));

    component.onRequestCancelBooking();
    fixture.detectChanges();
    expect(element().querySelector('[aria-labelledby="confirm-cancel-text"]')).not.toBeNull();
    expect(service.cancel).not.toHaveBeenCalled();

    expect(document.activeElement?.textContent).toContain('Keep booking');

    component.onKeepBooking();
    fixture.detectChanges();
    expect(element().querySelector('[aria-labelledby="confirm-cancel-text"]')).toBeNull();
    expect(document.activeElement?.textContent).toContain('Cancel booking');

    component.onRequestCancelBooking();
    component.onConfirmCancelBooking();
    fixture.detectChanges();
    expect(service.cancel).toHaveBeenCalledTimes(1);
    expect(text()).toContain('Booking cancelled');
  });

  it('keeps the booking visible and explains why when cancelling fails without a conflict', async () => {
    await create('7', of(booked()));
    service.cancel.and.returnValue(throwError(() => new HttpErrorResponse({ status: 500, error: null })));

    component.onRequestCancelBooking();
    component.onConfirmCancelBooking();
    fixture.detectChanges();

    expect(service.getById).toHaveBeenCalledTimes(1);
    expect(text()).toContain('Booking confirmed');
    expect(element().querySelector('[role="alert"]')?.textContent).toContain('Cancelling failed');
  });
});
