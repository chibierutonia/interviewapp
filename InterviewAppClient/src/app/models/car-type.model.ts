/**
 * Model layer – CarType.
 *
 * The categories of cars offered by the rental company.
 * Enum values match the Java backend enum constant names so they can be
 * sent/received over the API without any mapping.
 */
export enum CarType {
  SEDAN = 'SEDAN',
  SUV = 'SUV',
  VAN = 'VAN'
}

/** Human-readable labels for each car type. */
export const CAR_TYPE_LABELS: Readonly<Record<CarType, string>> = {
  [CarType.SEDAN]: 'Sedan',
  [CarType.SUV]: 'SUV',
  [CarType.VAN]: 'Van'
};

/**
 * Stock photo of each car type (served from `public/images/cars`, see CREDITS.md there).
 * Relative to the app's base href, so it also works when deployed under a sub-path.
 */
export const CAR_TYPE_IMAGES: Readonly<Record<CarType, string>> = {
  [CarType.SEDAN]: 'images/cars/sedan.jpg',
  [CarType.SUV]: 'images/cars/suv.jpg',
  [CarType.VAN]: 'images/cars/van.jpg'
};

/** All car types, in display order. */
export const ALL_CAR_TYPES: readonly CarType[] = Object.values(CarType);
