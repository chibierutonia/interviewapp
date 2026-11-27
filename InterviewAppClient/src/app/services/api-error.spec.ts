import { HttpErrorResponse } from '@angular/common/http';
import { apiErrorMessage, isConflict } from './api-error';

describe('api-error', () => {

  describe('apiErrorMessage', () => {
    it('uses the problem-detail text of the backend', () => {
      const error = new HttpErrorResponse({ status: 409, error: { detail: 'Car already taken.' } });
      expect(apiErrorMessage(error, 'fallback')).toBe('Car already taken.');
    });

    it('explains an unreachable backend', () => {
      const error = new HttpErrorResponse({ status: 0 });
      expect(apiErrorMessage(error, 'fallback')).toContain('Could not reach the server');
    });

    it('falls back when there is no usable detail', () => {
      expect(apiErrorMessage(new HttpErrorResponse({ status: 500, error: null }), 'fallback')).toBe('fallback');
      expect(apiErrorMessage(new HttpErrorResponse({ status: 500, error: { detail: '' } }), 'fallback')).toBe('fallback');
      expect(apiErrorMessage(new Error('boom'), 'fallback')).toBe('fallback');
    });
  });

  describe('isConflict', () => {
    it('is true only for HTTP 409', () => {
      expect(isConflict(new HttpErrorResponse({ status: 409 }))).toBeTrue();
      expect(isConflict(new HttpErrorResponse({ status: 400 }))).toBeFalse();
      expect(isConflict(new HttpErrorResponse({ status: 0 }))).toBeFalse();
      expect(isConflict(new Error('409'))).toBeFalse();
    });
  });
});
