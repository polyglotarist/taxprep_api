import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { EstimateApi, WaitingRequests, needsAnswer } from '../../core/estimate-api';
import { Estimate } from '../../core/models';
import { Notify } from '../../shared/notify';
import { QuoteDialog } from './quote-dialog';

/** Front desk: people who asked what their taxes would cost. */
@Component({
  selector: 'app-request-list',
  imports: [CurrencyPipe, DatePipe, RouterLink, MatButtonModule, MatCardModule, MatProgressBarModule],
  template: `
    <div class="page">
      <div class="page-header"><h1>New requests</h1></div>
      @if (!items()) { <mat-progress-bar mode="indeterminate" /> }
      @if (items()) {
        <h2>Waiting for our price</h2>
        @for (e of waiting(); track e.id) {
          <mat-card appearance="outlined" class="item" data-testid="request">
            <div class="main">
              <div class="name"><a [routerLink]="['/clients', e.clientId]">{{ e.clientName }}</a> · {{ e.taxYear }} {{ e.serviceName }}</div>
              <div class="muted small">Asked {{ e.requestedAt | date: 'MMM d, h:mm a' }} · {{ e.clientEmail }}@if (e.clientPhone) { · {{ e.clientPhone }} }</div>
              @if (e.details) { <p class="details">{{ e.details }}</p> }
              @if (e.expired) { <p class="expired">Our price of {{ e.quotedFee | currency }} expired on {{ e.validUntil | date: 'MMM d' }}.</p> }
            </div>
            <button mat-flat-button (click)="answer(e)" data-testid="answer">{{ e.expired ? 'Send a new price' : 'Send a price' }}</button>
          </mat-card>
        } @empty { <p class="muted">Nobody is waiting. New requests from the website show up here.</p> }

        @if (answered().length) {
          <h2>Waiting for the client</h2>
          @for (e of answered(); track e.id) {
            <mat-card appearance="outlined" class="item">
              <div class="main">
                <div class="name"><a [routerLink]="['/clients', e.clientId]">{{ e.clientName }}</a> · {{ e.taxYear }} {{ e.serviceName }}</div>
                <div class="muted small">{{ e.quotedFee | currency }} · {{ e.preparerName ?? 'no preparer yet' }} · valid until {{ e.validUntil | date: 'MMM d, y' }}</div>
              </div>
              <button mat-button (click)="answer(e)">Change</button>
            </mat-card>
          }
        }
      }
    </div>
  `,
  styles: `
    h2 { font: var(--mat-sys-title-medium); margin: 24px 0 8px; }
    .item { display: flex; flex-direction: row; align-items: center; gap: 16px; padding: 16px 20px; margin-bottom: 12px; }
    .main { flex: 1; min-width: 0; }
    .name { font: var(--mat-sys-title-medium); }
    .name a { color: inherit; }
    .small { font-size: 13px; }
    .details { white-space: pre-line; margin: 10px 0 0; }
    .expired { color: var(--mat-sys-error); margin: 8px 0 0; }
    @media (max-width: 599px) { .item { flex-direction: column; align-items: stretch; } }
  `,
})
export class RequestList {
  private readonly api = inject(EstimateApi);
  private readonly badge = inject(WaitingRequests);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(Notify);

  protected readonly items = signal<Estimate[] | null>(null);
  protected readonly waiting = computed(() => (this.items() ?? []).filter(needsAnswer));
  protected readonly answered = computed(() => (this.items() ?? []).filter((e) => !needsAnswer(e)));

  constructor() {
    this.load();
  }

  private load(): void {
    this.api.open().subscribe({ next: (list) => this.items.set(list), error: (e) => { this.items.set([]); this.notify.error(e); } });
    this.badge.refresh();
  }

  protected answer(e: Estimate): void {
    this.dialog.open<QuoteDialog, Estimate, Estimate>(QuoteDialog, { data: e, width: '520px' }).afterClosed().subscribe((updated) => {
      if (updated) {
        this.notify.ok(updated.status === 'CLOSED' ? 'The client will see your reason' : 'Price sent to the client');
        this.load();
      }
    });
  }
}
