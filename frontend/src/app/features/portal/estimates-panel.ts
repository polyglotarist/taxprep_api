import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { DemoInfoService } from '../../core/demo-info';
import { EstimateApi, estimateYears } from '../../core/estimate-api';
import { PortalEstimate } from '../../core/models';
import { Notify } from '../../shared/notify';
import { estimateDetails, isAdvisory } from './portal-logic';

const SITUATIONS = ['W-2 job', 'Self-employed', 'Rental property', 'Investments', 'Bought or sold a home', 'Moved to another state', 'New baby or dependent'];

/** The first part of the client's journey: ask for a price, read the answer, accept or decline it. */
@Component({
  selector: 'app-estimates-panel',
  imports: [CurrencyPipe, DatePipe, FormsModule, MatButtonModule, MatCardModule, MatChipsModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatSelectModule],
  template: `
    @for (e of shown(); track e.id) {
      <mat-card appearance="outlined" class="card" [class.ready]="e.status === 'QUOTED' && !e.expired" data-testid="portal-estimate">
        <div class="name">Estimate: {{ e.taxYear }} · {{ e.serviceName }}</div>
        @switch (e.status) {
          @case ('NEW') {
            <p>We have your request and will reply here with a price, usually within one business day.</p>
            @if (e.details) { <p class="muted details">{{ e.details }}</p> }
            <button mat-button class="quiet" (click)="decline(e)">Withdraw request</button>
            @if (demo.info()?.demo) {
              <p class="tip"><mat-icon>science</mat-icon><span>To play the firm's part: sign out, sign in as <b>Front desk</b>, open <b>New requests</b> and
                send a price. Then sign back in with your own email and password.</span></p>
            }
          }
          @case ('QUOTED') {
            @if (e.expired) {
              <p>Our price of {{ e.quotedFee | currency }} was valid until {{ e.validUntil | date: 'MMMM d' }}. We will send you a new one here.</p>
            } @else {
              <div class="price" data-testid="estimate-price">{{ e.quotedFee | currency }}</div>
              @if (e.reply) { <p class="details">{{ e.reply }}</p> }
              <p class="muted">
                @if (e.preparerName) { {{ e.preparerName }} will take care of it. }
                Valid until {{ e.validUntil | date: 'MMMM d, y' }}. {{ isAdvisory(e.serviceCode) ? 'You pay when the work is done, not now.' : 'You pay after your return is filed, not now.' }}
              </p>
              <div class="actions">
                <button mat-flat-button [disabled]="busy()" (click)="accept(e)" data-testid="accept-estimate">Accept and continue</button>
                <button mat-button [disabled]="busy()" (click)="decline(e)">No, thanks</button>
              </div>
            }
          }
          @case ('CLOSED') { <p>Sorry, we can't take this on: {{ e.reply }}</p> }
        }
      </mat-card>
    }

    @if (formOpen()) {
      <mat-card appearance="outlined" class="card" data-testid="estimate-form">
        <div class="name">What do you need help with?</div>
        <div class="row">
          <mat-form-field appearance="outline" class="grow" subscriptSizing="dynamic">
            <mat-label>Service</mat-label>
            <mat-select [(ngModel)]="serviceId" data-testid="est-service">
              @for (s of services(); track s.id) { <mat-option [value]="s.id">{{ s.name }} · from {{ s.baseFee | currency: 'USD' : 'symbol' : '1.0-0' }}</mat-option> }
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="year">
            <mat-label>Tax year</mat-label>
            <mat-select [(ngModel)]="taxYear" data-testid="est-year">
              @for (y of years; track y) { <mat-option [value]="y">{{ y }}</mat-option> }
            </mat-select>
          </mat-form-field>
        </div>
        <div>
          <p class="question">What applies to you? <span class="muted">This helps us price it right.</span></p>
          <mat-chip-listbox multiple [(ngModel)]="situation" aria-label="What applies to you?">
            @for (s of situations; track s) { <mat-chip-option [value]="s">{{ s }}</mat-chip-option> }
          </mat-chip-listbox>
        </div>
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="full">
          <mat-label>Anything else? (optional)</mat-label>
          <textarea matInput rows="3" maxlength="600" [(ngModel)]="text" data-testid="est-text"></textarea>
          <mat-hint>Please don't write your Social Security number here.</mat-hint>
        </mat-form-field>
        <div class="actions">
          <button mat-flat-button [disabled]="!serviceId || busy()" (click)="request()" data-testid="est-submit">Request my estimate</button>
          @if (!firstTime()) { <button mat-button (click)="asking.set(false)">Cancel</button> }
        </div>
      </mat-card>
    } @else {
      <button mat-stroked-button class="more" (click)="asking.set(true)" data-testid="new-estimate"><mat-icon>add</mat-icon>Ask for another estimate</button>
    }
  `,
  styles: `
    .card { padding: 20px 24px; margin-top: 16px; display: flex; flex-direction: column; gap: 12px; align-items: stretch; }
    .card p { margin: 0; }
    .ready { border-color: var(--mat-sys-primary); border-width: 2px; }
    .name { font: var(--mat-sys-title-medium); }
    .price { font: var(--mat-sys-headline-large); color: var(--mat-sys-primary); }
    .details { white-space: pre-line; }
    .row { display: flex; gap: 12px; flex-wrap: wrap; }
    .grow { flex: 1; min-width: 240px; }
    .year { width: 130px; }
    .full { width: 100%; }
    .question { margin-bottom: 8px !important; }
    .actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 4px; }
    .quiet { align-self: flex-start; margin-left: -12px; }
    .more { margin-top: 16px; }
    .tip { display: flex; gap: 8px; padding: 10px 12px; border-radius: 8px; font-size: 13px; background: #fff3cd; color: #5c4400; }
    .tip mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; }
    @media (max-width: 599px) { .card { padding: 16px; } }
  `,
})
export class EstimatesPanel {
  private readonly api = inject(EstimateApi);
  private readonly notify = inject(Notify);
  protected readonly demo = inject(DemoInfoService);

