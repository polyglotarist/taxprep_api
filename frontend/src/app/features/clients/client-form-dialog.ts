import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ClientApi } from '../../core/client-api';
import { Client, ClientRequest, ClientType } from '../../core/models';
import { problemMessage } from '../../core/problem';

/** Create a client (no data) or edit one (pass the client). Closes with the saved client. */
@Component({
  selector: 'app-client-form-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatButtonToggleModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>{{ client ? 'Edit client' : 'New client' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="grid" id="client-form" (ngSubmit)="save()">
        <mat-button-toggle-group formControlName="clientType" class="span2" hideSingleSelectionIndicator>
          <mat-button-toggle value="INDIVIDUAL">Individual</mat-button-toggle>
          <mat-button-toggle value="BUSINESS">Business</mat-button-toggle>
        </mat-button-toggle-group>
        @if (isBusiness()) {
          <mat-form-field appearance="outline" class="span2">
            <mat-label>Business name</mat-label>
            <input matInput formControlName="businessName" data-testid="businessName" />
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label>{{ isBusiness() ? 'Contact first name' : 'First name' }}</mat-label>
          <input matInput formControlName="firstName" data-testid="firstName" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ isBusiness() ? 'Contact last name' : 'Last name' }}</mat-label>
          <input matInput formControlName="lastName" data-testid="lastName" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" data-testid="clientEmail" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Phone</mat-label>
          <input matInput formControlName="phone" />
        </mat-form-field>
        <mat-form-field appearance="outline" class="span2">
          <mat-label>Street</mat-label>
          <input matInput formControlName="street" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>City</mat-label>
          <input matInput formControlName="city" />
        </mat-form-field>
        <div class="pair">
          <mat-form-field appearance="outline">
            <mat-label>State</mat-label>
            <input matInput formControlName="state" maxlength="2" placeholder="FL" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>ZIP</mat-label>
            <input matInput formControlName="zip" maxlength="10" />
          </mat-form-field>
        </div>
        @if (!isBusiness()) {
          <mat-form-field appearance="outline">
            <mat-label>Filing status</mat-label>
            <mat-select formControlName="filingStatus">
              <mat-option [value]="null">Not set</mat-option>
              <mat-option value="SINGLE">Single</mat-option>
              <mat-option value="MARRIED_FILING_JOINTLY">Married filing jointly</mat-option>
              <mat-option value="MARRIED_FILING_SEPARATELY">Married filing separately</mat-option>
              <mat-option value="HEAD_OF_HOUSEHOLD">Head of household</mat-option>
              <mat-option value="QUALIFYING_SURVIVING_SPOUSE">Qualifying surviving spouse</mat-option>
            </mat-select>
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label>Last 4 of {{ isBusiness() ? 'EIN' : 'SSN' }}</mat-label>
          <input matInput formControlName="taxIdLast4" maxlength="4" inputmode="numeric" data-testid="taxIdLast4" />
          <mat-hint>{{ client?.maskedTaxId ? 'On file: ' + client?.maskedTaxId + '. Leave blank to keep it.' : 'Never the full number.' }}</mat-hint>
        </mat-form-field>
        <mat-form-field appearance="outline" class="span2">
          <mat-label>Notes</mat-label>
          <textarea matInput formControlName="notes" rows="2" maxlength="1000"></textarea>
        </mat-form-field>
      </form>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="client-form" [disabled]="form.invalid || busy()" data-testid="save-client">Save</button>
    </mat-dialog-actions>
  `,
  styles: `
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 12px; padding-top: 8px; }
    @media (max-width: 599px) { .grid { grid-template-columns: 1fr; } }
    .span2 { grid-column: 1 / -1; margin-bottom: 12px; }
    .pair { display: grid; grid-template-columns: 80px 1fr; gap: 12px; }
    .error { color: var(--mat-sys-error); }
  `,
})
export class ClientFormDialog {
  private readonly api = inject(ClientApi);
  private readonly ref = inject(MatDialogRef<ClientFormDialog, Client>);
  protected readonly client = inject<Client | null>(MAT_DIALOG_DATA, { optional: true });
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    clientType: ['INDIVIDUAL' as ClientType],
    businessName: [''],
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    street: [''],
    city: [''],
    state: ['', Validators.pattern(/^[A-Za-z]{2}$/)],
    zip: ['', Validators.pattern(/^\d{5}(-\d{4})?$/)],
    filingStatus: [null as string | null],
    taxIdLast4: ['', Validators.pattern(/^\d{4}$/)],
    notes: [''],
  });

  constructor() {
    if (this.client) {
      const c = this.client;
      this.form.patchValue({ ...c, businessName: c.businessName ?? '', phone: c.phone ?? '', street: c.street ?? '',
        city: c.city ?? '', state: c.state ?? '', zip: c.zip ?? '', notes: c.notes ?? '', taxIdLast4: '' });
    }
  }

  protected isBusiness(): boolean {
    return this.form.controls.clientType.value === 'BUSINESS';
  }

  protected save(): void {
    const v = this.form.getRawValue();
    if (this.isBusiness() && !v.businessName.trim()) {
      this.error.set('Business name is required for business clients.');
      return;
    }
    const blank = (s: string) => (s.trim() ? s.trim() : null);
    const body: ClientRequest = {
      clientType: v.clientType, businessName: blank(v.businessName), firstName: v.firstName.trim(), lastName: v.lastName.trim(),
      email: v.email.trim(), phone: blank(v.phone), street: blank(v.street), city: blank(v.city),
      state: v.state ? v.state.toUpperCase() : null, zip: blank(v.zip), filingStatus: v.filingStatus, notes: blank(v.notes),
      // Blank on edit means "keep the digits on file": the API never sends them to the browser.
      taxIdLast4: blank(v.taxIdLast4),
    };
    this.busy.set(true);
    const call = this.client ? this.api.update(this.client.id, body) : this.api.create(body);
    call.subscribe({
      next: (saved) => this.ref.close(saved),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
