import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';
import { CatalogApi } from '../../core/catalog-api';
import { EstimateApi } from '../../core/estimate-api';
import { Estimate, staffLabel } from '../../core/models';
import { problemMessage } from '../../core/problem';

/** Answers a request with a price, or turns it down with a reason. Closes with the updated request. */
@Component({
  selector: 'app-quote-dialog',
  imports: [CurrencyPipe, ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Price for {{ data.clientName }}</h2>
    <mat-dialog-content>
      <p class="muted">{{ data.taxYear }} {{ data.serviceName }}, starting price {{ data.baseFee | currency }}. The client sees your answer in the portal and has 30 days to accept.</p>
      @if (data.details) { <p class="asked">{{ data.details }}</p> }
      <div class="col" [formGroup]="form">
        <mat-form-field appearance="outline">
          <mat-label>Price</mat-label>
          <span matTextPrefix>$&nbsp;</span>
          <input matInput type="number" min="1" step="5" formControlName="fee" data-testid="quote-fee" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Preparer</mat-label>
          <mat-select formControlName="preparerId" data-testid="quote-preparer">
            <mat-option [value]="null">Decide later</mat-option>
            @for (p of preparers(); track p.id) { <mat-option [value]="p.id">{{ label(p) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Message to the client</mat-label>
          <textarea matInput rows="3" maxlength="800" formControlName="message" data-testid="quote-message"></textarea>
          <mat-hint>What the price includes, or why you can't take this on</mat-hint>
        </mat-form-field>
      </div>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button [disabled]="!text() || busy()" (click)="run(api.close(data.id, text()))" data-testid="quote-close">Turn down</button>
      <span class="spacer"></span>
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button [disabled]="form.invalid || busy()" (click)="send()"
              data-testid="quote-send">Send price</button>
    </mat-dialog-actions>
  `,
  styles: `
    .col { display: flex; flex-direction: column; gap: 8px; }
    .asked { white-space: pre-line; padding: 10px 14px; border-radius: 8px; background: var(--mat-sys-surface-container); }
    .error { color: var(--mat-sys-error); }
  `,
})
export class QuoteDialog {
  protected readonly api = inject(EstimateApi);
  private readonly ref = inject(MatDialogRef<QuoteDialog, Estimate>);
  protected readonly data = inject<Estimate>(MAT_DIALOG_DATA);
  protected readonly preparers = toSignal(inject(CatalogApi).preparers(), { initialValue: [] });
  protected readonly label = staffLabel;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = new FormGroup({
    fee: new FormControl<number | null>(this.data.quotedFee ?? this.data.baseFee, [Validators.required, Validators.min(0.01)]),
    preparerId: new FormControl<number | null>(this.data.preparerId),
    message: new FormControl(this.data.reply ?? '', { nonNullable: true }),
  });

  protected text(): string {
    return this.form.controls.message.value.trim();
  }

  protected send(): void {
    const { fee, preparerId } = this.form.getRawValue();
    this.run(this.api.quote(this.data.id, fee!, preparerId, this.text() || null));
  }

  protected run(call: Observable<Estimate>): void {
    this.busy.set(true);
    this.error.set(null);
    call.subscribe({ next: (updated) => this.ref.close(updated), error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); } });
  }
}