  readonly estimates = input.required<PortalEstimate[]>();
  /** No returns yet: show the form straight away. */
  readonly newClient = input(false);
  /** Service code picked on the public price list. */
  readonly preselect = input<string>();
  readonly changed = output<void>();

  protected readonly situations = SITUATIONS;
  protected readonly isAdvisory = isAdvisory;
  protected readonly years = estimateYears();
  protected readonly services = toSignal(this.api.services$, { initialValue: [] });
  protected readonly busy = signal(false);
  protected readonly asking = signal(false);
  /** Accepted ones live on as a return, declined ones are gone; a refusal stays until they ask again. */
  protected readonly shown = computed(() => this.estimates().filter((e, i) =>
    e.status === 'NEW' || e.status === 'QUOTED' || (e.status === 'CLOSED' && i === 0)));
  protected readonly firstTime = computed(() => this.newClient() && !this.shown().some((e) => e.status !== 'CLOSED'));
  protected readonly formOpen = computed(() => this.asking() || this.firstTime());

  protected serviceId: number | null = null;
  protected taxYear = this.years[1];
  protected situation: string[] = [];
  protected text = '';

  constructor() {
    effect(() => {
      const picked = this.services().find((s) => s.code === this.preselect());
      if (picked) {
        this.serviceId = picked.id;
        this.asking.set(true);
      }
    });
  }

  protected request(): void {
    this.busy.set(true);
    this.api.request(this.serviceId!, this.taxYear, estimateDetails(this.situation, this.text)).subscribe({
      next: () => {
        this.serviceId = null;
        this.situation = [];
        this.text = '';
        this.asking.set(false);
        this.done('Request sent');
      },
      error: (e) => this.failed(e),
    });
  }

  protected accept(e: PortalEstimate): void {
    this.busy.set(true);
    this.api.accept(e.id).subscribe({ next: () => this.done('Welcome aboard! Next: sign your engagement letter'), error: (err) => this.failed(err) });
  }

  protected decline(e: PortalEstimate): void {
    this.busy.set(true);
    this.api.decline(e.id).subscribe({ next: () => this.done('Request closed'), error: (err) => this.failed(err) });
  }

  private done(message: string): void {
    this.busy.set(false);
    this.notify.ok(message);
    this.changed.emit();
  }

  private failed(error: unknown): void {
    this.busy.set(false);
    this.notify.error(error);
  }
}
