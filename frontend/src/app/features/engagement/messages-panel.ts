import { Component, computed, inject, input, signal } from '@angular/core';
import { AuthService } from '../../core/auth.service';
import { MessageApi } from '../../core/message-api';
import { UnreadMessages } from '../../core/unread-messages';
import { Message } from '../../core/models';
import { MessageThread } from '../../shared/message-thread';
import { Notify } from '../../shared/notify';

/** Loads the thread when shown (that is what marks the client's messages read). */
@Component({
  selector: 'app-messages-panel',
  imports: [MessageThread],
  template: `
    <app-message-thread [messages]="messages()" side="staff" [canWrite]="canWrite()" [sending]="sending()"
                        emptyHint="Messages you send appear in the client's portal." (send)="send($event)" />
  `,
})
export class MessagesPanel {
  private readonly api = inject(MessageApi);
  private readonly notify = inject(Notify);
  private readonly auth = inject(AuthService);
  private readonly unread = inject(UnreadMessages);

  readonly engagementId = input.required<number>();

  protected readonly messages = signal<Message[]>([]);
  protected readonly sending = signal(false);
  protected readonly canWrite = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER'));

  ngOnInit(): void {
    this.api.thread(this.engagementId()).subscribe({
      next: (list) => { this.messages.set(list); this.unread.refresh(); },
      error: (e) => this.notify.error(e),
    });
  }

  protected send(body: string): void {
    this.sending.set(true);
    this.api.send(this.engagementId(), body).subscribe({
      next: (m) => { this.messages.update((list) => [...list, m]); this.sending.set(false); this.unread.refresh(); },
      error: (e) => { this.sending.set(false); this.notify.error(e); },
    });
  }
}
