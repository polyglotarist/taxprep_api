import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { problemMessage } from '../core/problem';

/** One place for success and error toasts. */
@Injectable({ providedIn: 'root' })
export class Notify {
  private readonly snack = inject(MatSnackBar);

  ok(message: string): void {
    this.snack.open(message, undefined, { duration: 2500 });
  }

  error(error: unknown): void {
    this.snack.open(problemMessage(error), 'Close', { duration: 8000, panelClass: 'snack-error' });
  }
}
