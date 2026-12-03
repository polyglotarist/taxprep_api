import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { AuthService } from '../../core/auth.service';
import { ROLE_LABELS, Staff } from '../../core/models';
import { StaffApi } from '../../core/staff-api';
import { Notify } from '../../shared/notify';
import { ReassignDialog } from './reassign-dialog';
import { StaffDialog } from './staff-dialog';

@Component({
  selector: 'app-staff-list',
  imports: [MatTableModule, MatButtonModule, MatIconModule, MatMenuModule, MatProgressBarModule, MatTooltipModule],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Staff</h1>
        @if (isAdmin()) {
          <button mat-flat-button (click)="add()" data-testid="add-staff"><mat-icon>person_add</mat-icon>Add staff</button>
        }
      </div>
      <table mat-table [dataSource]="staff()">
        <ng-container matColumnDef="name">
          <th mat-header-cell *matHeaderCellDef>Name</th>
          <td mat-cell *matCellDef="let s">
            <div class="name">{{ s.fullName ?? '—' }}</div>
            <div class="muted small">{{ s.email }}</div>
          </td>
        </ng-container>
        <ng-container matColumnDef="role">
          <th mat-header-cell *matHeaderCellDef>Role</th>
          <td mat-cell *matCellDef="let s">{{ roleLabel(s) }}</td>
        </ng-container>
        <ng-container matColumnDef="workload">
          <th mat-header-cell *matHeaderCellDef>Open work</th>
          <td mat-cell *matCellDef="let s" class="workload">
            @if (s.role === 'PREPARER' || s.openEngagements) {
              <div class="numbers">
                {{ s.openEngagements }}{{ s.capacity ? ' / ' + s.capacity : '' }} open
                @if (s.overdueEngagements) { <span class="overdue">· {{ s.overdueEngagements }} overdue</span> }
              </div>
              @if (s.capacity) {
                <mat-progress-bar mode="determinate" [value]="percent(s)" [class.full]="percent(s) >= 100" />
              }
            } @else { <span class="muted">—</span> }
          </td>
        </ng-container>
        <ng-container matColumnDef="status">
          <th mat-header-cell *matHeaderCellDef>Status</th>
          <td mat-cell *matCellDef="let s">
            @if (s.enabled) { <span class="on">Active</span> } @else { <span class="muted">Turned off</span> }
          </td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let s" class="actions">
            @if (canManage()) {
              <button mat-icon-button [matMenuTriggerFor]="menu" [attr.data-testid]="'staff-menu-' + s.id" aria-label="Actions">
                <mat-icon>more_vert</mat-icon>
              </button>
              <mat-menu #menu="matMenu">
                @if (isAdmin()) {
                  <button mat-menu-item (click)="edit(s)"><mat-icon>edit</mat-icon>Edit</button>
                }
                @if (s.role === 'PREPARER' && s.openEngagements) {
                  <button mat-menu-item (click)="reassign(s)" data-testid="reassign"><mat-icon>swap_horiz</mat-icon>Reassign all open work</button>
                }
                @if (isAdmin() && s.email !== me()) {
                  <button mat-menu-item (click)="toggle(s)" data-testid="toggle">
                    <mat-icon>{{ s.enabled ? 'block' : 'check_circle' }}</mat-icon>{{ s.enabled ? 'Turn off login' : 'Turn on login' }}
                  </button>
                }
              </mat-menu>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns" [class.disabled]="!row.enabled" data-testid="staff-row"></tr>
      </table>
    </div>
  `,
  styles: `
    .name { font-weight: 500; }
    .small { font-size: 12px; }
    .workload { width: 220px; }
    .numbers { font-size: 13px; margin-bottom: 4px; }
    .overdue { color: var(--mat-sys-error); font-weight: 500; }
    .full { --mat-progress-bar-active-indicator-color: var(--mat-sys-error); }
    .on { color: #2e7d32; }
    .actions { width: 56px; text-align: right; }
    .disabled { opacity: 0.6; }
  `,
})
export class StaffList {
  private readonly api = inject(StaffApi);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(Notify);
  private readonly auth = inject(AuthService);

  protected readonly columns = ['name', 'role', 'workload', 'status', 'actions'];
  protected readonly staff = signal<Staff[]>([]);
  protected readonly isAdmin = computed(() => this.auth.hasAnyRole('ADMIN'));
  protected readonly canManage = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK'));
  protected readonly me = computed(() => this.auth.user()?.email ?? '');

  constructor() {
    this.load();
  }

  private load(): void {
    const order = { ADMIN: 3, PREPARER: 0, REVIEWER: 1, FRONT_DESK: 2, CLIENT: 4 };
    this.api.list().subscribe({
      next: (list) => this.staff.set([...list].sort((a, b) =>
        order[a.role] - order[b.role] || (a.fullName ?? a.email).localeCompare(b.fullName ?? b.email))),
      error: (e) => this.notify.error(e),
    });
  }

  protected roleLabel(s: Staff): string {
    return ROLE_LABELS[s.role];
  }

  protected percent(s: Staff): number {
    return s.capacity ? Math.round((s.openEngagements / s.capacity) * 100) : 0;
  }

  protected add(): void {
    this.dialog.open(StaffDialog).afterClosed().subscribe((saved?: Staff) => {
      if (saved) { this.notify.ok(`${saved.fullName} added`); this.load(); }
    });
  }

  protected edit(s: Staff): void {
    this.dialog.open(StaffDialog, { data: s }).afterClosed().subscribe((saved?: Staff) => saved && this.load());
  }

  protected reassign(s: Staff): void {
    const preparers = this.staff().filter((p) => p.role === 'PREPARER');
    this.dialog.open(ReassignDialog, { data: { from: s, preparers } }).afterClosed().subscribe((moved?: number) => {
      if (moved !== undefined) { this.notify.ok(`${moved} engagement(s) moved`); this.load(); }
    });
  }

  protected toggle(s: Staff): void {
    this.api.update(s.id, { enabled: !s.enabled }).subscribe({
      next: () => { this.notify.ok(s.enabled ? 'Login turned off' : 'Login turned on'); this.load(); },
      error: (e) => this.notify.error(e),
    });
  }
}
