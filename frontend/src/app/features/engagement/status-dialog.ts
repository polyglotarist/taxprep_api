import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { EngagementStatus, STATUS_LABELS } from '../../core/models';

export interface StatusDialogData {
  from: EngagementStatus;
  to: EngagementStatus;
}

/** Confirms a status move and collects an optional note for the history. Closes with the note (or '' for none). */
@Component({
  selector: 'app-status-dialog',
  imports: [FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Move to "{{ labels[data.to] }}"?</h2>
    <mat-dialog-content>
      <p class="muted">From {{ labels[data.from] }}. The change is recorded in the history with your name.</p>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Note (optional)</mat-label>
        <textarea matInput [(ngModel)]="note" maxlength="500" rows="3" data-testid="status-note"></textarea>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button [mat-dialog-close]="note.trim()" data-testid="confirm-status">Move</button>
    </mat-dialog-actions>
  `,
  styles: `.full { width: 100%; }`,
})
export class StatusDialog {
  protected readonly data = inject<StatusDialogData>(MAT_DIALOG_DATA);
  protected readonly labels = STATUS_LABELS;
  protected note = '';
}
