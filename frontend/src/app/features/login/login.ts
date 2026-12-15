import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { problemMessage } from '../../core/problem';
import { DemoInfoService } from '../../core/demo-info';

/** The seeded demo accounts (DevDataSeeder); all share one password. */
const DEMO_PASSWORD = 'Admin123!';
const DEMO_LOGINS = [
  { key: 'admin', label: 'Admin', icon: 'admin_panel_settings', email: 'admin@taxprep.test' },
  { key: 'preparer', label: 'Preparer', icon: 'edit_document', email: 'preparer@taxprep.test' },
  { key: 'reviewer', label: 'Reviewer', icon: 'fact_check', email: 'reviewer@taxprep.test' },
  { key: 'front-desk', label: 'Front desk', icon: 'support_agent', email: 'front_desk@taxprep.test' },
  { key: 'client', label: 'Client (Maria)', icon: 'person', email: 'client@taxprep.test' },
];

@Component({
  selector: 'app-login',
  imports: [RouterLink, ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatProgressBarModule],
  template: `
    <div class="wrap">
      <mat-card class="card" appearance="outlined">
        @if (busy()) { <mat-progress-bar mode="indeterminate" /> }
        <mat-card-header>
          <mat-icon mat-card-avatar class="logo">receipt_long</mat-icon>
          <mat-card-title>TaxPrep</mat-card-title>
          <mat-card-subtitle>Sign in to continue</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <form [formGroup]="form" (ngSubmit)="submit()">
            <mat-form-field appearance="outline">
              <mat-label>Email</mat-label>
              <input matInput type="email" formControlName="email" autocomplete="username" data-testid="email" />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Password</mat-label>
              <input matInput type="password" formControlName="password" autocomplete="current-password" data-testid="password" />
            </mat-form-field>
            @if (error()) {
              <p class="error" role="alert">{{ error() }}</p>
            }
            <button mat-flat-button type="submit" [disabled]="form.invalid || busy()" data-testid="sign-in">Sign in</button>
          </form>
          <div class="new">
            <span class="muted">New client?</span>
            <a mat-stroked-button routerLink="/sign-up" data-testid="to-sign-up"><mat-icon>person_add</mat-icon>Sign up</a>
            <a mat-button routerLink="/">Back to the home page</a>
          </div>
          <div class="demo">
            <p class="muted">Try it: tap a role to sign in with a made-up account.</p>
            <div class="demo-logins">
              @for (d of demoLogins; track d.email) {
                <button mat-stroked-button type="button" (click)="signInAs(d.email)" [disabled]="busy()"
                        [attr.data-testid]="'demo-' + d.key">
                  <mat-icon>{{ d.icon }}</mat-icon> {{ d.label }}
                </button>
              }
            </div>
            <p class="hint muted">Or type <code>admin&#64;taxprep.test</code>, <code>preparer&#64;</code>, <code>reviewer&#64;</code>,
              <code>front_desk&#64;</code>, <code>client&#64;</code> · password <code>Admin123!</code></p>
          </div>
          @if (demo.info()?.demo) {
            <p class="warning" data-testid="demo-warning">
              <mat-icon>science</mat-icon>
              <span>Public demo with made-up data. Anyone with the link can see what you type, so don't enter real
                names, SSNs or tax documents. Everything is reset daily.</span>
            </p>
          }
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .wrap { min-height: 100vh; display: grid; place-items: center; background: var(--mat-sys-surface-container-low); }
    .card { width: min(400px, 92vw); }
    .logo { color: var(--mat-sys-primary); font-size: 40px; width: 40px; height: 40px; }
    form { display: flex; flex-direction: column; gap: 4px; margin-top: 16px; }
    .error { color: var(--mat-sys-error); margin: 0 0 12px; }
    .new { display: flex; flex-direction: column; gap: 6px; margin: 20px 0 0; text-align: center; }
    .demo { margin-top: 16px; border-top: 1px solid var(--mat-sys-outline-variant); padding-top: 12px; }
    .demo p { margin: 0 0 8px; }
    .demo-logins { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
    .demo-logins button { justify-content: flex-start; }
    .hint { font-size: 12px; margin-top: 12px; line-height: 1.6; }
    .warning { display: flex; gap: 8px; align-items: flex-start; margin: 16px 0 0; padding: 10px 12px; border-radius: 8px;
               font-size: 13px; background: #fff3cd; color: #5c4400; }
    .warning mat-icon { flex: none; }
  `,
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly demo = inject(DemoInfoService);
  protected readonly demoLogins = DEMO_LOGINS;
  protected readonly busy = signal(false);

  constructor() {
    this.demo.load();
  }

  signInAs(email: string): void {
    this.form.setValue({ email, password: DEMO_PASSWORD });
    this.submit();
  }
  protected readonly error = signal<string | null>(null);

  submit(): void {
    if (this.form.invalid) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => this.router.navigateByUrl(this.route.snapshot.queryParamMap.get('returnUrl') ?? '/'),
      error: (e) => {
        this.busy.set(false);
        this.error.set(e.status === 401 ? 'Wrong email or password.' : problemMessage(e));
      },
    });
  }
}
