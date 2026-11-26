/**
 * Model layer – PaymentType.
 *
 * The currencies the rental company accepts. Values match the Java backend enum.
 */
export enum PaymentType {
  SMILES = 'SMILES',
  MONOPOLY_MONEY = 'MONOPOLY_MONEY'
}

/** Human-readable labels for each payment type. */
export const PAYMENT_TYPE_LABELS: Readonly<Record<PaymentType, string>> = {
  [PaymentType.SMILES]: 'Smiles',
  [PaymentType.MONOPOLY_MONEY]: 'Monopoly money'
};

/** All payment types, in display order. */
export const ALL_PAYMENT_TYPES: readonly PaymentType[] = Object.values(PaymentType);
