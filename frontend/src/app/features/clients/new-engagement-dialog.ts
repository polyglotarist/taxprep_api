import { CurrencyPipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { CatalogApi } from '../../core/catalog-api';
import { staffLabel } from '../../core/models';
import { EngagementApi } from '../../core/engagement-api';
import { Client, Engagement, EXTENSION_FOR } from '../../core/models';
import { problemMessage } from '../../core/problem';

@Component({
  selector: 'app-new-engagement-dialog',
  imports: [CurrencyPipe, ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>New engagement for {{ client.displayName }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" id="engagement-form" (ngSubmit)="save()" class="col">
        <mat-form-field appearance="outline">
          <mat-label>Service</mat-label>
          <mat-select formControlName="serviceId" data-testid="service">
            @for (s of services(); track s.id) {
              <mat-option [value]="s.id">{{ s.code }} · {{ s.name }} · {{ s.baseFee | currency }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Tax year</mat-label>
          <mat-select formControlName="taxYear" data-testid="taxYear">
            @for (y of years; track y) { <mat-option [value]="y">{{ y }}</mat-option> }
          </mat-select>
        </mat-form-field>
        @if (extensionOf().length) {
          <mat-form-field appearance="outline">
            <mat-label>Which return does this extend?</mat-label>
            <mat-select formControlName="extendsEngagementId" data-testid="extends">
              @for (e of extendable(); track e.id) {
                <mat-option [value]="e.id">{{ e.serviceCode }} · {{ e.taxYear }} · due {{ e.dueDate }}</mat-option>
              }
            </mat-select>
            @if (!extendable().length) {
              <mat-hint class="warn">No open {{ extensionOf().join(' / ') }} for {{ form.controls.taxYear.value }}. Open the return first.</mat-hint>
            } @else {
              <mat-hint>Filing this extension moves that return's due date six months.</mat-hint>
            }
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label>Preparer</mat-label>
          <mat-select formControlName="preparerId">
            <mat-option [value]="null">Assign later</mat-option>
            @for (p of preparers(); track p.id) { <mat-option [value]="p.id">{{ label(p) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Notes</mat-label>
          <textarea matInput formControlName="notes" rows="2" maxlength="1000"></textarea>
        </mat-form-field>
      </form>
      <p class="muted small">Starts as a draft with the catalog fee. The document checklist is created from the service.</p>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="engagement-form" [disabled]="form.invalid || busy()" data-testid="save-engagement">Open engagement</button>
    </mat-dialog-actions>
  `,
  styles: `
    .col { display: flex; flex-direction: column; min-width: min(420px, 75vw); padding-top: 8px; }
    .small { font-size: 12px; }
    .error { color: var(--mat-sys-error); }
    .warn { color: var(--mat-sys-error); }
  `,
})
export class NewEngagementDialog {
  private readonly api = inject(EngagementApi);
  private readonly engagementApi = this.api;
  private readonly ref = inject(MatDialogRef<NewEngagementDialog, Engagement>);
  private readonly catalog = inject(CatalogApi);
  protected readonly client = inject<Client>(MAT_DIALOG_DATA);
  protected readonly services = toSignal(this.catalog.activeServices$, { initialValue: [] });
  protected readonly preparers = toSignal(this.catalog.preparers(), { initialValue: [] });
  protected readonly label = staffLabel;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly thisYear = new Date().getFullYear();
  protected readonly years = [this.thisYear, this.thisYear - 1, this.thisYear - 2, this.thisYear - 3];

  protected readonly form = inject(NonNullableFormBuilder).group({
    serviceId: [null as number | null, Validators.required],
    taxYear: [this.thisYear, Validators.required],
    preparerId: [null as number | null],
    notes: [''],
    extendsEngagementId: [null as number | null],
  });

  private readonly clientEngagements = signal<Engagement[]>([]);
  private readonly serviceId = toSignal(this.form.controls.serviceId.valueChanges, { initialValue: null });
  private readonly year = toSignal(this.form.controls.taxYear.valueChanges, { initialValue: this.thisYear });
  /** The return codes the chosen service can extend; empty for ordinary services. */
  protected readonly extensionOf = computed(() => {
    const code = this.services().find((s) => s.id === this.serviceId())?.code;
    return code ? EXTENSION_FOR[code] ?? [] : [];
  });
  protected readonly extendable = computed(() => this.clientEngagements().filter((e) =>
    this.extensionOf().includes(e.serviceCode) && e.taxYear === this.year()
    && !['FILED', 'ACCEPTED', 'CANCELED'].includes(e.status) && !e.extensionFiled));

  constructor() {
    this.engagementApi.list({ clientId: this.client.id }).subscribe((p) => this.clientEngagements.set(p.content));
    effect(() => {
      const needed = this.extensionOf().length > 0;
      const control = this.form.controls.extendsEngagementId;
      control.setValidators(needed ? Validators.required : null);
      if (!needed) control.setValue(null);
      control.updateValueAndValidity();
    });
  }

  protected save(): void {
    const v = this.form.getRawValue();
    this.busy.set(true);
    this.api.create({ clientId: this.client.id, serviceId: v.serviceId!, taxYear: v.taxYear, preparerId: v.preparerId,
      notes: v.notes.trim() || null, extendsEngagementId: v.extendsEngagementId }).subscribe({
      next: (created) => this.ref.close(created),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
