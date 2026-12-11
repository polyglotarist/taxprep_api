import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { ClientApi } from '../../core/client-api';
import { EngagementApi } from '../../core/engagement-api';
import { Appointment, Client, Engagement } from '../../core/models';
import { Notify } from '../../shared/notify';
import { StatusChip } from '../../shared/status-chip';
import { ClientFormDialog } from './client-form-dialog';
import { NewEngagementDialog } from './new-engagement-dialog';
import { PortalAccessDialog } from './portal-access-dialog';
import { BookDialog } from '../appointments/book-dialog';

const FILING: Record<string, string> = {
  SINGLE: 'Single', MARRIED_FILING_JOINTLY: 'Married filing jointly', MARRIED_FILING_SEPARATELY: 'Married filing separately',
  HEAD_OF_HOUSEHOLD: 'Head of household', QUALIFYING_SURVIVING_SPOUSE: 'Qualifying surviving spouse',
};

@Component({
  selector: 'app-client-detail',
  imports: [CurrencyPipe, DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatTableModule, MatProgressBarModule, StatusChip],
  template: `
    <div class="page">
      <a mat-button routerLink="/clients"><mat-icon>arrow_back</mat-icon>Clients</a>
      @if (!client() && !error()) { <mat-progress-bar mode="indeterminate" /> }
      @if (error(); as e) { <p class="error" role="alert">{{ e }}</p> }
      @if (client(); as c) {
        <div class="page-header">
          <mat-icon class="avatar">{{ c.clientType === 'BUSINESS' ? 'business' : 'person' }}</mat-icon>
          <h1>{{ c.displayName }}</h1>
          @if (canEdit() && !c.anonymised) {
            <button mat-stroked-button (click)="edit(c)" data-testid="edit-client"><mat-icon>edit</mat-icon>Edit</button>
            <button mat-stroked-button (click)="bookAppointment(c)" data-testid="client-book"><mat-icon>event_available</mat-icon>Book appointment</button>
            <button mat-flat-button (click)="newEngagement(c)" data-testid="new-engagement"><mat-icon>add</mat-icon>New engagement</button>
          }
        </div>
        <mat-card appearance="outlined" class="facts">
          @if (c.clientType === 'BUSINESS') { <div><span class="label">Contact</span>{{ c.firstName }} {{ c.lastName }}</div> }
          <div><span class="label">Email</span>{{ c.email }}</div>
          <div><span class="label">Phone</span>{{ c.phone ?? '—' }}</div>
          <div><span class="label">Address</span>{{ address(c) }}</div>
          @if (c.filingStatus) { <div><span class="label">Filing status</span>{{ filing[c.filingStatus] }}</div> }
          <div><span class="label">{{ c.clientType === 'BUSINESS' ? 'EIN' : 'SSN' }}</span><code>{{ c.maskedTaxId ?? '—' }}</code></div>
          @if (c.notes) { <div class="notes"><span class="label">Notes</span>{{ c.notes }}</div> }
        </mat-card>

        <mat-card appearance="outlined" class="portal-card">
          <mat-icon>folder_shared</mat-icon>
          <div class="grow">
            <div class="label">Client portal</div>
            @if (c.portalEmail) {
              <span data-testid="portal-status">Active · signs in as <strong>{{ c.portalEmail }}</strong></span>
            } @else {
              <span class="muted" data-testid="portal-status">No portal access</span>
            }
          </div>
          @if (canManagePortal() && !c.anonymised) {
            <button mat-stroked-button (click)="portalAccess(c)" data-testid="portal-access">
              {{ c.portalEmail ? 'Reset password' : 'Give portal access' }}
            </button>
            @if (c.portalEmail) {
              <button mat-button (click)="revokePortal(c)" data-testid="portal-revoke">Turn off</button>
            }
          }
        </mat-card>

        <h2>Engagements</h2>
        <table mat-table [dataSource]="engagements()">
          <ng-container matColumnDef="year"><th mat-header-cell *matHeaderCellDef>Year</th><td mat-cell *matCellDef="let e">{{ e.taxYear }}</td></ng-container>
          <ng-container matColumnDef="service"><th mat-header-cell *matHeaderCellDef>Service</th>
            <td mat-cell *matCellDef="let e"><strong>{{ e.serviceCode }}</strong> {{ e.serviceName }}</td></ng-container>
          <ng-container matColumnDef="status"><th mat-header-cell *matHeaderCellDef>Status</th>
            <td mat-cell *matCellDef="let e"><app-status-chip [status]="e.status" /></td></ng-container>
          <ng-container matColumnDef="due"><th mat-header-cell *matHeaderCellDef>Due</th>
            <td mat-cell *matCellDef="let e">{{ e.dueDate ? (e.dueDate | date) : '—' }}</td></ng-container>
          <ng-container matColumnDef="fee"><th mat-header-cell *matHeaderCellDef>Fee</th>
            <td mat-cell *matCellDef="let e">{{ e.quotedFee | currency }}</td></ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns" class="link" (click)="open(row)" data-testid="engagement-row"></tr>
          <tr class="mat-row" *matNoDataRow><td class="mat-cell muted" [attr.colspan]="columns.length">No engagements yet.</td></tr>
        </table>
      }
    </div>
  `,
  styles: `
    .avatar { color: var(--mat-sys-primary); }
    .facts { display: flex; flex-direction: row; flex-wrap: wrap; gap: 28px; padding: 16px 20px; margin-bottom: 16px; }
    .label { display: block; font: var(--mat-sys-label-small); color: var(--mat-sys-on-surface-variant); text-transform: uppercase; }
    .notes { flex-basis: 100%; }
    .portal-card { display: flex; flex-direction: row; align-items: center; gap: 16px; padding: 12px 20px; margin-bottom: 16px; }
    .portal-card mat-icon { color: var(--mat-sys-primary); }
    .portal-card mat-icon { flex: none; }
    @media (max-width: 599px) {
      .portal-card { flex-wrap: wrap; padding: 12px 16px; }
      .portal-card .grow { flex-basis: calc(100% - 40px); }
    }
    .grow { flex: 1; }
    h2 { font: var(--mat-sys-title-medium); }
    .link { cursor: pointer; }
    .link:hover { background: var(--mat-sys-surface-container); }
    .error { color: var(--mat-sys-error); }
  `,
})
export class ClientDetail {
  private readonly clients = inject(ClientApi);
  private readonly engagementApi = inject(EngagementApi);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);

  readonly id = input.required<string>();

  protected readonly filing = FILING;
  protected readonly columns = ['year', 'service', 'status', 'due', 'fee'];
  protected readonly client = signal<Client | null>(null);
  protected readonly engagements = signal<Engagement[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly canEdit = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER'));
  protected readonly canManagePortal = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK'));
  private readonly notify = inject(Notify);

  constructor() {
    effect(() => {
      this.id();
      this.load();
    });
  }

  private load(): void {
    const id = Number(this.id());
    forkJoin({ client: this.clients.get(id), engagements: this.engagementApi.list({ clientId: id }) }).subscribe({
      next: ({ client, engagements }) => {
        this.client.set(client);
        this.engagements.set([...engagements.content].sort((a, b) => b.taxYear - a.taxYear || a.serviceCode.localeCompare(b.serviceCode)));
      },
      error: (e) => this.error.set(e.status === 404 ? 'This client does not exist.' : 'Could not load the client.'),
    });
  }

  protected address(c: Client): string {
    return [c.street, c.city, [c.state, c.zip].filter(Boolean).join(' ')].filter(Boolean).join(', ') || '—';
  }

  protected edit(c: Client): void {
    this.dialog.open(ClientFormDialog, { data: c, width: '640px' }).afterClosed().subscribe((saved) => saved && this.load());
  }

  protected newEngagement(c: Client): void {
    this.dialog.open(NewEngagementDialog, { data: c }).afterClosed()
      .subscribe((created?: Engagement) => created && this.router.navigate(['/engagements', created.id]));
  }

  protected portalAccess(c: Client): void {
    this.dialog.open(PortalAccessDialog, { data: c }).afterClosed().subscribe((updated?: Client) => {
      if (updated) {
        this.client.set(updated);
        this.notify.ok('Portal access saved');
      }
    });
  }

  protected revokePortal(c: Client): void {
    this.clients.revokePortalAccess(c.id).subscribe({
      next: (updated) => { this.client.set(updated); this.notify.ok('Portal access turned off'); },
      error: (e) => this.notify.error(e),
    });
  }

  protected bookAppointment(c: Client): void {
    this.dialog.open(BookDialog, { data: { client: c } }).afterClosed()
      .subscribe((a?: Appointment) => a && this.notify.ok('Appointment booked'));
  }

  protected open(e: Engagement): void {
    this.router.navigate(['/engagements', e.id]);
  }
}
