import { HttpErrorResponse } from '@angular/common/http';
import { API_BASE_URL } from './api-config';

/**
 * Extracts a user-facing message from a backend error response.
 * The backend returns RFC 9457 problem details with a `detail` field.
 */
export function apiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return `Could not reach the server. Is the backend running on ${API_BASE_URL}?`;
    }
    const detail = (error.error as { detail?: unknown } | null)?.detail;
    if (typeof detail === 'string' && detail.length > 0) {
      return detail;
    }
  }
  return fallback;
}

/**
 * Whether the backend rejected the request with 409 Conflict, i.e. the rental's
 * state changed meanwhile (car taken, hold expired, already booked or cancelled).
 */
export function isConflict(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 409;
}
