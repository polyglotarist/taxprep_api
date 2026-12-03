import { DatePipe } from '@angular/common';
import { Component, ElementRef, effect, input, output, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Message } from '../core/models';

/**
 * A conversation shown as chat bubbles. `mine` says whose messages go on the right:
 * the firm's for staff, the client's in the portal. Emits the text to send.
 */
@Component({
  selector: 'app-message-thread',
  imports: [DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatIconModule],
  template: `
    <div class="thread" #scroller>
      @for (m of messages(); track m.id) {
        <div class="bubble" [class.mine]="isMine(m)" data-testid="message">
          <div class="who">{{ m.senderName }} · {{ m.sentAt | date: 'MMM d, h:mm a' }}</div>
          <div class="body">{{ m.body }}</div>
        </div>
      } @empty {
        <p class="muted empty">No messages yet. {{ emptyHint() }}</p>
      }
    </div>
    @if (canWrite()) {
      <form class="compose" (ngSubmit)="submit()">
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="grow">
          <mat-label>Write a message</mat-label>
          <textarea matInput rows="2" maxlength="4000" [(ngModel)]="draft" name="draft" data-testid="message-input"
                    (keydown.control.enter)="submit()" (keydown.meta.enter)="submit()"></textarea>
        </mat-form-field>
        <button mat-flat-button type="submit" [disabled]="!draft.trim() || sending()" data-testid="send-message">
          <mat-icon>send</mat-icon>Send
        </button>
      </form>
    }
  `,
  styles: `
    .thread { display: flex; flex-direction: column; gap: 8px; max-height: 420px; overflow-y: auto; padding: 8px 2px; }
    .bubble { max-width: 72%; padding: 8px 12px; border-radius: 14px; background: var(--mat-sys-surface-container-high); align-self: flex-start; }
    .bubble.mine { align-self: flex-end; background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .who { font-size: 11px; opacity: 0.75; margin-bottom: 2px; }
    .body { white-space: pre-wrap; }
    .empty { text-align: center; padding: 16px; }
    .compose { display: flex; gap: 8px; align-items: center; margin-top: 8px; }
    .grow { flex: 1; }
  `,
})
export class MessageThread {
  readonly messages = input.required<Message[]>();
  /** 'staff' or 'client': whose messages are shown as mine. */
  readonly side = input.required<'staff' | 'client'>();
  readonly canWrite = input(true);
  readonly sending = input(false);
  readonly emptyHint = input('');
  readonly send = output<string>();

  private readonly scroller = viewChild<ElementRef<HTMLElement>>('scroller');
  protected draft = '';

  constructor() {
    // Keep the newest message in view
    effect(() => {
      this.messages();
      const el = this.scroller()?.nativeElement;
      if (el) queueMicrotask(() => (el.scrollTop = el.scrollHeight));
    });
  }

  protected isMine(m: Message): boolean {
    return this.side() === 'client' ? m.fromClient : !m.fromClient;
  }

  protected submit(): void {
    const text = this.draft.trim();
    if (!text || this.sending()) return;
    this.send.emit(text);
    this.draft = '';
  }
}
