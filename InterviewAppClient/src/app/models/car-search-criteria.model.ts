import { CarType } from './car-type.model';
import { RentalPeriod } from './rental-period.model';

/**
 * Model layer – CarSearchCriteria.
 *
 * What the user is looking for: a rental period and, optionally, a car type
 * (`null` means "any type").
 */
export class CarSearchCriteria {

  constructor(
    readonly period: RentalPeriod,
    readonly carType: CarType | null = null
  ) {}

  /**
   * Converts the criteria into query parameters for the backend search endpoint.
   * The `type` parameter is omitted when any car type is acceptable.
   */
  toQueryParams(): Record<string, string | number> {
    const params: Record<string, string | number> = {
      startDateTime: RentalPeriod.formatLocalDateTime(this.period.start),
      days: this.period.days
    };
    if (this.carType !== null) {
      params['type'] = this.carType;
    }
    return params;
  }
}
