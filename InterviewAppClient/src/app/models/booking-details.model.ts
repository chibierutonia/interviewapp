import { Customer } from './customer.model';
import { ExtraFeature } from './extra-feature.model';
import { PaymentType } from './payment-type.model';

/** Request body for POST /api/rentals/{id}/book. */
export interface BookingRequestDto {
  name: string;
  phone: string;
  email: string;
  paymentType: PaymentType;
  extras: ExtraFeature[];
}

/**
 * Model layer – BookingDetails.
 *
 * What the customer provides to turn a reservation into a booking.
 */
export class BookingDetails {

  constructor(
    readonly customer: Customer,
    readonly paymentType: PaymentType,
    readonly extras: readonly ExtraFeature[] = []
  ) {}

  /** Converts the details into the backend request body. */
  toRequestBody(): BookingRequestDto {
    return {
      name: this.customer.name,
      phone: this.customer.phone,
      email: this.customer.email,
      paymentType: this.paymentType,
      extras: [...this.extras]
    };
  }
}
