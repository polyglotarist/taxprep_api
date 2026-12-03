import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTabsModule } from '@angular/material/tabs';
import { RouterLink } from '@angular/router';
import { forkJoin, map } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { CatalogApi } from '../../core/catalog-api';
import { Staff, staffLabel } from '../../core/models';
import { DocumentApi } from '../../core/document-api';
import { EngagementApi } from '../../core/engagement-api';
import { InvoiceApi } from '../../core/invoice-api';
import { Checklist, Engagement, EngagementStatus, Invoice, STATUS_LABELS, StatusChange } from '../../core/models';
import { Notify } from '../../shared/notify';
import { StatusChip } from '../../shared/status-chip';
import { DocumentsPanel } from './documents-panel';
import { HistoryPanel } from './history-panel';
import { InvoicePanel } from './invoice-panel';
import { StatusDialog, StatusDialogData } from './status-dialog';

interface Detail {
  engagement: Engagement;
  checklist: Checklist;
  history: StatusChange[];
  invoice: Invoice | null;
}

/** Moves that send work backwards or stop it get a quieter button. */
const BACKWARD: EngagementStatus[] = ['CANCELED', 'AWAITING_DOCS', 'IN_PREP', 'REJECTED'];

@Component({
  selector: 'app-engagement-detail',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatTabsModule,
    MatSelectModule, MatSlideToggleModule, MatProgressBarModule, StatusChip, DocumentsPanel, InvoicePanel, HistoryPanel],
  template: `
    <div class="page">
      @if (!detail() && !error()) { <mat-progress-bar mode="indeterminate" /> }
      @if (error(); as e) { <p class="error" role="alert">{{ e }}</p> }
      @if (detail(); as d) {
        <a mat-button routerLink="/board"><mat-icon>arrow_back</mat-icon>Board</a>
        <div class="page-header">
          <div class="title">
            <h1>
              <a [routerLink]="['/clients', d.engagement.clientId]">{{ d.engagement.clientName }}</a>
              · {{ d.engagement.serviceCode }} · {{ d.engagement.taxYear }}
            </h1>
            <div class="muted">{{ d.engagement.serviceName }}</div>
          </div>
          <app-status-chip [status]="d.engagement.status" data-testid="status" />
        </div>

        <mat-card appearance="outlined" class="facts">
          <div><span class="label">Due</span>
            {{ d.engagement.dueDate ? (d.engagement.dueDate | date: 'MMM d, y') : 'No filing deadline' }}
            @if (d.engagement.extensionFiled) { <span class="ext">extension</span> }
          </div>
          <div><span class="label">Quoted fee</span>{{ d.engagement.quotedFee | currency }}</div>
          <div><span class="label">Preparer</span>
            @if (canAssign() && open()) {
              <mat-select class="preparer" [ngModel]="d.engagement.preparerId" (ngModelChange)="assign($event)"
                          placeholder="Assign…" data-testid="preparer">
                @for (p of preparers(); track p.id) { <mat-option [value]="p.id">{{ label(p) }}</mat-option> }
              </mat-select>
            } @else {
              {{ d.engagement.preparerName ?? 'Unassigned' }}
            }
          </div>
          @if (d.engagement.dueDate && canExtend() && open()) {
            <mat-slide-toggle [ngModel]="d.engagement.extensionFiled" (ngModelChange)="extend($event)">Extension filed</mat-slide-toggle>
          }
        </mat-card>

        @if (d.engagement.allowedNextStatuses.length) {
          <div class="moves">
            <span class="muted">Next:</span>
            @for (s of d.engagement.allowedNextStatuses; track s) {
              @if (isBackward(s)) {
                <button mat-stroked-button (click)="move(d.engagement, s)" [attr.data-testid]="'move-' + s">{{ labels[s] }}</button>
              } @else {
                <button mat-flat-button (click)="move(d.engagement, s)" [attr.data-testid]="'move-' + s">{{ labels[s] }}</button>
              }
            }
          </div>
        }

        <mat-tab-group animationDuration="0ms" class="tabs">
          <mat-tab [label]="'Documents (' + d.checklist.percentComplete + '%)'">
            <app-documents-panel [checklist]="d.checklist" [open]="open()" (changed)="reload()" />
          </mat-tab>
          <mat-tab label="Invoice">
            <app-invoice-panel [invoice]="d.invoice" [engagementId]="d.engagement.id" [quotedFee]="d.engagement.quotedFee"
                               [open]="d.engagement.status !== 'CANCELED'" (changed)="reload()" />
          </mat-tab>
          <mat-tab [label]="'History (' + d.history.length + ')'">
            <app-history-panel [history]="d.history" />
          </mat-tab>
        </mat-tab-group>
      }
    </div>
  `,
  styles: `
    .title { flex: 1; }
    .title h1 a { color: inherit; text-decoration: none; }
    .title h1 a:hover { text-decoration: underline; }
    .facts { display: flex; flex-direction: row; flex-wrap: wrap; gap: 32px; align-items: center; padding: 16px 20px; }
    .label { display: block; font: var(--mat-sys-label-small); color: var(--mat-sys-on-surface-variant); text-transform: uppercase; }
    .preparer { width: 240px; }
    .ext { margin-left: 6px; font-size: 11px; padding: 1px 6px; border-radius: 6px; background: var(--mat-sys-tertiary-container); }
    .moves { display: flex; gap: 8px; align-items: center; margin: 16px 0; flex-wrap: wrap; }
    .tabs { margin-top: 8px; }
    .error { color: var(--mat-sys-error); }
  `,
})
export class EngagementDetail {
  private readonly engagements = inject(EngagementApi);
  private readonly documents = inject(DocumentApi);
  private readonly invoices = inject(InvoiceApi);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(Notify);

