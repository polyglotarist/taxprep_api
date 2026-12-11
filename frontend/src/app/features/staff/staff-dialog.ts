import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Role, ROLE_LABELS, Staff } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { StaffApi } from '../../core/staff-api';

/** Add a staff login (no data) or edit one (pass it). Closes with the saved person. */
@Component({
  selector: 'app-staff-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>{{ staff ? 'Edit ' + (staff.fullName ?? staff.email) : 'Add staff' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" id="staff-form" (ngSubmit)="save()" class="col">
        <mat-form-field appearance="outline">
          <mat-label>Full name</mat-label>
          <input matInput formControlName="fullName" data-testid="staff-name" />
        </mat-form-field>
        @if (!staff) {
          <mat-form-field appearance="outline">
            <mat-label>Login email</mat-label>
            <input matInput type="email" formControlName="email" data-testid="staff-email" />
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label>Role</mat-label>
          <mat-select formControlName="role" data-testid="staff-role">
            @for (r of roles; track r) { <mat-option [value]="r">{{ roleLabels[r] }}</mat-option> }
          </mat-select>
        </mat-form-field>
        @if (form.controls.role.value === 'PREPARER') {
          <mat-form-field appearance="outline">
            <mat-label>Capacity (open returns)</mat-label>
            <input matInput type="number" min="0" max="500" formControlName="capacity" data-testid="staff-capacity" />
            <mat-hint>Leave empty or 0 for no limit</mat-hint>
          </mat-form-field>
        }
        @if (!staff) {
          <mat-form-field appearance="outline">
            <mat-label>First password</mat-label>
            <input matInput formControlName="password" autocomplete="new-password" data-testid="staff-password" />
            <mat-hint>At least 8 characters with a letter and a digit</mat-hint>
          </mat-form-field>
        }
      </form>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="staff-form" [disabled]="form.invalid || busy()" data-testid="save-staff">Save</button>
    </mat-dialog-actions>
  `,
  styles: `
    .col { display: flex; flex-direction: column; gap: 4px; min-width: min(380px, 75vw); padding-top: 8px; }
    .error { color: var(--mat-sys-error); }
  `,
})
export class StaffDialog {
  private readonly api = inject(StaffApi);
  private readonly ref = inject(MatDialogRef<StaffDialog, Staff>);
  protected readonly staff = inject<Staff | null>(MAT_DIALOG_DATA, { optional: true });
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly roles: Role[] = ['PREPARER', 'REVIEWER', 'FRONT_DESK', 'ADMIN'];
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    fullName: [this.staff?.fullName ?? '', [Validators.required, Validators.maxLength(100)]],
    email: [this.staff?.email ?? '', this.staff ? [] : [Validators.required, Validators.email]],
    role: [(this.staff?.role ?? 'PREPARER') as Role, Validators.required],
    capacity: [this.staff?.capacity ?? (this.staff ? null : 25) as number | null, [Validators.min(0), Validators.max(500)]],
    password: ['', this.staff ? [] : [Validators.required, Validators.minLength(8), Validators.pattern(/^(?=.*[A-Za-z])(?=.*\d).+$/)]],
  });

  protected save(): void {
    const v = this.form.getRawValue();
    const capacity = v.role === 'PREPARER' ? (v.capacity ? Number(v.capacity) : null) : null;
    this.busy.set(true);
    const call = this.staff
      ? this.api.update(this.staff.id, { fullName: v.fullName.trim(), role: v.role, capacity: capacity ?? 0 })
      : this.api.create({ email: v.email.trim(), fullName: v.fullName.trim(), role: v.role, password: v.password, capacity });
    call.subscribe({
      next: (saved) => this.ref.close(saved),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
