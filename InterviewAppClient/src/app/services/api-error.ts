import { HttpErrorResponse } from '@angular/common/http';

/**
 * Extracts a user-facing message from a backend error response.
 * The backend returns RFC 9457 problem details with a `detail` field.
 */
export function apiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Could not reach the server. Is the backend running on http://localhost:8080?';
    }
    const detail = (error.error as { detail?: unknown } | null)?.detail;
    if (typeof detail === 'string' && detail.length > 0) {
      return detail;
    }
  }
  return fallback;
}
