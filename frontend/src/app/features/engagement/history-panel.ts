import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { StatusChange } from '../../core/models';
import { StatusChip } from '../../shared/status-chip';

@Component({
  selector: 'app-history-panel',
  imports: [DatePipe, MatIconModule, StatusChip],
  template: `
    <ol class="timeline">
      @for (h of history(); track $index) {
        <li>
          <div class="when muted">{{ h.changedAt | date: 'MMM d, y, h:mm a' }}</div>
          <div class="what">
            @if (h.fromStatus) { <app-status-chip [status]="h.fromStatus" /> <mat-icon inline>arrow_forward</mat-icon> }
            <app-status-chip [status]="h.toStatus" />
            <span class="who muted">by {{ h.changedBy }}</span>
          </div>
          @if (h.note) { <div class="note">{{ h.note }}</div> }
        </li>
      }
    </ol>
  `,
  styles: `
    .timeline { list-style: none; padding: 0; margin: 0; }
    li { padding: 10px 0 10px 16px; border-left: 2px solid var(--mat-sys-outline-variant); position: relative; }
    li::before { content: ''; position: absolute; left: -6px; top: 16px; width: 10px; height: 10px; border-radius: 50%; background: var(--mat-sys-primary); }
    .when { font-size: 12px; }
    .what { display: flex; align-items: center; gap: 6px; margin-top: 2px; }
    .who { font-size: 12px; }
    .note { margin-top: 4px; font-style: italic; }
  `,
})
export class HistoryPanel {
  readonly history = input.required<StatusChange[]>();
}
