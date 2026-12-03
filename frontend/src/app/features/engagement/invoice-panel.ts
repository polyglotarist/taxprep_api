import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, inject, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Observable } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { InvoiceApi } from '../../core/invoice-api';
import { Invoice, LineType, PaymentMethod } from '../../core/models';
import { Notify } from '../../shared/notify';

@Component({
  selector: 'app-invoice-panel',
  imports: [CurrencyPipe, DatePipe, FormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatTooltipModule],
  template: `
    @if (invoice(); as inv) {
      <div class="head">
        <div>
          <div class="number">{{ inv.invoiceNumber }}</div>
          <div class="muted small">
            @if (inv.issuedOn) { Issued {{ inv.issuedOn | date }} · due {{ inv.dueOn | date }} } @else { Not issued yet }
          </div>
        </div>
        <span class="badge" [class]="'b-' + inv.status" [class.overdue]="inv.overdue">{{ inv.overdue ? 'OVERDUE' : inv.status }}</span>
        <span class="spacer"></span>
        @if (inv.status === 'DRAFT' && canBill()) {
          <button mat-flat-button (click)="run(api.issue(inv.id), 'Invoice issued')" data-testid="issue">Issue invoice</button>
        }
        @if ((inv.status === 'DRAFT' || inv.status === 'ISSUED') && !inv.payments.length && isAdmin()) {
          <button mat-button (click)="run(api.void(inv.id), 'Invoice voided')" data-testid="void">Void</button>
        }
      </div>

      <table class="lines">
        <thead><tr><th>Description</th><th class="num">Qty</th><th class="num">Price</th><th class="num">Amount</th><th></th></tr></thead>
        <tbody>
          @for (l of inv.lines; track l.id) {
            <tr data-testid="invoice-line">
              <td>{{ l.description }}</td>
              <td class="num">{{ l.quantity }}</td>
              <td class="num">{{ l.unitPrice | currency }}</td>
              <td class="num" [class.discount]="l.lineType === 'DISCOUNT'">{{ l.amount | currency }}</td>
              <td class="x">
                @if (inv.status === 'DRAFT' && l.lineType !== 'SERVICE_FEE' && canEditLines()) {
                  <button mat-icon-button (click)="run(api.removeLine(inv.id, l.id), 'Line removed')" matTooltip="Remove"><mat-icon>close</mat-icon></button>
                }
              </td>
            </tr>
          }
        </tbody>
        <tfoot>
          @if (inv.discountTotal > 0) {
            <tr><td colspan="3">Subtotal</td><td class="num">{{ inv.subtotal | currency }}</td><td></td></tr>
            <tr><td colspan="3">Discounts</td><td class="num discount">-{{ inv.discountTotal | currency }}</td><td></td></tr>
          }
          <tr class="total"><td colspan="3">Total</td><td class="num">{{ inv.total | currency }}</td><td></td></tr>
          @for (p of inv.payments; track p.id) {
            <tr class="muted"><td colspan="3">Paid {{ p.receivedOn | date }} · {{ p.method }}{{ p.reference ? ' ' + p.reference : '' }}</td>
              <td class="num">-{{ p.amount | currency }}</td><td></td></tr>
          }
          <tr class="total"><td colspan="3">Balance due</td><td class="num" data-testid="balance">{{ inv.balance | currency }}</td><td></td></tr>
        </tfoot>
      </table>

      @if (inv.status === 'DRAFT' && canEditLines()) {
        <form class="row" (ngSubmit)="addLine(inv)">
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="type">
            <mat-label>Line</mat-label>
            <mat-select [(ngModel)]="lineType" name="lineType">
              <mat-option value="EXTRA">Extra charge</mat-option>
              <mat-option value="DISCOUNT">Discount</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="grow">
            <mat-label>Description</mat-label>
            <input matInput [(ngModel)]="lineDescription" name="description" maxlength="200" data-testid="line-description" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="amount">
            <mat-label>Amount</mat-label>
            <input matInput type="number" min="0" step="0.01" [(ngModel)]="lineAmount" name="amount" data-testid="line-amount" />
          </mat-form-field>
          <button mat-stroked-button type="submit" [disabled]="!lineDescription.trim() || !(lineAmount! >= 0)">Add line</button>
        </form>
      }

      @if (inv.status === 'ISSUED' && canBill()) {
        <form class="row" (ngSubmit)="pay(inv)">
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="amount">
            <mat-label>Payment</mat-label>
            <input matInput type="number" min="0.01" step="0.01" [max]="inv.balance" [(ngModel)]="payAmount" name="payAmount" data-testid="pay-amount" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="type">
            <mat-label>Method</mat-label>
            <mat-select [(ngModel)]="payMethod" name="payMethod">
              <mat-option value="CARD">Card</mat-option>
              <mat-option value="CASH">Cash</mat-option>
              <mat-option value="CHECK">Check</mat-option>
              <mat-option value="ACH">Bank transfer</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="grow">
            <mat-label>{{ payMethod === 'CARD' ? 'Card last 4 digits' : payMethod === 'CHECK' ? 'Check number' : 'Reference' }}</mat-label>
            <input matInput [(ngModel)]="payReference" name="payReference" [maxlength]="payMethod === 'CARD' ? 4 : 30" />
          </mat-form-field>
          <button mat-flat-button type="submit" [disabled]="!(payAmount! > 0)" data-testid="record-payment">Record payment</button>
        </form>
        <p class="muted small">Payments are recorded here after they are received. TaxPrep never charges a card.</p>
      }
    } @else {
      <div class="none">
        <p class="muted">No invoice yet. It starts with the quoted fee of {{ quotedFee() | currency }}.</p>
        @if (canBill() && open()) {
          <button mat-flat-button (click)="run(api.create(engagementId()), 'Invoice created')" data-testid="create-invoice">Create invoice</button>
        }
      </div>
    }
  `,
  styles: `
    .head { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
    .number { font: var(--mat-sys-title-medium); }
    .small { font-size: 12px; }
    .badge { font: var(--mat-sys-label-small); padding: 2px 8px; border-radius: 10px; background: var(--mat-sys-surface-container-highest); }
    .b-PAID { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .b-ISSUED { background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .overdue { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .lines { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
    th { text-align: left; font: var(--mat-sys-label-medium); color: var(--mat-sys-on-surface-variant); padding: 6px 4px; border-bottom: 1px solid var(--mat-sys-outline-variant); }
    td { padding: 6px 4px; }
    .num { text-align: right; white-space: nowrap; }
    .x { width: 40px; }
    .discount { color: #2e7d32; }
    .total td { font-weight: 600; border-top: 1px solid var(--mat-sys-outline-variant); }
    .row { display: flex; gap: 8px; align-items: center; margin-top: 8px; }
    .grow { flex: 1; }
    .type { width: 160px; }
    .amount { width: 130px; }
  `,
})
export class InvoicePanel {
  protected readonly api = inject(InvoiceApi);
  private readonly auth = inject(AuthService);
  private readonly notify = inject(Notify);

