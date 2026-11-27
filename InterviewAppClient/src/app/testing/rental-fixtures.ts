import { CarType } from '../models/car-type.model';
import { Car } from '../models/car.model';
import { Rental, RentalDto, RentalStatus } from '../models/rental.model';

/** Test helper: a backend rental DTO (RESERVED, 10 minutes on the hold) with optional overrides. */
export function rentalDto(overrides: Partial<RentalDto> = {}): RentalDto {
  return {
    id: 7,
    car: { id: 1, type: CarType.SEDAN, licensePlate: 'SED-001' },
    startDateTime: '2030-01-10T10:00:00',
    endDateTime: '2030-01-12T10:00:00',
    days: 2,
    status: RentalStatus.RESERVED,
    reservedUntil: null,
    holdSecondsRemaining: 600,
    cancellable: true,
    cancelledAt: null,
    customer: null,
    paymentType: null,
    extras: [],
    ...overrides
  };
}

/** Test helper: a Rental model built from {@link rentalDto}. */
export function rental(overrides: Partial<RentalDto> = {}, receivedAt = new Date()): Rental {
  return Rental.fromDto(rentalDto(overrides), receivedAt);
}

/** Test helper: a car of the given type. */
export function car(id: number, type: CarType = CarType.SEDAN, licensePlate = `CAR-${id}`): Car {
  return new Car(id, type, licensePlate);
}
