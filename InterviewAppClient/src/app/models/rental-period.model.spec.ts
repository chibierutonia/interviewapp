import { RentalPeriod } from './rental-period.model';

describe('RentalPeriod', () => {

  const start = new Date(2030, 0, 10, 10, 30);

  it('accepts 1 to 30 days', () => {
    expect(new RentalPeriod(start, 1).days).toBe(1);
    expect(new RentalPeriod(start, 30).days).toBe(30);
  });

  it('rejects durations outside 1-30 days or non-integers', () => {
    for (const days of [0, -1, 31, 1.5, Number.NaN]) {
      expect(() => new RentalPeriod(start, days)).toThrowError(/between 1 and 30 days/);
    }
  });

  it('rejects an invalid start date', () => {
    expect(() => new RentalPeriod(new Date('nope'), 1)).toThrowError(/valid date/);
  });

  it('ends the same time of day, `days` later (exclusive end)', () => {
    const end = new RentalPeriod(start, 3).end;
    expect(end).toEqual(new Date(2030, 0, 13, 10, 30));
  });

  it('keeps the time of day across a month boundary', () => {
    const end = new RentalPeriod(new Date(2030, 0, 31, 23, 0), 1).end;
    expect(end).toEqual(new Date(2030, 1, 1, 23, 0));
  });

  it('does not expose its mutable start date', () => {
    const period = new RentalPeriod(start, 1);
    start.setFullYear(2040);
    expect(period.start.getFullYear()).toBe(2030);
    start.setFullYear(2030);
  });

  it('formats and parses local date-times without an offset', () => {
    const formatted = RentalPeriod.formatLocalDateTime(new Date(2030, 0, 5, 7, 4));
    expect(formatted).toBe('2030-01-05T07:04');
    expect(RentalPeriod.parseLocalDateTime(formatted)).toEqual(new Date(2030, 0, 5, 7, 4));
  });
});
