import { Component, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Rental } from '../../models/rental.model';

/**
 * Component layer – RentalListComponent.
 *
 * Lists current reservations and bookings. Each entry links to the rental's
 * booking page, where it can be completed, viewed or cancelled.
 */
@Component({
  selector: 'app-rental-list',
  standalone: true,
  imports: [DatePipe, RouterLink],
  templateUrl: './rental-list.component.html',
  styleUrl: './rental-list.component.scss'
})
export class RentalListComponent {

  /** Active reservations and bookings, soonest first. */
  readonly rentals = input.required<Rental[]>();
}
