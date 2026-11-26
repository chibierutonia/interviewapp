import { CAR_TYPE_IMAGES, CAR_TYPE_LABELS, CarType } from './car-type.model';

/**
 * Raw shape of a car as returned by the backend API (JSON).
 */
export interface CarDto {
  id: number;
  type: CarType;
  licensePlate: string;
}

/**
 * Model layer – Car.
 *
 * A single physical car in the rental fleet.
 * Instances are immutable and created from API data via {@link Car.fromDto}.
 */
export class Car {

  constructor(
    readonly id: number,
    readonly type: CarType,
    readonly licensePlate: string
  ) {}

  /** Creates a Car from the backend JSON representation. */
  static fromDto(dto: CarDto): Car {
    return new Car(dto.id, dto.type, dto.licensePlate);
  }

  /** Human-readable name of this car's type (e.g. "Sedan"). */
  get typeLabel(): string {
    return CAR_TYPE_LABELS[this.type];
  }

  /** URL of the stock photo for this car's type. */
  get imageUrl(): string {
    return CAR_TYPE_IMAGES[this.type];
  }
}
