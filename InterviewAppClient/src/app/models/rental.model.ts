import { Car, CarDto } from './car.model';
import { Customer } from './customer.model';
import { ExtraFeature } from './extra-feature.model';
import { PaymentType } from './payment-type.model';

/** Lifecycle state of a rental. Values match the Java backend enum. */
export enum RentalStatus {
  /** Temporary 10-minute hold while the customer fills in their details. */
  RESERVED = 'RESERVED',
  /** Confirmed rental. */
  BOOKED = 'BOOKED',
  /** Cancelled by the customer; the car is free again. */
  CANCELLED = 'CANCELLED'
}

/** Raw shape of a rental as returned by the backend API (JSON). */
export interface RentalDto {
  id: number;
  car: CarDto;
  startDateTime: string;
  endDateTime: string;
  days: number;
  status: RentalStatus;
  reservedUntil: string | null;
  holdSecondsRemaining: number | null;
  cancellable: boolean;
  cancelledAt: string | null;
  customer: { name: string; phone: string; email: string } | null;
  paymentType: PaymentType | null;
  extras: ExtraFeature[];
}

/**
 * Model layer – Rental.
 *
 * A reservation (hold), booking or cancelled rental of one car for a period.
 */
export class Rental {

  constructor(
    readonly id: number,
    readonly car: Car,
    readonly start: Date,
    readonly end: Date,
    readonly days: number,
    readonly status: RentalStatus,
    /**
     * When the hold expires, on this browser's clock. Computed from the
     * server-reported remaining seconds, so clock differences between the
     * browser and the server do not matter. `null` once booked.
     */
    readonly holdExpiresAt: Date | null,
    /**
     * Whether the server allowed cancelling when this was loaded
     * (reservations: always; bookings: until pick-up).
     */
    readonly cancellable: boolean,
    readonly cancelledAt: Date | null,
    readonly customer: Customer | null,
    readonly paymentType: PaymentType | null,
    readonly extras: readonly ExtraFeature[]
  ) {}

  /** Creates a Rental from the backend JSON representation. */
  static fromDto(dto: RentalDto, receivedAt: Date = new Date()): Rental {
    return new Rental(
      dto.id,
      Car.fromDto(dto.car),
      new Date(dto.startDateTime),   // local date-time (no offset) → parsed as local time
      new Date(dto.endDateTime),
      dto.days,
      dto.status,
      dto.holdSecondsRemaining === null ? null : new Date(receivedAt.getTime() + dto.holdSecondsRemaining * 1000),
      dto.cancellable,
      dto.cancelledAt === null ? null : new Date(dto.cancelledAt),
      dto.customer === null ? null : new Customer(dto.customer.name, dto.customer.phone, dto.customer.email),
      dto.paymentType,
      dto.extras
    );
  }

  get isReserved(): boolean {
    return this.status === RentalStatus.RESERVED;
  }

  get isBooked(): boolean {
    return this.status === RentalStatus.BOOKED;
  }

  get isCancelled(): boolean {
    return this.status === RentalStatus.CANCELLED;
  }

  /** Milliseconds left on the hold at the given time (0 when expired, booked or cancelled). */
  holdRemainingMs(now: Date): number {
    return this.holdExpiresAt === null ? 0 : Math.max(0, this.holdExpiresAt.getTime() - now.getTime());
  }

  /** Whether this is a reservation whose hold has run out. */
  isExpired(now: Date): boolean {
    return this.isReserved && this.holdRemainingMs(now) === 0;
  }

  /** Whether a booking can still be cancelled at the given time (only until pick-up). */
  canCancelBooking(now: Date): boolean {
    return this.isBooked && this.cancellable && now < this.start;
  }
}
