import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatTableModule } from '@angular/material/table';
import { Router } from '@angular/router';
import { MessageApi } from '../../core/message-api';
import { InboxItem } from '../../core/models';
import { Notify } from '../../shared/notify';

@Component({
  selector: 'app-inbox',
  imports: [DatePipe, MatTableModule],
  template: `
    <div class="page">
      <div class="page-header"><h1>Messages</h1><span class="muted">Unread messages from clients, newest first</span></div>
      <table mat-table [dataSource]="items()">
        <ng-container matColumnDef="client">
          <th mat-header-cell *matHeaderCellDef>Client</th>
          <td mat-cell *matCellDef="let i"><strong>{{ i.clientName }}</strong><div class="muted small">{{ i.serviceCode }} · {{ i.taxYear }}</div></td>
        </ng-container>
        <ng-container matColumnDef="preparer">
          <th mat-header-cell *matHeaderCellDef>Preparer</th>
          <td mat-cell *matCellDef="let i">{{ i.preparerName ?? '—' }}</td>
        </ng-container>
        <ng-container matColumnDef="unread">
          <th mat-header-cell *matHeaderCellDef>Unread</th>
          <td mat-cell *matCellDef="let i"><span class="badge">{{ i.unread }}</span></td>
        </ng-container>
        <ng-container matColumnDef="last">
          <th mat-header-cell *matHeaderCellDef>Last message</th>
          <td mat-cell *matCellDef="let i">{{ i.lastMessageAt | date: 'MMM d, h:mm a' }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns" class="link" (click)="open(row)" data-testid="inbox-row"></tr>
        <tr class="mat-row" *matNoDataRow><td class="mat-cell muted empty" [attr.colspan]="columns.length">All caught up.</td></tr>
      </table>
    </div>
  `,
  styles: `
    .small { font-size: 12px; }
    .badge { display: inline-block; min-width: 20px; text-align: center; padding: 0 6px; border-radius: 10px;
             background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); font-size: 12px; }
    .link { cursor: pointer; }
    .link:hover { background: var(--mat-sys-surface-container); }
    .empty { padding: 16px; }
  `,
})
export class Inbox {
  private readonly api = inject(MessageApi);
  private readonly router = inject(Router);
  private readonly notify = inject(Notify);

  protected readonly columns = ['client', 'preparer', 'unread', 'last'];
  protected readonly items = signal<InboxItem[]>([]);

  constructor() {
    this.api.inbox().subscribe({ next: (list) => this.items.set(list), error: (e) => this.notify.error(e) });
  }

  protected open(item: InboxItem): void {
    this.router.navigate(['/engagements', item.engagementId], { queryParams: { tab: 'messages' } });
  }
}
