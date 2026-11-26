/**
 * Model layer – Customer.
 *
 * Contact details of the customer making a booking.
 */
export class Customer {

  /** Same rule as the backend: 6–20 digits, spaces, dashes or parentheses, optional leading "+". */
  static readonly PHONE_PATTERN = /^\+?[0-9 ()-]{6,20}$/;
  static readonly NAME_MAX_LENGTH = 100;
  static readonly EMAIL_MAX_LENGTH = 254;

  readonly name: string;
  readonly phone: string;
  readonly email: string;

  constructor(name: string, phone: string, email: string) {
    this.name = name.trim();
    this.phone = phone.trim();
    this.email = email.trim();
  }
}
