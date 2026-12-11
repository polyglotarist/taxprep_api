import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { catchError, combineLatest, debounceTime, distinctUntilChanged, of, switchMap, tap } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { ClientApi } from '../../core/client-api';
import { Client, ClientType } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { ClientFormDialog } from './client-form-dialog';

@Component({
  selector: 'app-client-list',
  imports: [FormsModule, RouterLink, MatButtonModule, MatTableModule, MatPaginatorModule, MatFormFieldModule, MatInputModule, MatIconModule,
    MatButtonToggleModule, MatProgressBarModule],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Clients</h1>
        @if (canCreate()) {
          <button mat-flat-button (click)="create()" data-testid="new-client"><mat-icon>person_add</mat-icon>New client</button>
        }
        <mat-button-toggle-group [ngModel]="type()" (ngModelChange)="setType($event)" hideSingleSelectionIndicator>
          <mat-button-toggle [value]="null">All</mat-button-toggle>
          <mat-button-toggle value="INDIVIDUAL">Individuals</mat-button-toggle>
          <mat-button-toggle value="BUSINESS">Businesses</mat-button-toggle>
        </mat-button-toggle-group>
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="search">
          <mat-icon matPrefix>search</mat-icon>
          <input matInput placeholder="Name, business or email" [ngModel]="query()" (ngModelChange)="setQuery($event)" data-testid="client-search" />
        </mat-form-field>
      </div>

      @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
      @if (error(); as e) { <p class="error" role="alert">{{ e }}</p> }

      <table mat-table [dataSource]="clients()" class="mat-elevation-z0">
        <ng-container matColumnDef="name">
          <th mat-header-cell *matHeaderCellDef>Name</th>
          <td mat-cell *matCellDef="let c">
            <div class="name">{{ c.displayName }}</div>
            @if (c.clientType === 'BUSINESS') { <div class="muted small">Contact: {{ c.firstName }} {{ c.lastName }}</div> }
          </td>
        </ng-container>
        <ng-container matColumnDef="type">
          <th mat-header-cell *matHeaderCellDef>Type</th>
          <td mat-cell *matCellDef="let c">
            <mat-icon class="type-icon">{{ c.clientType === 'BUSINESS' ? 'business' : 'person' }}</mat-icon>
            {{ c.clientType === 'BUSINESS' ? 'Business' : 'Individual' }}
          </td>
        </ng-container>
        <ng-container matColumnDef="email">
          <th mat-header-cell *matHeaderCellDef>Email</th>
          <td mat-cell *matCellDef="let c">{{ c.email }}</td>
        </ng-container>
        <ng-container matColumnDef="phone">
          <th mat-header-cell *matHeaderCellDef>Phone</th>
          <td mat-cell *matCellDef="let c">{{ c.phone ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="taxId">
          <th mat-header-cell *matHeaderCellDef>SSN / EIN</th>
          <td mat-cell *matCellDef="let c"><code>{{ c.maskedTaxId ?? '—' }}</code></td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns" class="link" [routerLink]="['/clients', row.id]" data-testid="client-row"></tr>
        <tr class="mat-row" *matNoDataRow><td class="mat-cell muted no-data" [attr.colspan]="columns.length">No clients match.</td></tr>
      </table>
      <mat-paginator [length]="total()" [pageSize]="size()" [pageIndex]="page()" [pageSizeOptions]="[10, 20, 50]" (page)="onPage($event)" />
    </div>
  `,
  styles: `
    .search { width: min(320px, 100%); }
    .name { font-weight: 500; }
    .small { font-size: 12px; }
    .type-icon { vertical-align: middle; font-size: 18px; width: 18px; height: 18px; margin-right: 4px; color: var(--mat-sys-on-surface-variant); }
    .error { color: var(--mat-sys-error); }
    .no-data { padding: 16px; }
    .link { cursor: pointer; }
    .link:hover { background: var(--mat-sys-surface-container); }
  `,
})
export class ClientList {
  private readonly api = inject(ClientApi);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  protected readonly canCreate = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER'));

  protected readonly columns = ['name', 'type', 'email', 'phone', 'taxId'];
  protected readonly query = signal('');
  protected readonly type = signal<ClientType | null>(null);
  protected readonly page = signal(0);
  protected readonly size = signal(20);
  protected readonly clients = signal<Client[]>([]);
  protected readonly total = signal(0);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    combineLatest([
      toObservable(this.query).pipe(debounceTime(250), distinctUntilChanged()),
      toObservable(this.type),
      toObservable(this.page),
      toObservable(this.size),
    ])
      .pipe(
        tap(() => this.loading.set(true)),
        switchMap(([q, t, p, s]) => this.api.search(q, t, p, s).pipe(catchError((e) => {
          this.error.set(problemMessage(e));
          return of(null);
        }))),
        takeUntilDestroyed(),
      )
      .subscribe((result) => {
        this.loading.set(false);
        if (result) {
          this.error.set(null);
          this.clients.set(result.content);
          this.total.set(result.page.totalElements);
        }
      });
  }

  create(): void {
    this.dialog.open(ClientFormDialog, { width: '640px' }).afterClosed()
      .subscribe((saved?: Client) => saved && this.router.navigate(['/clients', saved.id]));
  }

  setQuery(q: string): void {
    this.query.set(q);
    this.page.set(0);
  }

  setType(t: ClientType | null): void {
    this.type.set(t);
    this.page.set(0);
  }

  onPage(e: PageEvent): void {
    this.size.set(e.pageSize);
    this.page.set(e.pageIndex);
  }
}
