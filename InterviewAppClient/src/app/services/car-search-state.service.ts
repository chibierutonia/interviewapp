import { Injectable, signal } from '@angular/core';
import { CarSearchCriteria } from '../models/car-search-criteria.model';

/**
 * Service layer – CarSearchStateService.
 *
 * Remembers the last search across page navigation, so returning from the
 * booking page restores the search form and re-runs the search.
 */
@Injectable({
  providedIn: 'root'
})
export class CarSearchStateService {

  readonly lastCriteria = signal<CarSearchCriteria | null>(null);
}
