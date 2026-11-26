import { Routes } from '@angular/router';
import { MainPageComponent } from './components/main-page/main-page.component';
import { BookingPageComponent } from './components/booking-page/booking-page.component';

/**
 * Application routes.
 *
 * /                    → MainPageComponent    (home – car search)
 * /booking/:rentalId   → BookingPageComponent (complete, view or cancel a booking)
 */
export const routes: Routes = [
  {
    path: '',
    component: MainPageComponent,
    title: 'Car Rental – InterviewApp'
  },
  {
    path: 'booking/:rentalId',
    component: BookingPageComponent,
    title: 'Booking – InterviewApp'
  },
  {
    path: '**',
    redirectTo: ''
  }
];
