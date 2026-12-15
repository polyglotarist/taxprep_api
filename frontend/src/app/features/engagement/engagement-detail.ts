import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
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
import { ReviewApi } from '../../core/review-api';
import { Checklist, Engagement, EngagementStatus, Invoice, ReviewRound, STATUS_LABELS, StatusChange } from '../../core/models';
import { Notify } from '../../shared/notify';
import { StatusChip } from '../../shared/status-chip';
import { DocumentsPanel } from './documents-panel';
import { HistoryPanel } from './history-panel';
import { InvoicePanel } from './invoice-panel';
import { ReviewsPanel } from './reviews-panel';
import { MessagesPanel } from './messages-panel';
import { StatusDialog, StatusDialogData } from './status-dialog';

interface Detail {
  engagement: Engagement;
  checklist: Checklist;
  history: StatusChange[];
  invoice: Invoice | null;
  reviews: ReviewRound[];
}

/** Moves that send work backwards or stop it get a quieter button. */
const BACKWARD: EngagementStatus[] = ['CANCELED', 'AWAITING_DOCS', 'IN_PREP', 'REJECTED'];

@Component({
  selector: 'app-engagement-detail',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatTabsModule,
    MatSelectModule, MatSlideToggleModule, MatProgressBarModule, StatusChip, DocumentsPanel, InvoicePanel, HistoryPanel, ReviewsPanel, MessagesPanel, MatFormFieldModule, MatInputModule],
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
            @if (d.engagement.extensionFiled) {
              <span class="ext">extension</span>
              <div class="muted small">originally {{ d.engagement.originalDueDate | date: 'MMM d, y' }}</div>
            }
          </div>
          @if (d.engagement.extendsEngagementId) {
            <div><span class="label">Extends</span>
              <a [routerLink]="['/engagements', d.engagement.extendsEngagementId]" data-testid="extends-link">{{ d.engagement.extendsLabel }}</a></div>
          }
          @if (d.engagement.extensionEngagementId) {
            <div><span class="label">Extension</span>
              <a [routerLink]="['/engagements', d.engagement.extensionEngagementId]" data-testid="extension-link">{{ d.engagement.extensionLabel }}</a></div>
          }
          <div><span class="label">Quoted fee</span>{{ d.engagement.quotedFee | currency }}</div>
          @if (d.engagement.resultAmount !== null) {
            <div><span class="label">{{ d.engagement.resultAmount < 0 ? 'Tax owed' : 'Refund' }}</span>{{ abs(d.engagement.resultAmount) | currency }}
              @if (d.engagement.returnSignedAt) { <div class="muted small" data-testid="return-signed">signed {{ d.engagement.returnSignedAt | date: 'MMM d, y' }}</div> }
            </div>
          }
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
          @if (d.engagement.dueDate && canExtend() && open() && !d.engagement.extendsEngagementId) {
            <div>
              <mat-slide-toggle [ngModel]="d.engagement.extensionFiled" (ngModelChange)="extend($event)"
                                [disabled]="tooLate(d.engagement)" data-testid="extension-toggle">Extension filed</mat-slide-toggle>
              @if (tooLate(d.engagement)) {
                <div class="muted small">The original deadline has passed; an extension can't be filed now.</div>
              } @else if (d.engagement.extensionEngagementId && !d.engagement.extensionFiled) {
                <div class="muted small">Switches on by itself when the extension engagement is marked filed.</div>
              }
            </div>
          }
        </mat-card>

        @if (returned(); as r) {
          <div class="sent-back" data-testid="sent-back">
            <mat-icon>undo</mat-icon>
            <div><strong>Sent back by {{ r.reviewedBy }}</strong> in review round {{ r.round }}
              <p>{{ r.comments }}</p></div>
          </div>
        }

        @if (openRound(); as r) {
          <div class="review-box">
            <div><strong>Review round {{ r.round }}</strong> · submitted by {{ r.submittedBy }}</div>
            @if (canReview() && r.submittedBy !== me()) {
              <mat-form-field appearance="outline" subscriptSizing="dynamic" class="full">
                <mat-label>Comments for the preparer (required to send back)</mat-label>
                <textarea matInput rows="3" maxlength="2000" [(ngModel)]="reviewComments" data-testid="review-comments"></textarea>
              </mat-form-field>
              <div class="review-actions">
                <button mat-flat-button (click)="approve(d.engagement)" data-testid="approve"><mat-icon>check</mat-icon>Approve</button>
                <button mat-stroked-button [disabled]="!reviewComments.trim()" (click)="sendBack(d.engagement)" data-testid="send-back">
                  <mat-icon>undo</mat-icon>Send back</button>
              </div>
            } @else if (canReview()) {
              <p class="muted">You submitted this return, so another reviewer has to check it.</p>
            } @else {
              <p class="muted">Waiting for a reviewer.</p>
            }
          </div>
        }

        @if (d.engagement.needsReturnSignature && d.engagement.status === 'IN_PREP' && canExtend()) {
          <div class="review-box" data-testid="result-box">
            <div><strong>What does the return say?</strong> Needed before review. The client sees it and signs before filing.</div>
            <div class="result">
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>Result</mat-label>
                <mat-select [(ngModel)]="resultKind" data-testid="result-kind">
                  <mat-option value="refund">Refund</mat-option>
                  <mat-option value="owed">Tax owed</mat-option>
                </mat-select>
              </mat-form-field>
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>Amount</mat-label>
                <span matTextPrefix>$&nbsp;</span>
                <input matInput type="number" min="0" step="1" [(ngModel)]="resultAmount" data-testid="result-amount" />
              </mat-form-field>
              <button mat-stroked-button [disabled]="resultAmount === null || resultAmount < 0" (click)="saveResult(d.engagement)" data-testid="save-result">Save result</button>
            </div>
          </div>
        }

        @if (d.engagement.status === 'READY_TO_FILE' && d.engagement.needsReturnSignature && !d.engagement.returnSignedAt) {
          <div class="review-box" data-testid="waiting-signature">
            <div><strong>Waiting for the client's signature.</strong> They see the result in their portal and sign there. It can be filed after that.</div>
            @if (canRecordSignature()) {
              <div class="review-actions"><button mat-stroked-button (click)="paperSignature(d.engagement)" data-testid="paper-signature">Signed on paper</button></div>
            }
          </div>
        }

        @if (moves(d.engagement).length) {
          <div class="moves">
            <span class="muted">Next:</span>
            @for (s of moves(d.engagement); track s) {
              @if (isBackward(s)) {
                <button mat-stroked-button (click)="move(d.engagement, s)" [attr.data-testid]="'move-' + s">{{ labels[s] }}</button>
              } @else {
                <button mat-flat-button (click)="move(d.engagement, s)" [attr.data-testid]="'move-' + s">{{ labels[s] }}</button>
              }
            }
          </div>
        }

        <mat-tab-group animationDuration="0ms" class="tabs" [(selectedIndex)]="tabIndex">
          <mat-tab [label]="'Documents (' + d.checklist.percentComplete + '%)'">
            <app-documents-panel [checklist]="d.checklist" [open]="open()" (changed)="reload()" />
          </mat-tab>
          <mat-tab label="Invoice">
            <app-invoice-panel [invoice]="d.invoice" [engagementId]="d.engagement.id" [quotedFee]="d.engagement.quotedFee"
                               [open]="d.engagement.status !== 'CANCELED'" (changed)="reload()" />
          </mat-tab>
          <mat-tab label="Messages">
            <ng-template matTabContent>
              <app-messages-panel [engagementId]="d.engagement.id" />
            </ng-template>
          </mat-tab>
          <mat-tab [label]="'Reviews (' + d.reviews.length + ')'">
            <app-reviews-panel [rounds]="d.reviews" />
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
    .small { font-size: 12px; }
    .ext { margin-left: 6px; font-size: 11px; padding: 1px 6px; border-radius: 6px; background: var(--mat-sys-tertiary-container); }
    .moves { display: flex; gap: 8px; align-items: center; margin: 16px 0; flex-wrap: wrap; }
    .tabs { margin-top: 8px; }
    .review-box { margin: 16px 0; padding: 16px; border-radius: 12px; background: var(--mat-sys-primary-container); }
    .review-box .full { width: 100%; margin-top: 12px; }
    .result { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; margin-top: 12px; }
    .result mat-form-field { width: 160px; }
    .review-actions { display: flex; gap: 8px; margin-top: 8px; }
    .sent-back { display: flex; gap: 12px; margin: 16px 0; padding: 12px 16px; border-radius: 12px;
                 background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .sent-back p { margin: 4px 0 0; white-space: pre-wrap; }
    .error { color: var(--mat-sys-error); }
  `,
})
export class EngagementDetail {
  private readonly engagements = inject(EngagementApi);
  private readonly documents = inject(DocumentApi);
  private readonly invoices = inject(InvoiceApi);
  private readonly reviewApi = inject(ReviewApi);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(Notify);

  /** Route parameter, bound by withComponentInputBinding. */
  readonly id = input.required<string>();
  /** ?tab=messages opens the Messages tab (used by the inbox). */
  readonly tab = input<string>();
  protected tabIndex = 0;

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
  protected readonly canReview = computed(() => this.auth.hasAnyRole('ADMIN', 'REVIEWER'));
  protected readonly me = computed(() => this.auth.user()?.email ?? '');
  /** The round waiting for a decision, if the return is in review. */
  protected readonly openRound = computed(() => {
    const d = this.detail();
    return d?.engagement.status === 'IN_REVIEW' ? d.reviews.find((r) => r.decision === null) ?? null : null;
  });
  /** The reviewer's comments when the latest round sent the return back and it is in preparation again. */
  protected readonly returned = computed(() => {
    const d = this.detail();
    const last = d?.reviews.at(-1);
    return d?.engagement.status === 'IN_PREP' && last?.decision === 'RETURNED' ? last : null;
  });
  protected reviewComments = '';
  protected resultKind: 'refund' | 'owed' = 'refund';
  protected resultAmount: number | null = null;
  protected readonly canRecordSignature = computed(() => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER'));
  protected readonly canExtend = computed(() => this.auth.hasAnyRole('ADMIN', 'PREPARER'));

  constructor() {
    effect(() => {
      this.id();
      this.reload();
    });
    effect(() => {
      if (this.tab() === 'messages') this.tabIndex = 2;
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
      reviews: this.reviewApi.rounds(id),
    }).subscribe({
      next: (d) => {
        const amount = d.engagement.resultAmount;
        this.resultAmount = amount === null ? null : Math.abs(amount);
        this.resultKind = amount !== null && amount < 0 ? 'owed' : 'refund';
        this.detail.set(d);
        this.error.set(null);
      },
      error: (e) => this.error.set(e.status === 404 ? 'This engagement does not exist.' : 'Could not load the engagement.'),
    });
    if (this.canAssign()) {
      this.catalog.preparers().subscribe((list) => this.preparers.set(list));
    }
  }

  /** In review, only cancel is a plain move; approving and sending back go through the review box. */
  /** Past the original deadline and not extended yet: the switch can't turn on any more. */
  protected tooLate(e: Engagement): boolean {
    return !e.extensionFiled && !!e.originalDueDate && e.originalDueDate < new Date().toISOString().slice(0, 10);
  }

  protected moves(e: Engagement): EngagementStatus[] {
    if (e.status === 'IN_REVIEW') return e.allowedNextStatuses.filter((s) => s === 'CANCELED');
    // Offer only what the server will accept: review needs the result, filing needs the client's signature
    return e.allowedNextStatuses.filter((s) => !(e.needsReturnSignature
      && ((s === 'IN_REVIEW' && e.resultAmount === null) || (s === 'FILED' && !e.returnSignedAt))));
  }

  protected readonly abs = Math.abs;

  protected saveResult(e: Engagement): void {
    const amount = Number(this.resultAmount) * (this.resultKind === 'owed' ? -1 : 1);
    this.engagements.setResult(e.id, amount).subscribe({
      next: () => { this.notify.ok('Result saved'); this.reload(); },
      error: (err) => this.notify.error(err),
    });
  }

  protected paperSignature(e: Engagement): void {
    this.engagements.paperSignature(e.id).subscribe({
      next: () => { this.notify.ok('Signature recorded: ready to file'); this.reload(); },
      error: (err) => this.notify.error(err),
    });
  }

  protected approve(e: Engagement): void {
    this.reviewApi.approve(e.id, this.reviewComments.trim() || null).subscribe({
      next: () => { this.reviewComments = ''; this.notify.ok(e.needsReturnSignature ? 'Approved: waiting for the client to sign' : 'Approved: ready to file'); this.reload(); },
      error: (err) => this.notify.error(err),
    });
  }

  protected sendBack(e: Engagement): void {
    this.reviewApi.sendBack(e.id, this.reviewComments.trim()).subscribe({
      next: () => { this.reviewComments = ''; this.notify.ok('Sent back to the preparer'); this.reload(); },
      error: (err) => this.notify.error(err),
    });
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
