import { TitleCasePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { AuthService } from '../../core/auth.service';
import { DocumentApi, ReviewDecision } from '../../core/document-api';
import { Checklist, DOCUMENT_TYPE_LABELS, DocumentType, EngagementDocument } from '../../core/models';
import { Notify } from '../../shared/notify';
import { DemoInfoService } from '../../core/demo-info';


@Component({
  selector: 'app-documents-panel',
  imports: [TitleCasePipe, FormsModule, MatButtonModule, MatIconModule, MatProgressBarModule, MatTooltipModule,
    MatFormFieldModule, MatInputModule, MatSelectModule, MatCheckboxModule],
  template: `
    <div class="progress">
      <span><strong>{{ checklist().requiredDone }} of {{ checklist().requiredCount }}</strong> required documents done</span>
      <mat-progress-bar mode="determinate" [value]="checklist().percentComplete" />
      <span class="pct">{{ checklist().percentComplete }}%</span>
    </div>

    <input #picker type="file" accept="application/pdf,image/jpeg,image/png" hidden (change)="upload($event)" />

    <div class="items">
      @for (d of checklist().items; track d.id) {
        <div class="item" [class]="'s-' + d.status" data-testid="document-row">
          <mat-icon class="state">{{ icon(d) }}</mat-icon>
          <div class="body">
            <div class="title">
              {{ typeLabels[d.documentType] }}
              @if (!d.required) { <span class="optional">optional</span> }
            </div>
            <div class="muted small">{{ d.description }}</div>
            @if (d.fileName) {
              <button class="file" mat-button (click)="docs.download(d)" [matTooltip]="'Uploaded by ' + d.uploadedBy">
                <mat-icon>attach_file</mat-icon>{{ d.fileName }} · {{ size(d.sizeBytes) }}
              </button>
            }
            @if (d.status === 'REJECTED') { <div class="reason">Rejected: {{ d.rejectionReason }}</div> }
            @if (d.status === 'WAIVED' && d.rejectionReason) { <div class="muted small">Waived: {{ d.rejectionReason }}</div> }
            @if (rejecting() === d.id) {
              <div class="reject-form">
                <mat-form-field appearance="outline" subscriptSizing="dynamic" class="grow">
                  <mat-label>Reason for the client</mat-label>
                  <input matInput [(ngModel)]="reason" maxlength="500" data-testid="reject-reason" />
                </mat-form-field>
                <button mat-flat-button [disabled]="!reason.trim()" (click)="review(d, 'REJECT', reason)" data-testid="confirm-reject">Reject</button>
                <button mat-button (click)="rejecting.set(null)">Cancel</button>
              </div>
            }
          </div>
          <div class="status">{{ d.status | titlecase }}</div>
          @if (open()) {
            <div class="actions">
              @if (canUpload() && (d.status === 'REQUESTED' || d.status === 'REJECTED')) {
                <button mat-stroked-button (click)="pick(d, picker)" data-testid="upload"><mat-icon>upload</mat-icon>Upload</button>
              }
              @if (canReview() && d.status === 'RECEIVED') {
                <button mat-flat-button (click)="review(d, 'ACCEPT', null)" data-testid="accept">Accept</button>
                <button mat-stroked-button (click)="startReject(d)" data-testid="reject">Reject</button>
              }
              @if (canReview() && (d.status === 'REQUESTED' || d.status === 'REJECTED')) {
                <button mat-button (click)="review(d, 'WAIVE', 'Not needed this year')" matTooltip="Not needed this year" data-testid="waive">Waive</button>
              }
            </div>
          }
        </div>
      }
    </div>

    @if (open() && canUpload()) {
      <form class="add" (ngSubmit)="addItem()">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Type</mat-label>
          <mat-select [(ngModel)]="newType" name="type">
            @for (t of types; track t) { <mat-option [value]="t">{{ typeLabels[t] }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="grow">
          <mat-label>Ask the client for…</mat-label>
          <input matInput [(ngModel)]="newDescription" name="description" maxlength="200" />
        </mat-form-field>
        <mat-checkbox [(ngModel)]="newRequired" name="required">Required</mat-checkbox>
        <button mat-stroked-button type="submit" [disabled]="!newDescription.trim()">Add</button>
      </form>
    }
  `,
  styles: `
    .progress { display: flex; align-items: center; gap: 12px; margin: 8px 0 16px; }
    .progress mat-progress-bar { flex: 1; }
    .pct { font-weight: 500; width: 40px; text-align: right; }
    .item { display: flex; gap: 12px; align-items: flex-start; padding: 12px 0; border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .body { flex: 1; min-width: 0; }
    .title { font-weight: 500; }
    .optional { font-size: 11px; font-weight: 400; margin-left: 6px; padding: 0 6px; border-radius: 8px; background: var(--mat-sys-surface-container-high); }
    .small { font-size: 12px; }
    .file { margin-left: -12px; }
    .reason { color: var(--mat-sys-error); font-size: 13px; }
    .status { width: 90px; font-size: 13px; }
    .actions { display: flex; gap: 6px; flex-wrap: wrap; justify-content: flex-end; width: 260px; }
    .state { color: var(--mat-sys-outline); }
    .s-ACCEPTED .state, .s-WAIVED .state { color: #2e7d32; }
    .s-RECEIVED .state { color: var(--mat-sys-primary); }
    .s-REJECTED .state { color: var(--mat-sys-error); }
    .reject-form, .add { display: flex; gap: 8px; align-items: center; margin-top: 8px; }
    .add { margin-top: 16px; }
    .grow { flex: 1; }
    @media (max-width: 599px) {
      .item { flex-wrap: wrap; row-gap: 6px; }
      .body { flex-basis: calc(100% - 36px); }
      .status { width: auto; margin-left: 36px; }
      .actions { width: auto; flex: 1; justify-content: flex-end; }
      .reject-form, .add { flex-wrap: wrap; }
    }
  `,
})
export class DocumentsPanel {
  protected readonly docs = inject(DocumentApi);
  private readonly auth = inject(AuthService);
  private readonly notify = inject(Notify);
  /** Upload limit from the server (smaller on the public demo). */
  protected readonly limits = inject(DemoInfoService);

  readonly checklist = input.required<Checklist>();
  /** False once the engagement is filed or canceled: nothing can change. */
  readonly open = input(true);
  readonly changed = output<void>();

  protected readonly typeLabels = DOCUMENT_TYPE_LABELS;
  protected readonly types = Object.keys(DOCUMENT_TYPE_LABELS) as DocumentType[];
  protected readonly rejecting = signal<number | null>(null);
  protected reason = '';
  protected newType: DocumentType = 'OTHER';
  protected newDescription = '';
  protected newRequired = true;
  private target: EngagementDocument | null = null;

  protected canUpload = () => this.auth.hasAnyRole('ADMIN', 'FRONT_DESK', 'PREPARER');
  protected canReview = () => this.auth.hasAnyRole('ADMIN', 'PREPARER', 'REVIEWER');

  protected icon(d: EngagementDocument): string {
    return { REQUESTED: 'radio_button_unchecked', RECEIVED: 'pending', ACCEPTED: 'check_circle', REJECTED: 'cancel', WAIVED: 'do_not_disturb_on' }[d.status];
  }

  protected size(bytes: number | null): string {
    if (bytes === null) return '';
    return bytes < 1024 ? `${bytes} B` : bytes < 1024 * 1024 ? `${Math.round(bytes / 1024)} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  }

  protected pick(d: EngagementDocument, picker: HTMLInputElement): void {
    this.target = d;
    picker.value = '';
    picker.click();
  }

  protected upload(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    const d = this.target;
    if (!file || !d) return;
    if (file.size > this.limits.maxUploadMb() * 1024 * 1024) {
      this.notify.error({ error: { detail: `Files can be at most ${this.limits.maxUploadMb()} MB` } });
      return;
    }
    this.docs.upload(d.id, file).subscribe({
      next: () => { this.notify.ok('File uploaded'); this.changed.emit(); },
      error: (e) => this.notify.error(e),
    });
  }

  protected startReject(d: EngagementDocument): void {
    this.reason = '';
    this.rejecting.set(d.id);
  }

  protected review(d: EngagementDocument, decision: ReviewDecision, reason: string | null): void {
    this.docs.review(d.id, decision, reason?.trim() || null).subscribe({
      next: () => { this.rejecting.set(null); this.changed.emit(); },
      error: (e) => this.notify.error(e),
    });
  }

  protected addItem(): void {
    const engagementId = this.checklist().engagementId;
    this.docs.addItem(engagementId, this.newType, this.newDescription.trim(), this.newRequired).subscribe({
      next: () => { this.newDescription = ''; this.notify.ok('Document requested'); this.changed.emit(); },
      error: (e) => this.notify.error(e),
    });
  }
}
