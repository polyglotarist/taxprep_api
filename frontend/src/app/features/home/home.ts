import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { DemoInfoService } from '../../core/demo-info';
import { EstimateApi } from '../../core/estimate-api';

const STEPS = [
  { icon: 'request_quote', title: 'Ask for an estimate', text: 'Create an account and tell us what you need. We reply with a fixed price.' },
  { icon: 'draw', title: 'Accept and sign', text: 'Like the price? Accept it and sign the engagement letter online.' },
  { icon: 'upload_file', title: 'Send your documents', text: 'A checklist shows exactly what we need. Photos are fine.' },
  { icon: 'fact_check', title: 'We prepare and check it', text: 'One person prepares your return, a second one reviews it.' },
  { icon: 'task_alt', title: 'Approve your return', text: 'See your refund or balance first. Nothing is filed until you sign.' },
  { icon: 'credit_score', title: 'Pay when it is filed', text: 'You get the invoice only after your return has been filed.' },
];

/** The public front page: what the firm does, what it costs, and how to start. */
@Component({
  selector: 'app-home',
  imports: [CurrencyPipe, RouterLink, MatButtonModule, MatCardModule, MatIconModule],
  template: `
    <header class="bar">
      <mat-icon class="logo">receipt_long</mat-icon><span class="brand">TaxPrep</span>
      <span class="spacer"></span>
      <a mat-button routerLink="/login" data-testid="home-sign-in">Sign in</a>
      <a mat-flat-button routerLink="/sign-up" class="wide-only">Create account</a>
    </header>
    @if (demo.info()?.demo) {
      <p class="demo" data-testid="home-demo"><mat-icon>science</mat-icon>
        <span>Demo site of a made-up firm. Don't enter real personal or tax information.
          <a routerLink="/login">Look around as staff or as a client</a></span></p>
    }
    <main>
      <section class="hero">
        <h1>Your taxes, done by people you can reach</h1>
        <p>Get a fixed price before you commit, send your documents from your phone, and follow your return until it is filed.</p>
        <div class="cta">
          <a mat-flat-button routerLink="/sign-up" data-testid="get-estimate">Get an estimate</a>
          <a mat-button routerLink="/login">I already have an account</a>
        </div>
      </section>

      <section>
        <h2>How it works</h2>
        <ol class="steps">
          @for (s of steps; track s.title; let i = $index) {
            <li><mat-icon>{{ s.icon }}</mat-icon><div><h3>{{ i + 1 }}. {{ s.title }}</h3><p>{{ s.text }}</p></div></li>
          }
        </ol>
      </section>

      @if (groups().length) {
        <section>
          <h2>Services and starting prices</h2>
          <p class="muted">Your exact price depends on your situation. You see it before you decide.</p>
          @for (g of groups(); track g.name) {
            <h3 class="group">{{ g.name }}</h3>
            <div class="services">
              @for (s of g.services; track s.id) {
                <mat-card appearance="outlined" class="service" data-testid="home-service">
                  <h4>{{ s.name }}</h4>
                  <p class="muted">{{ s.description }}</p>
                  <div class="foot"><span>from <strong>{{ s.baseFee | currency: 'USD' : 'symbol' : '1.0-0' }}</strong></span>
                    <a mat-button routerLink="/sign-up" [queryParams]="{ service: s.code }" [attr.aria-label]="'Get an estimate for ' + s.name">Get an estimate</a></div>
                </mat-card>
              }
            </div>
          }
        </section>
      }
    </main>
  `,
  styles: `
    :host { display: block; min-height: 100vh; background: var(--mat-sys-surface); }
    .bar { display: flex; align-items: center; gap: 8px; padding: 12px max(16px, calc((100vw - 1080px) / 2)); border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .logo { color: var(--mat-sys-primary); }
    .brand { font: var(--mat-sys-title-large); }
    .demo { display: flex; gap: 8px; align-items: center; margin: 0; padding: 8px max(16px, calc((100vw - 1080px) / 2)); background: #fff3cd; color: #5c4400; font-size: 13px; }
    .demo mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; }
    .demo a { color: inherit; font-weight: 500; white-space: nowrap; }
    main { max-width: 1080px; margin: 0 auto; padding: 0 16px 64px; }
    .hero { padding: 72px 0 56px; max-width: 680px; }
    .hero h1 { font-size: clamp(32px, 5vw, 48px); line-height: 1.15; font-weight: 500; margin: 0 0 16px; text-wrap: balance; }
    .hero p { font-size: 18px; line-height: 1.55; color: var(--mat-sys-on-surface-variant); margin: 0 0 28px; }
    .cta { display: flex; flex-wrap: wrap; gap: 12px; }
    h2 { font: var(--mat-sys-headline-small); margin: 40px 0 8px; }
    .steps { list-style: none; padding: 0; margin: 16px 0 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 20px 32px; }
    .steps li { display: flex; gap: 14px; }
    .steps mat-icon { flex: none; color: var(--mat-sys-primary); margin-top: 2px; }
    .steps h3 { font: var(--mat-sys-title-medium); margin: 0 0 2px; }
    .steps p { margin: 0; color: var(--mat-sys-on-surface-variant); line-height: 1.5; }
    .group { font: var(--mat-sys-title-medium); margin: 24px 0 10px; }
    .services { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 12px; }
    .service { padding: 16px 16px 8px; display: flex; flex-direction: column; }
    .service h4 { font: var(--mat-sys-title-small); margin: 0 0 4px; }
    .service p { margin: 0 0 12px; font-size: 13px; line-height: 1.45; flex: 1; }
    .foot { display: flex; align-items: center; justify-content: space-between; }
    .foot a { margin-right: -8px; }
    @media (max-width: 599px) { .wide-only { display: none; } .hero { padding: 40px 0 24px; } .demo { align-items: flex-start; } }
  `,
})
export class Home {
  protected readonly demo = inject(DemoInfoService);
  protected readonly steps = STEPS;
  /** The page still works if the prices can't load. */
  private readonly services = toSignal(inject(EstimateApi).services$.pipe(catchError(() => of([]))), { initialValue: [] });
  protected readonly groups = computed(() => {
    const names = [...new Set(this.services().map((s) => s.categoryName))];
    return names.map((name) => ({ name, services: this.services().filter((s) => s.categoryName === name) }));
  });

  constructor() {
    this.demo.load();
  }
}
