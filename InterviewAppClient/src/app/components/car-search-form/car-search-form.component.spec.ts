import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CarSearchCriteria } from '../../models/car-search-criteria.model';
import { CarType } from '../../models/car-type.model';
import { RentalPeriod } from '../../models/rental-period.model';
import { CarSearchFormComponent } from './car-search-form.component';

describe('CarSearchFormComponent', () => {

  let fixture: ComponentFixture<CarSearchFormComponent>;
  let component: CarSearchFormComponent;
  let emitted: CarSearchCriteria[];

  const future = (days: number, hour = 10) => {
    const date = new Date();
    date.setDate(date.getDate() + days);
    date.setHours(hour, 0, 0, 0);
    return date;
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [CarSearchFormComponent] }).compileComponents();
    fixture = TestBed.createComponent(CarSearchFormComponent);
    component = fixture.componentInstance;
    emitted = [];
    component.search.subscribe(criteria => emitted.push(criteria));
    fixture.detectChanges();
  });

  const element = () => fixture.nativeElement as HTMLElement;

  it('offers 1 to 30 days and all car types plus "Any"', () => {
    expect(component.durationOptions.length).toBe(30);
    const options = Array.from(element().querySelectorAll<HTMLOptionElement>('#carType option')).map(o => o.textContent?.trim());
    expect(options).toEqual(['Any', 'Sedan', 'SUV', 'Van']);
  });

  it('emits criteria for a valid form', () => {
    component.form.setValue({
      startDateTime: RentalPeriod.formatLocalDateTime(future(2)),
      durationDays: 3,
      carType: CarType.VAN
    });
    component.onSubmit();

    expect(emitted.length).toBe(1);
    expect(emitted[0].period.days).toBe(3);
    expect(emitted[0].carType).toBe(CarType.VAN);
  });

  it('does not emit and shows an error for a pick-up time in the past', () => {
    component.form.controls.startDateTime.setValue(RentalPeriod.formatLocalDateTime(future(-1)));
    component.onSubmit();
    fixture.detectChanges();

    expect(emitted).toEqual([]);
    const input = element().querySelector<HTMLInputElement>('#startDateTime')!;
    expect(element().textContent).toContain('The pick-up time cannot be in the past.');
    expect(input.getAttribute('aria-invalid')).toBe('true');
    expect(input.getAttribute('aria-describedby')).toBe('startDateTime-error');
    expect(document.activeElement).toBe(input);
  });

  it('does not emit and shows an error when the pick-up time is empty', () => {
    component.form.controls.startDateTime.setValue('');
    component.onSubmit();
    fixture.detectChanges();

    expect(emitted).toEqual([]);
    expect(element().textContent).toContain('Please choose a date and time.');
  });

  it('shows the return time implied by pick-up time and duration', () => {
    component.form.patchValue({ startDateTime: '2030-01-10T10:30', durationDays: 2 });
    fixture.detectChanges();

    expect(component.returnDateTime()).toEqual(new Date(2030, 0, 12, 10, 30));
    expect(element().textContent).toContain('Return: Sat 12 Jan 2030, 10:30');
  });

  it('hides the return time while the pick-up time is empty', () => {
    component.form.controls.startDateTime.setValue('');
    fixture.detectChanges();

    expect(component.returnDateTime()).toBeNull();
    expect(element().textContent).not.toContain('Return:');
  });

  it('disables Search while a search is running', () => {
    fixture.componentRef.setInput('searching', true);
    fixture.detectChanges();

    const button = element().querySelector<HTMLButtonElement>('.search-button')!;
    expect(button.disabled).toBeTrue();
    expect(button.textContent).toContain('Searching');
  });

  it('pre-fills the form from the initial criteria', () => {
    const fresh = TestBed.createComponent(CarSearchFormComponent);
    const criteria = new CarSearchCriteria(new RentalPeriod(future(5), 4), CarType.SUV);
    fresh.componentRef.setInput('initialCriteria', criteria);
    fresh.detectChanges();

    expect(fresh.componentInstance.form.getRawValue()).toEqual({
      startDateTime: RentalPeriod.formatLocalDateTime(criteria.period.start),
      durationDays: 4,
      carType: CarType.SUV
    });
  });
});
