import { CurrencyPipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { DemoInfoService } from '../../core/demo-info';
import { PortalInvoice, TestCard } from '../../core/models';
import { PortalApi } from '../../core/portal-api';
import { Notify } from '../../shared/notify';

/** Pays the balance of one invoice with a pretend card. There is no field for a real card number on purpose. */
@Component({
  selector: 'app-pay-box',
  imports: [CurrencyPipe, FormsModule, MatButtonModule, MatFormFieldModule, MatSelectModule],
  template: `
    @if (info.info()?.testPayments) {
      <div class="pay" data-testid="pay-box">
        <p class="note">Test payment: pick a pretend card. No money moves.</p>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Card</mat-label>
          <mat-select [(ngModel)]="card" data-testid="pay-card">
            <mat-option value="VISA_4242">Test Visa ending 4242</mat-option>
            <mat-option value="VISA_0002">Test Visa ending 0002 (gets declined)</mat-option>
          </mat-select>
        </mat-form-field>
        <button mat-flat-button [disabled]="busy()" (click)="pay()" data-testid="pay">Pay {{ invoice().balance | currency }}</button>
      </div>
    } @else {
      <p class="muted">Pay at the office by card, cash or check, or call us. Online payment is not available.</p>
    }
  `,
  styles: `
    .pay { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; padding: 12px 16px; border-radius: 12px; background: var(--mat-sys-primary-container); }
    .note { flex-basis: 100%; margin: 0; font-size: 13px; }
    mat-form-field { flex: 1; min-width: 220px; }
  `,
})
export class PayBox {
  private readonly api = inject(PortalApi);
  private readonly notify = inject(Notify);
  protected readonly info = inject(DemoInfoService);

  readonly invoice = input.required<PortalInvoice>();
  readonly paid = output<void>();
  protected readonly busy = signal(false);
  protected card: TestCard = 'VISA_4242';

  protected pay(): void {
    this.busy.set(true);
    this.api.pay(this.invoice().id, this.card).subscribe({
      next: () => { this.busy.set(false); this.notify.ok('Paid. Thank you!'); this.paid.emit(); },
      error: (e) => { this.busy.set(false); this.notify.error(e); },
    });
  }
}
