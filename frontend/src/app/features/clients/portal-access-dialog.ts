import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ClientApi } from '../../core/client-api';
import { Client } from '../../core/models';
import { problemMessage } from '../../core/problem';

/** Staff set the client's login email and a first password, then hand them over. Closes with the updated client. */
@Component({
  selector: 'app-portal-access-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>{{ client.portalEmail ? 'Reset portal password' : 'Give portal access' }}</h2>
    <mat-dialog-content>
      <p class="muted">{{ client.displayName }} will sign in with this email and password to see their returns, sign the
        engagement letter and upload documents. TaxPrep does not send emails: give the password to the client yourself.</p>
      <form [formGroup]="form" id="portal-form" (ngSubmit)="save()" class="col">
        <mat-form-field appearance="outline">
          <mat-label>Login email</mat-label>
          <input matInput type="email" formControlName="email" data-testid="portal-email" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>First password</mat-label>
          <input matInput type="text" formControlName="password" autocomplete="new-password" data-testid="portal-password" />
          <mat-hint>At least 8 characters with a letter and a digit</mat-hint>
        </mat-form-field>
      </form>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="portal-form" [disabled]="form.invalid || busy()" data-testid="save-portal">Save</button>
    </mat-dialog-actions>
  `,
  styles: `
    .col { display: flex; flex-direction: column; gap: 8px; min-width: min(400px, 75vw); }
    .error { color: var(--mat-sys-error); }
  `,
})
export class PortalAccessDialog {
  private readonly api = inject(ClientApi);
  private readonly ref = inject(MatDialogRef<PortalAccessDialog, Client>);
  protected readonly client = inject<Client>(MAT_DIALOG_DATA);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: [this.client.portalEmail ?? this.client.email, [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72), Validators.pattern(/^(?=.*[A-Za-z])(?=.*\d).+$/)]],
  });

  protected save(): void {
    const { email, password } = this.form.getRawValue();
    this.busy.set(true);
    this.api.grantPortalAccess(this.client.id, email.trim(), password).subscribe({
      next: (updated) => this.ref.close(updated),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
