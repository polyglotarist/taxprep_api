import { Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { debounceTime, of, Subject, switchMap } from 'rxjs';
import { Appointment, Client, Engagement, staffLabel } from '../../core/models';
import { AppointmentApi } from '../../core/appointment-api';
import { CatalogApi } from '../../core/catalog-api';
import { ClientApi } from '../../core/client-api';
import { EngagementApi } from '../../core/engagement-api';
import { nextBusinessDay } from '../../core/firm-time';
import { problemMessage } from '../../core/problem';
import { SlotPicker } from '../../shared/slot-picker';

export interface BookDialogData {
  client?: Client;
  preparerId?: number;
}

/** Book a client with a preparer: pick a day, then one of the preparer's free times. Closes with the booking. */
@Component({
  selector: 'app-book-dialog',
  imports: [FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatAutocompleteModule, SlotPicker],
  template: `
    <h2 mat-dialog-title>Book an appointment</h2>
    <mat-dialog-content class="col">
      @if (fixedClient) {
        <p><strong>{{ fixedClient.displayName }}</strong></p>
      } @else {
        <mat-form-field appearance="outline">
          <mat-label>Client</mat-label>
          <input matInput [ngModel]="clientQuery" (ngModelChange)="searchClients($event)" [matAutocomplete]="auto" data-testid="book-client" />
          <mat-autocomplete #auto="matAutocomplete" (optionSelected)="pickClient($event.option.value)" [displayWith]="clientName">
            @for (c of clientOptions(); track c.id) { <mat-option [value]="c">{{ c.displayName }} · {{ c.email }}</mat-option> }
          </mat-autocomplete>
        </mat-form-field>
      }
      <mat-form-field appearance="outline">
        <mat-label>Preparer</mat-label>
        <mat-select [ngModel]="preparerId()" (ngModelChange)="preparerId.set($event)" data-testid="book-preparer">
          @for (p of preparers(); track p.id) { <mat-option [value]="p.id">{{ label(p) }}</mat-option> }
        </mat-select>
      </mat-form-field>
      @if (engagements().length) {
        <mat-form-field appearance="outline">
          <mat-label>About (optional)</mat-label>
          <mat-select [(ngModel)]="engagementId">
            <mat-option [value]="null">General</mat-option>
            @for (e of engagements(); track e.id) { <mat-option [value]="e.id">{{ e.taxYear }} · {{ e.serviceCode }}</mat-option> }
          </mat-select>
        </mat-form-field>
      }
      <div class="row">
        <mat-form-field appearance="outline">
          <mat-label>Day</mat-label>
          <input matInput type="date" [ngModel]="day()" (ngModelChange)="day.set($event)" data-testid="book-day" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Length</mat-label>
          <mat-select [ngModel]="minutes()" (ngModelChange)="minutes.set($event)">
            @for (m of [30, 45, 60, 90, 120]; track m) { <mat-option [value]="m">{{ m }} minutes</mat-option> }
          </mat-select>
        </mat-form-field>
      </div>
      @if (preparerId()) {
        <app-slot-picker [slots]="slots()" [loading]="loadingSlots()" [(chosen)]="chosen" />
      }
      <mat-form-field appearance="outline" class="topic">
        <mat-label>Topic</mat-label>
        <input matInput [(ngModel)]="topic" maxlength="200" data-testid="book-topic" />
      </mat-form-field>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button [disabled]="!canBook() || busy()" (click)="book()" data-testid="confirm-book">Book</button>
    </mat-dialog-actions>
  `,
  styles: `
    .col { display: flex; flex-direction: column; min-width: min(480px, 75vw); }
    .row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    @media (max-width: 599px) { .row { grid-template-columns: 1fr; } }
    .topic { margin-top: 12px; }
    .error { color: var(--mat-sys-error); }
  `,
})
export class BookDialog {
  private readonly api = inject(AppointmentApi);
  private readonly clients = inject(ClientApi);
  private readonly engagementApi = inject(EngagementApi);
  private readonly ref = inject(MatDialogRef<BookDialog, Appointment>);
  private readonly data = inject<BookDialogData | null>(MAT_DIALOG_DATA, { optional: true });

  protected readonly fixedClient = this.data?.client ?? null;
  protected readonly preparers = toSignal(inject(CatalogApi).preparers(), { initialValue: [] });
  protected readonly label = staffLabel;
  protected readonly client = signal<Client | null>(this.fixedClient);
  protected readonly preparerId = signal<number | null>(this.data?.preparerId ?? null);
  protected readonly day = signal(nextBusinessDay());
  protected readonly minutes = signal(30);
  protected readonly slots = signal<string[]>([]);
  protected readonly loadingSlots = signal(false);
  protected readonly chosen = signal<string | null>(null);
  protected readonly engagements = signal<Engagement[]>([]);
  protected readonly clientOptions = signal<Client[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected engagementId: number | null = null;
  protected clientQuery = '';
  protected topic = '';
  private readonly query$ = new Subject<string>();

  protected readonly canBook = computed(() => !!this.client() && !!this.preparerId() && !!this.chosen());

  constructor() {
    this.query$.pipe(debounceTime(250), switchMap((q) => (q.trim().length < 2 ? of(null) : this.clients.search(q, null, 0, 8))))
      .subscribe((page) => this.clientOptions.set(page?.content ?? []));
    effect(() => {
      const c = this.client();
      if (c) this.engagementApi.list({ clientId: c.id }).subscribe((p) =>
        this.engagements.set(p.content.filter((e) => !['ACCEPTED', 'CANCELED'].includes(e.status))));
    });
    effect(() => {
      const preparer = this.preparerId();
      const day = this.day();
      const minutes = this.minutes();
      this.chosen.set(null);
      if (!preparer || !day) return;
      this.loadingSlots.set(true);
      this.api.slots(preparer, day, minutes).subscribe({
        next: (s) => { this.slots.set(s); this.loadingSlots.set(false); },
        error: (e) => { this.slots.set([]); this.loadingSlots.set(false); this.error.set(problemMessage(e)); },
      });
    });
  }

  protected clientName = (c: Client | string | null) => (typeof c === 'string' ? c : c?.displayName ?? '');

  protected searchClients(q: string): void {
    this.clientQuery = q;
    if (typeof q === 'string') {
      this.client.set(null);
      this.query$.next(q);
    }
  }

  protected pickClient(c: Client): void {
    this.client.set(c);
  }

  protected book(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.book({ clientId: this.client()!.id, preparerId: this.preparerId()!, engagementId: this.engagementId,
      startsAt: this.chosen()!, minutes: this.minutes(), topic: this.topic.trim() || 'Appointment' }).subscribe({
      next: (a) => this.ref.close(a),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
