import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { BookingDetails } from '../models/booking-details.model';
import { Customer } from '../models/customer.model';
import { ExtraFeature } from '../models/extra-feature.model';
import { PaymentType } from '../models/payment-type.model';
import { RentalPeriod } from '../models/rental-period.model';
import { Rental, RentalStatus } from '../models/rental.model';
import { car, rentalDto } from '../testing/rental-fixtures';
import { RentalService } from './rental.service';

describe('RentalService', () => {

  const url = 'http://localhost:8080/api/rentals';
  let http: HttpTestingController;
  let service: RentalService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(RentalService);
  });

  afterEach(() => http.verify());

  it('reserves a car for a period', () => {
    let result: Rental | undefined;
    service.reserve(car(1), new RentalPeriod(new Date(2030, 0, 10, 10, 0), 2)).subscribe(r => result = r);

    const request = http.expectOne(url);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ carId: 1, startDateTime: '2030-01-10T10:00', days: 2 });
    request.flush(rentalDto());

    expect(result?.status).toBe(RentalStatus.RESERVED);
  });

  it('lists the active rentals as Rental models', () => {
    let result: Rental[] = [];
    service.getActive().subscribe(r => result = r);

    http.expectOne(url).flush([rentalDto({ id: 1 }), rentalDto({ id: 2 })]);

    expect(result.map(r => r.id)).toEqual([1, 2]);
    expect(result[0] instanceof Rental).toBeTrue();
  });

  it('loads one rental by id', () => {
    service.getById(7).subscribe();

    const request = http.expectOne(`${url}/7`);
    expect(request.request.method).toBe('GET');
    request.flush(rentalDto());
  });

  it('books with the customer, payment type and extras', () => {
    const details = new BookingDetails(
      new Customer(' Ann ', '+48 123 456 789', 'ann@example.com'), PaymentType.SMILES, [ExtraFeature.WASH_AFTER_USE]);
    service.book(7, details).subscribe();

    const request = http.expectOne(`${url}/7/book`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      name: 'Ann', phone: '+48 123 456 789', email: 'ann@example.com',
      paymentType: 'SMILES', extras: ['WASH_AFTER_USE']
    });
    request.flush(rentalDto({ status: RentalStatus.BOOKED }));
  });

  it('cancels a rental', () => {
    service.cancel(7).subscribe();

    const request = http.expectOne(`${url}/7/cancel`);
    expect(request.request.method).toBe('POST');
    request.flush(rentalDto({ status: RentalStatus.CANCELLED }));
  });
});
