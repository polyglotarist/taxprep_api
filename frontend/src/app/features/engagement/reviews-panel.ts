import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { ReviewRound } from '../../core/models';

@Component({
  selector: 'app-reviews-panel',
  imports: [DatePipe, MatIconModule],
  template: `
    @for (r of rounds(); track r.id) {
      <div class="round" [class]="'d-' + (r.decision ?? 'OPEN')" data-testid="review-round">
        <div class="head">
          <strong>Round {{ r.round }}</strong>
          <span class="badge">{{ r.decision === 'APPROVED' ? 'Approved' : r.decision === 'RETURNED' ? 'Sent back' : 'Waiting for review' }}</span>
        </div>
        <div class="muted small">Submitted by {{ r.submittedBy }} · {{ r.submittedAt | date: 'MMM d, y, h:mm a' }}</div>
        @if (r.decision) {
          <div class="muted small">Reviewed by {{ r.reviewedBy }} · {{ r.decidedAt | date: 'MMM d, y, h:mm a' }}</div>
        }
        @if (r.comments) { <p class="comments">{{ r.comments }}</p> }
      </div>
    } @empty {
      <p class="muted">Not submitted for review yet.</p>
    }
  `,
  styles: `
    .round { padding: 12px 16px; border-left: 4px solid var(--mat-sys-outline-variant); margin: 8px 0; background: var(--mat-sys-surface-container-low); border-radius: 4px; }
    .d-APPROVED { border-left-color: #2e7d32; }
    .d-RETURNED { border-left-color: var(--mat-sys-error); }
    .d-OPEN { border-left-color: var(--mat-sys-primary); }
    .head { display: flex; gap: 8px; align-items: center; }
    .badge { font: var(--mat-sys-label-small); padding: 1px 8px; border-radius: 10px; background: var(--mat-sys-surface-container-highest); }
    .small { font-size: 12px; }
    .comments { margin: 8px 0 0; white-space: pre-wrap; }
  `,
})
export class ReviewsPanel {
  readonly rounds = input.required<ReviewRound[]>();
}
