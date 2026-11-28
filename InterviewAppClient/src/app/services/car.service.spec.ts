import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { CarSearchCriteria } from '../models/car-search-criteria.model';
import { CarType } from '../models/car-type.model';
import { Car } from '../models/car.model';
import { RentalPeriod } from '../models/rental-period.model';
import { CarService } from './car.service';

describe('CarService', () => {

  let http: HttpTestingController;
  let service: CarService;
  const period = new RentalPeriod(new Date(2030, 0, 10, 9, 5), 3);

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(CarService);
  });

  afterEach(() => http.verify());

  it('searches with a local date-time, the duration and the car type', () => {
    let cars: Car[] = [];
    service.searchAvailable(new CarSearchCriteria(period, CarType.VAN)).subscribe(result => cars = result);

    const request = http.expectOne(r => r.url === 'http://localhost:8080/api/cars/available');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('startDateTime')).toBe('2030-01-10T09:05');
    expect(request.request.params.get('days')).toBe('3');
    expect(request.request.params.get('type')).toBe('VAN');
    request.flush([{ id: 9, type: 'VAN', licensePlate: 'VAN-001' }]);

    expect(cars[0] instanceof Car).toBeTrue();
    expect(cars[0].licensePlate).toBe('VAN-001');
  });

  it('omits the type parameter when any type is acceptable', () => {
    service.searchAvailable(new CarSearchCriteria(period)).subscribe();

    const request = http.expectOne(r => r.url.endsWith('/available'));
    expect(request.request.params.has('type')).toBeFalse();
    request.flush([]);
  });
});
