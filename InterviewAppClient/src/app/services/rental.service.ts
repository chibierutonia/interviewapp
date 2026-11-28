import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { BookingDetails } from '../models/booking-details.model';
import { Car } from '../models/car.model';
import { Rental, RentalDto } from '../models/rental.model';
import { RentalPeriod } from '../models/rental-period.model';
import { API_URL } from './api-config';

/**
 * Service layer – RentalService.
 *
 * Handles HTTP communication with the backend /api/rentals endpoints.
 *
 *  - getActive()           →  GET    /api/rentals
 *  - reserve(car, period)  →  POST   /api/rentals
 *  - getById(id)           →  GET    /api/rentals/{id}
 *  - book(id, details)     →  POST   /api/rentals/{id}/book
 *  - cancel(id)            →  POST   /api/rentals/{id}/cancel
 */
@Injectable({
  providedIn: 'root'
})
export class RentalService {

  /** Base URL for the backend rental API */
  private readonly apiUrl = `${API_URL}/rentals`;

  private readonly http = inject(HttpClient);

  /**
   * Places a 10-minute hold on the car for the period.
   * Fails with HTTP 409 if someone else took the car meanwhile.
   */
  reserve(car: Car, period: RentalPeriod): Observable<Rental> {
    const body = {
      carId: car.id,
      startDateTime: RentalPeriod.formatLocalDateTime(period.start),
      days: period.days
    };
    return this.http.post<RentalDto>(this.apiUrl, body).pipe(map(dto => Rental.fromDto(dto)));
  }

  /** Lists current reservations and bookings that have not ended yet, soonest first. */
  getActive(): Observable<Rental[]> {
    return this.http.get<RentalDto[]>(this.apiUrl).pipe(
      map(dtos => {
        const receivedAt = new Date();
        return dtos.map(dto => Rental.fromDto(dto, receivedAt));
      })
    );
  }

  /** Retrieves a reservation or booking. */
  getById(id: number): Observable<Rental> {
    return this.http.get<RentalDto>(`${this.apiUrl}/${id}`).pipe(map(dto => Rental.fromDto(dto)));
  }

  /**
   * Confirms a reservation with the customer's details.
   * Fails with HTTP 409 if the hold expired or it is already booked.
   */
  book(id: number, details: BookingDetails): Observable<Rental> {
    return this.http.post<RentalDto>(`${this.apiUrl}/${id}/book`, details.toRequestBody())
      .pipe(map(dto => Rental.fromDto(dto)));
  }

  /**
   * Cancels a reservation, or a booking before pick-up, so the car becomes
   * available again. Fails with HTTP 409 if it is already cancelled or the
   * booked rental has started.
   */
  cancel(id: number): Observable<Rental> {
    return this.http.post<RentalDto>(`${this.apiUrl}/${id}/cancel`, null).pipe(map(dto => Rental.fromDto(dto)));
  }
}
