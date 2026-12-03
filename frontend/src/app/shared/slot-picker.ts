import { Component, input, model } from '@angular/core';
import { firmTime, FIRM_ZONE_LABEL } from '../core/firm-time';

/** Free start times as buttons; the chosen one is two-way bound. Taken times never appear. */
@Component({
  selector: 'app-slot-picker',
  template: `
    @if (loading()) {
      <p class="muted small">Looking for free times…</p>
    } @else if (slots().length) {
      <div class="slots" role="listbox" aria-label="Free times">
        @for (s of slots(); track s) {
          <button type="button" class="slot" [class.chosen]="s === chosen()" (click)="chosen.set(s)" data-testid="slot">
            {{ time(s) }}
          </button>
        }
      </div>
      <p class="muted small">Times are {{ zone }}.</p>
    } @else {
      <p class="muted small">No free times that day. Try another day.</p>
    }
  `,
  styles: `
    .slots { display: flex; flex-wrap: wrap; gap: 6px; }
    .slot { border: 1px solid var(--mat-sys-outline); background: transparent; border-radius: 16px; padding: 6px 12px;
            cursor: pointer; font: var(--mat-sys-label-large); color: var(--mat-sys-on-surface); }
    .slot:hover { background: var(--mat-sys-surface-container-high); }
    .slot.chosen { background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); border-color: var(--mat-sys-primary); }
    .small { font-size: 12px; }
  `,
})
export class SlotPicker {
  readonly slots = input.required<string[]>();
  readonly loading = input(false);
  readonly chosen = model<string | null>(null);
  protected readonly time = firmTime;
  protected readonly zone = FIRM_ZONE_LABEL;
}
