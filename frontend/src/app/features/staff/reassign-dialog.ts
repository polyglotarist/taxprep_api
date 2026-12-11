import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { Staff, staffLabel } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { StaffApi } from '../../core/staff-api';

export interface ReassignData {
  from: Staff;
  preparers: Staff[];
}

/** Move all of one preparer's open returns to another. Closes with how many moved. */
@Component({
  selector: 'app-reassign-dialog',
  imports: [FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Reassign {{ data.from.fullName ?? data.from.email }}'s work</h2>
    <mat-dialog-content>
      <p class="muted">All {{ data.from.openEngagements }} open engagement(s) move to the preparer you pick.</p>
      <mat-form-field appearance="outline" class="full">
        <mat-label>New preparer</mat-label>
        <mat-select [(ngModel)]="target" data-testid="reassign-to">
          @for (p of targets; track p.id) { <mat-option [value]="p.id">{{ label(p) }}</mat-option> }
        </mat-select>
      </mat-form-field>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button [disabled]="!target || busy()" (click)="save()" data-testid="confirm-reassign">Reassign</button>
    </mat-dialog-actions>
  `,
  styles: `.full { width: 100%; min-width: min(380px, 75vw); } .error { color: var(--mat-sys-error); }`,
})
export class ReassignDialog {
  private readonly api = inject(StaffApi);
  private readonly ref = inject(MatDialogRef<ReassignDialog, number>);
  protected readonly data = inject<ReassignData>(MAT_DIALOG_DATA);
  protected readonly targets = this.data.preparers.filter((p) => p.id !== this.data.from.id && p.enabled);
  protected readonly label = staffLabel;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected target: number | null = null;

  protected save(): void {
    this.busy.set(true);
    this.api.reassignAll(this.data.from.id, this.target!).subscribe({
      next: (r) => this.ref.close(r.moved),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