  readonly invoice = input<Invoice | null>(null);
  readonly engagementId = input.required<number>();
  readonly quotedFee = input.required<number>();
  readonly open = input(true);
  readonly changed = output<void>();

  protected readonly canBill = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK'));
  protected readonly canEditLines = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER'));
  protected readonly isAdmin = computed(() => this.auth.hasAnyRole('ADMIN'));

  protected lineType: LineType = 'EXTRA';
  protected lineDescription = '';
  protected lineAmount: number | null = null;
  protected payAmount: number | null = null;
  protected payMethod: PaymentMethod = 'CARD';
  protected payReference = '';

  protected run(call: Observable<unknown>, message: string): void {
    call.subscribe({ next: () => { this.notify.ok(message); this.changed.emit(); }, error: (e) => this.notify.error(e) });
  }

  protected addLine(inv: Invoice): void {
    this.api.addLine(inv.id, this.lineType, this.lineDescription.trim(), 1, Number(this.lineAmount)).subscribe({
      next: () => { this.lineDescription = ''; this.lineAmount = null; this.changed.emit(); },
      error: (e) => this.notify.error(e),
    });
  }

  protected pay(inv: Invoice): void {
    this.api.recordPayment(inv.id, Number(this.payAmount), this.payMethod, this.payReference.trim() || null).subscribe({
      next: (updated) => {
        this.payAmount = null;
        this.payReference = '';
        this.notify.ok(updated.status === 'PAID' ? 'Paid in full' : 'Payment recorded');
        this.changed.emit();
      },
      error: (e) => this.notify.error(e),
    });
  }
}
