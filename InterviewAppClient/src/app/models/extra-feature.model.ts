/**
 * Model layer – ExtraFeature.
 *
 * Optional extras a customer can add to a booking. Values match the Java backend enum.
 */
export enum ExtraFeature {
  WASH_AFTER_USE = 'WASH_AFTER_USE',
  CHRISTMAS_LIGHTS = 'CHRISTMAS_LIGHTS'
}

/** Human-readable labels for each extra. */
export const EXTRA_FEATURE_LABELS: Readonly<Record<ExtraFeature, string>> = {
  [ExtraFeature.WASH_AFTER_USE]: 'Wash after use',
  [ExtraFeature.CHRISTMAS_LIGHTS]: 'Christmas lights'
};

/** All extras, in display order. */
export const ALL_EXTRA_FEATURES: readonly ExtraFeature[] = Object.values(ExtraFeature);
