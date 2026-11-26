import { Component, computed, input, output } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Car } from '../../models/car.model';
import { CAR_TYPE_LABELS } from '../../models/car-type.model';
import { CarSearchCriteria } from '../../models/car-search-criteria.model';

/**
 * Component layer – CarResultsComponent.
 *
 * Displays the cars available for a given search; clicking a car emits
 * {@link carSelected} so the parent can reserve it.
 */
@Component({
  selector: 'app-car-results',
  standalone: true,
  imports: [DatePipe],
  templateUrl: './car-results.component.html',
  styleUrl: './car-results.component.scss'
})
export class CarResultsComponent {

  /** The criteria the results were found for. */
  readonly criteria = input.required<CarSearchCriteria>();

  /** The available cars. */
  readonly cars = input.required<Car[]>();

  /** ID of the car currently being reserved (disables all cards), or null. */
  readonly reservingCarId = input<number | null>(null);

  /** Emitted when the customer clicks a car. */
  readonly carSelected = output<Car>();

  /** "any type" or the label of the requested car type. */
  readonly typeFilterLabel = computed(() => {
    const type = this.criteria().carType;
    return type === null ? 'any type' : CAR_TYPE_LABELS[type];
  });
}
