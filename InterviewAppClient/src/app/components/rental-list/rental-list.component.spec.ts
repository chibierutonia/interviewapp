import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PaymentType } from '../../models/payment-type.model';
import { Rental, RentalStatus } from '../../models/rental.model';
import { rental } from '../../testing/rental-fixtures';
import { RentalListComponent } from './rental-list.component';

describe('RentalListComponent', () => {

  let fixture: ComponentFixture<RentalListComponent>;
  const element = () => fixture.nativeElement as HTMLElement;

  function render(rentals: Rental[]) {
    fixture = TestBed.createComponent(RentalListComponent);
    fixture.componentRef.setInput('rentals', rentals);
    fixture.detectChanges();
  }

  beforeEach(() => TestBed.configureTestingModule({
    imports: [RentalListComponent],
    providers: [provideRouter([])]
  }));

  it('explains when nothing is reserved or booked', () => {
    render([]);

    expect(element().textContent).toContain('No cars are reserved or booked right now.');
    expect(element().querySelector('a')).toBeNull();
  });

  it('links each rental to its booking page and tells reservations from bookings', () => {
    render([
      rental({ id: 5 }),
      rental({
        id: 6, status: RentalStatus.BOOKED, holdSecondsRemaining: null, paymentType: PaymentType.SMILES,
        customer: { name: 'Ann Smith', phone: '123456', email: 'ann@example.com' }
      })
    ]);

    const cards = Array.from(element().querySelectorAll<HTMLAnchorElement>('a.rental-card'));
    expect(cards.map(c => c.getAttribute('href'))).toEqual(['/booking/5', '/booking/6']);
    expect(cards[0].textContent).toContain('Reserved');
    expect(cards[0].textContent).toContain('Complete');
    expect(cards[1].textContent).toContain('Booked');
    expect(cards[1].textContent).toContain('Ann Smith');
    expect(cards[1].textContent).toContain('Manage');
  });
});
