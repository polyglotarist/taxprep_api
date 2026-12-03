import { Injectable, inject, signal } from '@angular/core';
import { AuthService } from './auth.service';
import { MessageApi } from './message-api';

/** Staff's count of unread client messages, shown in the side menu. Anyone who reads or replies refreshes it. */
@Injectable({ providedIn: 'root' })
export class UnreadMessages {
  private readonly api = inject(MessageApi);
  private readonly auth = inject(AuthService);

  readonly count = signal(0);

  refresh(): void {
    if (!this.auth.hasAnyRole('ADMIN', 'PREPARER', 'REVIEWER', 'FRONT_DESK')) {
      this.count.set(0);
      return;
    }
    this.api.inbox().subscribe({ next: (list) => this.count.set(list.reduce((n, i) => n + i.unread, 0)), error: () => undefined });
  }
}
