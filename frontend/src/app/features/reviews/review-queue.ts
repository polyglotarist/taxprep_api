import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { Router } from '@angular/router';
import { ReviewQueueItem } from '../../core/models';
import { ReviewApi } from '../../core/review-api';
import { Notify } from '../../shared/notify';

@Component({
  selector: 'app-review-queue',
  imports: [DatePipe, MatTableModule, MatIconModule],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Review queue</h1>
        <span class="muted">{{ items().length }} waiting · most urgent due date first</span>
      </div>
      <table mat-table [dataSource]="items()">
        <ng-container matColumnDef="client">
          <th mat-header-cell *matHeaderCellDef>Client</th>
          <td mat-cell *matCellDef="let i"><strong>{{ i.clientName }}</strong><div class="muted small">{{ i.serviceCode }} · {{ i.taxYear }}</div></td>
        </ng-container>
        <ng-container matColumnDef="due">
          <th mat-header-cell *matHeaderCellDef>Due</th>
          <td mat-cell *matCellDef="let i" [class.overdue]="i.dueDate && i.dueDate < today">{{ i.dueDate ? (i.dueDate | date) : '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="preparer">
          <th mat-header-cell *matHeaderCellDef>Preparer</th>
          <td mat-cell *matCellDef="let i">{{ i.preparerName ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="round">
          <th mat-header-cell *matHeaderCellDef>Round</th>
          <td mat-cell *matCellDef="let i">
            {{ i.round }}
            @if (i.round > 1) { <span class="again">resubmitted</span> }
          </td>
        </ng-container>
        <ng-container matColumnDef="waiting">
          <th mat-header-cell *matHeaderCellDef>Waiting since</th>
          <td mat-cell *matCellDef="let i">{{ i.submittedAt | date: 'MMM d, h:mm a' }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns" class="link" (click)="open(row)" data-testid="queue-row"></tr>
        <tr class="mat-row" *matNoDataRow><td class="mat-cell muted empty" [attr.colspan]="columns.length">Nothing is waiting for review.</td></tr>
      </table>
    </div>
  `,
  styles: `
    .small { font-size: 12px; }
    .overdue { color: var(--mat-sys-error); font-weight: 500; }
    .again { margin-left: 6px; font-size: 11px; padding: 1px 6px; border-radius: 8px; background: #fff3cd; color: #6b4e00; }
    .link { cursor: pointer; }
    .link:hover { background: var(--mat-sys-surface-container); }
    .empty { padding: 16px; }
  `,
})
export class ReviewQueue {
  private readonly api = inject(ReviewApi);
  private readonly router = inject(Router);
  private readonly notify = inject(Notify);

  protected readonly columns = ['client', 'due', 'preparer', 'round', 'waiting'];
  protected readonly items = signal<ReviewQueueItem[]>([]);
  protected readonly today = new Date().toISOString().slice(0, 10);

  constructor() {
    this.api.queue().subscribe({ next: (list) => this.items.set(list), error: (e) => this.notify.error(e) });
  }

  protected open(item: ReviewQueueItem): void {
    this.router.navigate(['/engagements', item.engagementId]);
  }
}
