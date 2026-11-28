import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { Car, CarDto } from '../models/car.model';
import { CarSearchCriteria } from '../models/car-search-criteria.model';
import { API_URL } from './api-config';

/**
 * Service layer – CarService.
 *
 * Handles HTTP communication with the backend /api/cars endpoints.
 *
 *  - searchAvailable(criteria)  →  GET /api/cars/available?startDateTime=…&days=…[&type=…]
 */
@Injectable({
  providedIn: 'root'
})
export class CarService {

  /** Base URL for the backend car API */
  private readonly apiUrl = `${API_URL}/cars`;

  private readonly http = inject(HttpClient);

  /**
   * Retrieves the cars that are free for the whole requested rental period.
   * @param criteria - rental period and optional car type
   * @returns Observable of the available cars
   */
  searchAvailable(criteria: CarSearchCriteria): Observable<Car[]> {
    return this.http
      .get<CarDto[]>(`${this.apiUrl}/available`, { params: criteria.toQueryParams() })
      .pipe(map(dtos => dtos.map(Car.fromDto)));
  }
}