  /** Route parameter, bound by withComponentInputBinding. */
  readonly id = input.required<string>();

  protected readonly labels = STATUS_LABELS;
  protected readonly detail = signal<Detail | null>(null);
  protected readonly error = signal<string | null>(null);
  private readonly catalog = inject(CatalogApi);
  /** Reloaded with the page, so the workload numbers stay current after an assignment. */
  protected readonly preparers = signal<Staff[]>([]);
  protected readonly label = staffLabel;

  protected readonly open = computed(() => {
    const status = this.detail()?.engagement.status;
    return status !== undefined && !['FILED', 'ACCEPTED', 'CANCELED'].includes(status);
  });
  protected readonly canAssign = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK'));
  protected readonly canExtend = computed(() => this.auth.hasAnyRole('ADMIN', 'PREPARER'));

  constructor() {
    effect(() => {
      this.id();
      this.reload();
    });
  }

  reload(): void {
    const id = Number(this.id());
    forkJoin({
      engagement: this.engagements.get(id),
      checklist: this.documents.checklist(id),
      history: this.engagements.history(id),
      invoice: this.invoices.list({ engagementId: id }).pipe(
        map((page) => page.content.find((i) => i.status !== 'VOID') ?? null),
      ),
    }).subscribe({
      next: (d) => { this.detail.set(d); this.error.set(null); },
      error: (e) => this.error.set(e.status === 404 ? 'This engagement does not exist.' : 'Could not load the engagement.'),
    });
    if (this.canAssign()) {
      this.catalog.preparers().subscribe((list) => this.preparers.set(list));
    }
  }

  protected isBackward(s: EngagementStatus): boolean {
    return BACKWARD.includes(s) && s !== this.forwardOf(this.detail()!.engagement.status);
  }

  /** The "main" next step for a status: REJECTED → IN_PREP is forward work, not a send-back. */
  private forwardOf(from: EngagementStatus): EngagementStatus | null {
    return from === 'REJECTED' ? 'IN_PREP' : from === 'IN_PREP' ? 'IN_REVIEW' : null;
  }

  protected move(e: Engagement, to: EngagementStatus): void {
    this.dialog.open<StatusDialog, StatusDialogData, string>(StatusDialog, { data: { from: e.status, to }, width: '440px' })
      .afterClosed().subscribe((note) => {
        if (note === undefined) return;
        this.engagements.changeStatus(e.id, to, note || null).subscribe({
          next: () => { this.notify.ok(`Moved to ${STATUS_LABELS[to]}`); this.reload(); },
          error: (err) => this.notify.error(err),
        });
      });
  }

  protected assign(preparerId: number): void {
    this.engagements.assignPreparer(Number(this.id()), preparerId).subscribe({
      next: () => { this.notify.ok('Preparer assigned'); this.reload(); },
      error: (e) => { this.notify.error(e); this.reload(); },
    });
  }

  protected extend(on: boolean): void {
    this.engagements.setExtension(Number(this.id()), on).subscribe({
      next: () => { this.notify.ok(on ? 'Extension recorded, due date moved' : 'Extension removed'); this.reload(); },
      error: (e) => { this.notify.error(e); this.reload(); },
    });
  }
}
