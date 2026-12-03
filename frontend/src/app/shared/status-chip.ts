import { Component, computed, input } from '@angular/core';
import { EngagementStatus, STATUS_LABELS } from '../core/models';

/** Colored pill for an engagement status. */
@Component({
  selector: 'app-status-chip',
  template: `<span class="chip" [class]="tone()">{{ label() }}</span>`,
  styles: `
    .chip { display: inline-block; padding: 2px 10px; border-radius: 12px; font: var(--mat-sys-label-medium); white-space: nowrap; }
    .neutral { background: var(--mat-sys-surface-container-highest); color: var(--mat-sys-on-surface); }
    .active { background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .waiting { background: #fff3cd; color: #6b4e00; }
    .done { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .bad { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
  `,
})
export class StatusChip {
  readonly status = input.required<EngagementStatus>();
  protected readonly label = computed(() => STATUS_LABELS[this.status()]);
  protected readonly tone = computed(() => {
    switch (this.status()) {
      case 'AWAITING_DOCS': case 'LETTER_SENT': return 'chip waiting';
      case 'IN_PREP': case 'IN_REVIEW': case 'READY_TO_FILE': case 'SIGNED': return 'chip active';
      case 'FILED': case 'ACCEPTED': return 'chip done';
      case 'REJECTED': case 'CANCELED': return 'chip bad';
      default: return 'chip neutral';
    }
  });
}
