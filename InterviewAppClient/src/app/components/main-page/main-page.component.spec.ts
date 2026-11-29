import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { CarSearchCriteria } from '../../models/car-search-criteria.model';
import { CarType } from '../../models/car-type.model';
import { Car } from '../../models/car.model';
import { RentalPeriod } from '../../models/rental-period.model';
import { CarService } from '../../services/car.service';
import { RentalService } from '../../services/rental.service';
import { car, rental } from '../../testing/rental-fixtures';
import { MainPageComponent } from './main-page.component';

describe('MainPageComponent', () => {

  let fixture: ComponentFixture<MainPageComponent>;
  let component: MainPageComponent;
  let cars: jasmine.SpyObj<CarService>;
  let rentals: jasmine.SpyObj<RentalService>;
  let navigate: jasmine.Spy;

  const start = new Date();
  start.setDate(start.getDate() + 3);
  start.setHours(10, 0, 0, 0);
  const criteria = new CarSearchCriteria(new RentalPeriod(start, 2), CarType.SEDAN);
  const fleet: Car[] = [car(1), car(2)];

  const element = () => fixture.nativeElement as HTMLElement;
  const text = () => element().textContent ?? '';
  const cardButtons = () => Array.from(element().querySelectorAll<HTMLButtonElement>('.car-card'));

  async function settle() {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(async () => {
    cars = jasmine.createSpyObj<CarService>('CarService', ['searchAvailable']);
    rentals = jasmine.createSpyObj<RentalService>('RentalService', ['reserve', 'getActive']);
    rentals.getActive.and.returnValue(of([]));
    await TestBed.configureTestingModule({
      imports: [MainPageComponent],
      providers: [
        provideRouter([]),
        { provide: CarService, useValue: cars },
        { provide: RentalService, useValue: rentals }
      ]
    }).compileComponents();
    navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture = TestBed.createComponent(MainPageComponent);
    component = fixture.componentInstance;
    await settle();
  });

  it('lists current reservations and bookings', async () => {
    rentals.getActive.and.returnValue(of([rental({ id: 5 }), rental({ id: 6 })]));
    component.loadCurrentBookings();
    await settle();

    expect(element().querySelectorAll('app-rental-list a.rental-card').length).toBe(2);
  });

  it('shows an error with a retry button when the rentals cannot be loaded', async () => {
    rentals.getActive.and.returnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
    component.loadCurrentBookings();
    await settle();
    expect(element().querySelector('.rentals-section [role="alert"]')?.textContent).toContain('Could not reach the server');

    rentals.getActive.and.returnValue(of([rental({ id: 5 })]));
    element().querySelector<HTMLButtonElement>('.rentals-section button')!.click();
    await settle();

    expect(element().querySelector('.rentals-section [role="alert"]')).toBeNull();
    expect(element().querySelectorAll('a.rental-card').length).toBe(1);
  });

  it('shows no results before the first search', () => {
    expect(cars.searchAvailable).not.toHaveBeenCalled();
    expect(element().querySelector('app-car-results')).toBeNull();
  });

  it('lists the cars found for the searched period', async () => {
    cars.searchAvailable.and.returnValue(of(fleet));
    component.onSearch(criteria);
    await settle();

    expect(cardButtons().length).toBe(2);
    expect(text()).toContain('2 cars (Sedan) available');
  });

  it('shows an empty state when no car is available', async () => {
    cars.searchAvailable.and.returnValue(of([]));
    component.onSearch(criteria);
    await settle();

    expect(text()).toContain('No cars are available for this period');
  });

  it('shows a loading state, then the error when the search fails', async () => {
    const pending = new Subject<Car[]>();
    cars.searchAvailable.and.returnValue(pending);
    component.onSearch(criteria);
    await settle();
    expect(text()).toContain('Searching for available cars');

    pending.error(new HttpErrorResponse({ status: 0 }));
    await settle();
    expect(element().querySelector('[role="alert"]')?.textContent).toContain('Could not reach the server');
    expect(component.loading()).toBeFalse();
  });

  it('reserves the chosen car and opens its booking page', async () => {
    cars.searchAvailable.and.returnValue(of(fleet));
    rentals.reserve.and.returnValue(of(rental({ id: 42 })));
    component.onSearch(criteria);
    await settle();

    cardButtons()[0].click();
    await settle();

    expect(rentals.reserve).toHaveBeenCalledWith(fleet[0], criteria.period);
    expect(navigate).toHaveBeenCalledWith(['/booking', 42]);
  });

  it('prevents a second reservation while one is running and until the page is left', async () => {
    const pending = new Subject<ReturnType<typeof rental>>();
    cars.searchAvailable.and.returnValue(of(fleet));
    rentals.reserve.and.returnValue(pending);
    component.onSearch(criteria);
    await settle();

    cardButtons()[0].click();
    await settle();
    expect(cardButtons().every(b => b.disabled)).toBeTrue();
    component.onCarSelected(fleet[1]);
    expect(rentals.reserve).toHaveBeenCalledTimes(1);

    pending.next(rental({ id: 42 }));
    pending.complete();
    await settle();
    // Navigation is in flight; the cards must stay disabled so the car cannot be reserved twice.
    expect(cardButtons().every(b => b.disabled)).toBeTrue();
  });

  it('refreshes the list and explains when the car was taken meanwhile (409)', async () => {
    cars.searchAvailable.and.returnValues(of(fleet), of([fleet[1]]));
    rentals.reserve.and.returnValue(throwError(() => new HttpErrorResponse({ status: 409 })));
    component.onSearch(criteria);
    await settle();

    cardButtons()[0].click();
    await settle();

    expect(cars.searchAvailable).toHaveBeenCalledTimes(2);
    expect(cardButtons().length).toBe(1);
    expect(element().querySelector('[role="alert"]')?.textContent).toContain('CAR-1 was just taken');
    expect(navigate).not.toHaveBeenCalled();
    expect(cardButtons()[0].disabled).toBeFalse();
  });

  it('shows the server message when reserving fails for another reason', async () => {
    cars.searchAvailable.and.returnValue(of(fleet));
    rentals.reserve.and.returnValue(throwError(() =>
      new HttpErrorResponse({ status: 400, error: { detail: 'Pick-up must be in the future.' } })));
    component.onSearch(criteria);
    await settle();

    cardButtons()[0].click();
    await settle();

    expect(element().querySelector('[role="alert"]')?.textContent).toContain('Pick-up must be in the future.');
    expect(cars.searchAvailable).toHaveBeenCalledTimes(1);
  });
});
