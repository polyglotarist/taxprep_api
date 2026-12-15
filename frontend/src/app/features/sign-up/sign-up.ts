import { Component, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { DemoInfoService } from '../../core/demo-info';
import { ClientType } from '../../core/models';
import { problemMessage } from '../../core/problem';

@Component({
  selector: 'app-sign-up',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatButtonToggleModule, MatCardModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressBarModule],
  template: `
    <div class="wrap">
      <mat-card class="card" appearance="outlined">
        @if (busy()) { <mat-progress-bar mode="indeterminate" /> }
        <mat-card-content>
          <a mat-button routerLink="/" class="back"><mat-icon>arrow_back</mat-icon>Home</a>
          <h1>Create your account</h1>
          <p class="muted">Next, you tell us what you need and we reply with a price. No payment now.</p>
          <form [formGroup]="form" (ngSubmit)="submit()">
            <mat-button-toggle-group [value]="type()" (change)="setType($event.value)" aria-label="Who is this for?" hideSingleSelectionIndicator>
              <mat-button-toggle value="INDIVIDUAL">For myself</mat-button-toggle>
              <mat-button-toggle value="BUSINESS" data-testid="su-business">For my business</mat-button-toggle>
            </mat-button-toggle-group>
            @if (type() === 'BUSINESS') {
              <mat-form-field appearance="outline">
                <mat-label>Business name</mat-label>
                <input matInput formControlName="businessName" autocomplete="organization" data-testid="su-business-name" />
              </mat-form-field>
            }
            <div class="two">
              <mat-form-field appearance="outline">
                <mat-label>First name</mat-label>
                <input matInput formControlName="firstName" autocomplete="given-name" data-testid="su-first" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Last name</mat-label>
                <input matInput formControlName="lastName" autocomplete="family-name" data-testid="su-last" />
              </mat-form-field>
            </div>
            <mat-form-field appearance="outline">
              <mat-label>Email</mat-label>
              <input matInput type="email" formControlName="email" autocomplete="username" data-testid="su-email" />
              @if (form.controls.email.invalid) { <mat-error>Enter a valid email address</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Phone (optional)</mat-label>
              <input matInput type="tel" formControlName="phone" autocomplete="tel" />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Password</mat-label>
              <input matInput type="password" formControlName="password" autocomplete="new-password" data-testid="su-password" />
              <mat-hint>At least 8 characters with a letter and a number</mat-hint>
              @if (form.controls.password.invalid) { <mat-error>At least 8 characters with a letter and a number</mat-error> }
            </mat-form-field>
            @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
            <button mat-flat-button type="submit" [disabled]="busy()" data-testid="su-submit">Create account</button>
          </form>
          <p class="foot muted">Already a client? <a routerLink="/login">Sign in</a></p>
          @if (demo.info()?.demo) {
            <p class="warning"><mat-icon>science</mat-icon>
              <span>This is a demo: use a made-up name, email and password. No email is sent, and the account is deleted at the next daily reset.</span></p>
          }
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .wrap { min-height: 100vh; display: grid; place-items: center; padding: 16px; box-sizing: border-box; background: var(--mat-sys-surface-container-low); }
    .card { width: min(480px, 100%); }
    .back { margin-left: -12px; }
    h1 { font: var(--mat-sys-headline-small); margin: 4px 0; }
    form { display: flex; flex-direction: column; gap: 8px; margin-top: 16px; }
    mat-button-toggle-group { align-self: flex-start; margin-bottom: 8px; }
    .two { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    button[type='submit'] { margin-top: 12px; }
    .error { color: var(--mat-sys-error); margin: 4px 0; }
    .foot { text-align: center; margin: 16px 0 0; }
    .warning { display: flex; gap: 8px; align-items: flex-start; margin: 16px 0 0; padding: 10px 12px; border-radius: 8px;
               font-size: 13px; background: #fff3cd; color: #5c4400; }
    .warning mat-icon { flex: none; }
  `,
})
export class SignUp {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly demo = inject(DemoInfoService);

  /** ?service=1040 from the price list; carried to the estimate form. */
  readonly service = input<string>();

  protected readonly type = signal<ClientType>('INDIVIDUAL');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    businessName: ['', Validators.maxLength(200)],
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    phone: ['', Validators.maxLength(30)],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72), Validators.pattern(/^(?=.*[A-Za-z])(?=.*\d).+$/)]],
  });

  constructor() {
    this.demo.load();
  }

  protected setType(type: ClientType): void {
    this.type.set(type);
    const name = this.form.controls.businessName;
    name.setValidators(type === 'BUSINESS' ? [Validators.required, Validators.maxLength(200)] : [Validators.maxLength(200)]);
    name.updateValueAndValidity();
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.busy.set(true);
    this.error.set(null);
    this.auth.signUp({
      ...v, clientType: this.type(), email: v.email.trim(), phone: v.phone.trim() || null,
      businessName: this.type() === 'BUSINESS' ? v.businessName.trim() : null,
    }).subscribe({
      next: () => this.router.navigate(['/portal'], { queryParams: { service: this.service() ?? null } }),
      error: (e) => { this.busy.set(false); this.error.set(problemMessage(e)); },
    });
  }
}
