/**
 * Model layer – RentalPeriod.
 *
 * A time span during which a car is rented: a start date/time plus a whole
 * number of days. The end is the same time of day, `days` days later.
 */
export class RentalPeriod {

  /** Shortest allowed rental, in days. */
  static readonly MIN_DAYS = 1;

  /** Longest allowed rental, in days. */
  static readonly MAX_DAYS = 30;

  readonly start: Date;
  readonly days: number;

  constructor(start: Date, days: number) {
    if (Number.isNaN(start.getTime())) {
      throw new Error('Rental start must be a valid date.');
    }
    if (!Number.isInteger(days) || days < RentalPeriod.MIN_DAYS || days > RentalPeriod.MAX_DAYS) {
      throw new Error(`Rental duration must be a whole number between ${RentalPeriod.MIN_DAYS} and ${RentalPeriod.MAX_DAYS} days.`);
    }
    this.start = new Date(start.getTime());
    this.days = days;
  }

  /**
   * End of the rental (exclusive). Calendar-day arithmetic is used so the
   * time of day is preserved across daylight-saving changes.
   */
  get end(): Date {
    const end = new Date(this.start.getTime());
    end.setDate(end.getDate() + this.days);
    return end;
  }

  /**
   * Parses the value of an `<input type="datetime-local">` ("yyyy-MM-ddTHH:mm")
   * as a local date/time.
   */
  static parseLocalDateTime(value: string): Date {
    // ECMAScript parses date-time strings without an offset as local time.
    return new Date(value);
  }

  /**
   * Formats a date as a local ISO date-time without offset ("yyyy-MM-ddTHH:mm"),
   * suitable for `<input type="datetime-local">` and for a Java `LocalDateTime`.
   */
  static formatLocalDateTime(date: Date): string {
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
      + `T${pad(date.getHours())}:${pad(date.getMinutes())}`;
  }
}
