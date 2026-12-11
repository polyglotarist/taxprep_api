import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { AppointmentApi } from '../../core/appointment-api';
import { AuthService } from '../../core/auth.service';
import { CatalogApi } from '../../core/catalog-api';
import { firmDate, firmDay, firmTime, FIRM_ZONE_LABEL } from '../../core/firm-time';
import { Appointment } from '../../core/models';
import { Notify } from '../../shared/notify';
import { BookDialog } from './book-dialog';

@Component({
  selector: 'app-appointment-list',
  imports: [FormsModule, RouterLink, MatButtonModule, MatIconModule, MatFormFieldModule, MatSelectModule],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Appointments</h1>
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="who">
          <mat-label>Preparer</mat-label>
          <mat-select [ngModel]="preparerId()" (ngModelChange)="preparerId.set($event); load()" data-testid="appt-preparer">
            <mat-option [value]="null">Everyone</mat-option>
            @for (p of preparers(); track p.id) { <mat-option [value]="p.id">{{ p.fullName ?? p.email }}</mat-option> }
          </mat-select>
        </mat-form-field>
        @if (canBook()) {
          <button mat-flat-button (click)="book()" data-testid="new-appointment"><mat-icon>event_available</mat-icon>Book</button>
        }
      </div>
      <p class="muted">Next 14 days · times are {{ zone }}</p>
      @for (day of days(); track day.key) {
        <h2>{{ day.label }}</h2>
        @for (a of day.items; track a.id) {
          <div class="appt" data-testid="appointment">
            <div class="time">{{ time(a.startsAt) }}–{{ time(a.endsAt) }}</div>
            <div class="what">
              <a [routerLink]="['/clients', a.clientId]">{{ a.clientName }}</a> with {{ a.preparerName }}
              <div class="muted small">{{ a.topic }}@if (a.engagementLabel) { · {{ a.engagementLabel }} }</div>
            </div>
            @if (canBook()) {
              <button mat-button (click)="cancel(a)" data-testid="cancel-appointment">Cancel</button>
            }
          </div>
        }
      } @empty {
        <p class="muted">Nothing booked.</p>
      }
    </div>
  `,
  styles: `
    .who { width: 220px; }
    h2 { font: var(--mat-sys-title-medium); margin: 20px 0 8px; }
    .appt { display: flex; align-items: center; gap: 16px; padding: 10px 12px; border-left: 4px solid var(--mat-sys-primary);
            background: var(--mat-sys-surface-container-low); border-radius: 4px; margin-bottom: 8px; }
    .time { width: 150px; font-weight: 500; }
    .what { flex: 1; }
    @media (max-width: 599px) {
      .appt { flex-wrap: wrap; gap: 4px 12px; }
      .time { width: auto; flex-basis: 100%; }
      .who { width: 100%; }
    }
    .what a { color: inherit; font-weight: 500; }
    .small { font-size: 12px; }
  `,
})
export class AppointmentList {
  private readonly api = inject(AppointmentApi);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(Notify);
  private readonly auth = inject(AuthService);

  protected readonly zone = FIRM_ZONE_LABEL;
  protected readonly time = firmTime;
  protected readonly preparers = toSignal(inject(CatalogApi).preparers(), { initialValue: [] });
  protected readonly canBook = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER'));
  protected readonly preparerId = signal<number | null>(null);
  protected readonly appointments = signal<Appointment[]>([]);
  protected readonly days = computed(() => {
    const groups = new Map<string, Appointment[]>();
    for (const a of this.appointments()) {
      const key = firmDate(a.startsAt);
      groups.set(key, [...(groups.get(key) ?? []), a]);
    }
    return [...groups.entries()].map(([key, items]) => ({ key, label: firmDay(items[0].startsAt), items }));
  });

  constructor() {
    this.load();
  }

  load(): void {
    this.api.search({ preparerId: this.preparerId() ?? undefined }).subscribe({
      next: (list) => this.appointments.set(list),
      error: (e) => this.notify.error(e),
    });
  }

  protected book(): void {
    this.dialog.open(BookDialog, { data: { preparerId: this.preparerId() ?? undefined } }).afterClosed()
      .subscribe((a?: Appointment) => { if (a) { this.notify.ok('Appointment booked'); this.load(); } });
  }

  protected cancel(a: Appointment): void {
    this.api.cancel(a.id).subscribe({
      next: () => { this.notify.ok('Appointment canceled'); this.load(); },
      error: (e) => this.notify.error(e),
    });
  }
}
