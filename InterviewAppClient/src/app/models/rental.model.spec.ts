import { rental } from '../testing/rental-fixtures';
import { PaymentType } from './payment-type.model';
import { RentalStatus } from './rental.model';

describe('Rental', () => {

  const received = new Date(2030, 0, 1, 12, 0, 0);

  it('computes the hold expiry from the server-reported seconds, not the clock', () => {
    const r = rental({ holdSecondsRemaining: 90 }, received);
    expect(r.holdExpiresAt).toEqual(new Date(received.getTime() + 90_000));
    expect(r.holdRemainingMs(new Date(received.getTime() + 30_000))).toBe(60_000);
  });

  it('reports a reservation as expired once the hold ran out', () => {
    const r = rental({ holdSecondsRemaining: 5 }, received);
    expect(r.isExpired(new Date(received.getTime() + 4_000))).toBeFalse();
    expect(r.isExpired(new Date(received.getTime() + 5_000))).toBeTrue();
    expect(r.holdRemainingMs(new Date(received.getTime() + 60_000))).toBe(0);
  });

  it('never reports a booking as expired', () => {
    const r = rental({ status: RentalStatus.BOOKED, holdSecondsRemaining: null }, received);
    expect(r.holdExpiresAt).toBeNull();
    expect(r.isExpired(new Date(2100, 0, 1))).toBeFalse();
  });

  it('allows cancelling a booking only before pick-up', () => {
    const booked = rental({
      status: RentalStatus.BOOKED, holdSecondsRemaining: null, cancellable: true,
      customer: { name: 'Ann', phone: '+48 123 456', email: 'ann@example.com' }, paymentType: PaymentType.SMILES
    });
    expect(booked.canCancelBooking(new Date(2030, 0, 10, 9, 59))).toBeTrue();
    expect(booked.canCancelBooking(new Date(2030, 0, 10, 10, 0))).toBeFalse();
  });

  it('does not allow cancelling a booking the server marked as not cancellable', () => {
    const booked = rental({ status: RentalStatus.BOOKED, holdSecondsRemaining: null, cancellable: false });
    expect(booked.canCancelBooking(new Date(2030, 0, 1))).toBeFalse();
  });

  it('maps the customer and trims their details', () => {
    const r = rental({ customer: { name: ' Ann ', phone: ' 123456 ', email: ' a@b.co ' } });
    expect(r.customer?.name).toBe('Ann');
    expect(r.customer?.phone).toBe('123456');
    expect(r.customer?.email).toBe('a@b.co');
  });
});
