import { HttpErrorResponse } from '@angular/common/http';

/** Turns an API error (RFC 9457 Problem Details) into one readable sentence. */
export function problemMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'The server is not reachable. Is the API running on port 8082?';
    }
    const body = error.error;
    if (body?.fieldErrors) {
      return Object.entries(body.fieldErrors as Record<string, string>).map(([f, m]) => `${f} ${m}`).join('; ');
    }
    if (body?.detail) {
      return body.detail;
    }
    if (error.status === 403) {
      return 'You do not have permission to do that.';
    }
  }
  return 'Something went wrong. Please try again.';
}
