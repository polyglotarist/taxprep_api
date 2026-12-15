import { Component, computed, inject } from '@angular/core';
import { BreakpointObserver } from '@angular/cdk/layout';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { DemoInfoService, resetsIn } from '../core/demo-info';
import { WaitingRequests } from '../core/estimate-api';
import { UnreadMessages } from '../core/unread-messages';
import { AuthService } from '../core/auth.service';
import { Role } from '../core/models';

interface NavItem {
  label: string;
  icon: string;
  link: string;
  roles: Role[];
}

const STAFF: Role[] = ['ADMIN', 'PREPARER', 'REVIEWER', 'FRONT_DESK'];

const NAV: NavItem[] = [
  { label: 'Engagement board', icon: 'view_kanban', link: '/board', roles: STAFF },
  { label: 'New requests', icon: 'request_quote', link: '/requests', roles: ['ADMIN', 'FRONT_DESK'] },
  { label: 'Clients', icon: 'groups', link: '/clients', roles: STAFF },
  { label: 'Messages', icon: 'forum', link: '/messages', roles: STAFF },
  { label: 'Appointments', icon: 'event', link: '/appointments', roles: STAFF },
  { label: 'Review queue', icon: 'fact_check', link: '/reviews', roles: ['ADMIN', 'REVIEWER', 'PREPARER'] },
  { label: 'Staff', icon: 'badge', link: '/staff', roles: ['ADMIN', 'FRONT_DESK'] },
  { label: 'My tax returns', icon: 'folder_shared', link: '/portal', roles: ['CLIENT'] },
];

@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive,
    MatToolbarModule, MatSidenavModule, MatListModule, MatIconModule, MatButtonModule, MatMenuModule,
  ],
  template: `
    <mat-toolbar class="toolbar">
      @if (handset()) {
        <button mat-icon-button (click)="sidenav.toggle()" aria-label="Menu" data-testid="menu-toggle">
          <mat-icon>menu</mat-icon>
        </button>
      } @else {
        <mat-icon class="logo">receipt_long</mat-icon>
      }
      <span class="brand">TaxPrep</span>
      <span class="spacer"></span>
      @if (auth.user(); as user) {
        <button mat-button [matMenuTriggerFor]="userMenu" data-testid="user-menu">
          <mat-icon>account_circle</mat-icon>
          @if (!handset()) { {{ user.email }} }
        </button>
        <mat-menu #userMenu="matMenu">
          @if (handset()) { <div class="role" mat-menu-item disabled>{{ user.email }}</div> }
          <div class="role" mat-menu-item disabled>{{ roleLabel() }}</div>
          <button mat-menu-item (click)="auth.logout()">
            <mat-icon>logout</mat-icon>
            Sign out
          </button>
        </mat-menu>
      }
    </mat-toolbar>

    @if (demo.info()?.demo) {
      <div class="demo-banner" data-testid="demo-banner">
        <mat-icon>science</mat-icon>
        <span>Demo with made-up data. Don't enter real personal or tax information.
          @if (demo.info()?.nextResetAt; as at) { Resets {{ resetsIn(at) }}. }</span>
      </div>
    }

    <mat-sidenav-container class="container">
      <mat-sidenav #sidenav [mode]="handset() ? 'over' : 'side'" [opened]="!handset()" class="sidenav">
        <mat-nav-list>
          @for (item of nav(); track item.link) {
            <a mat-list-item [routerLink]="item.link" routerLinkActive #rla="routerLinkActive" [activated]="rla.isActive"
               (click)="handset() && sidenav.close()">
              <mat-icon matListItemIcon>{{ item.icon }}</mat-icon>
              <span matListItemTitle>{{ item.label }}
                @if (item.link === '/messages' && unread()) { <span class="nav-badge" data-testid="unread-badge">{{ unread() }}</span> }
                @if (item.link === '/requests' && waiting()) { <span class="nav-badge" data-testid="requests-badge">{{ waiting() }}</span> }
              </span>
            </a>
          }
        </mat-nav-list>
      </mat-sidenav>
      <mat-sidenav-content>
        <router-outlet />
      </mat-sidenav-content>
    </mat-sidenav-container>
  `,
  styles: `
    :host { display: flex; flex-direction: column; height: 100vh; height: 100dvh; }
    .toolbar { background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); gap: 8px; }
    .toolbar button { color: inherit; }
    .brand { font: var(--mat-sys-title-large); }
    .container { flex: 1; }
    .sidenav { width: 232px; border-right: 1px solid var(--mat-sys-outline-variant); }
    .role { font-size: 12px; }
    .demo-banner { display: flex; align-items: center; gap: 8px; padding: 6px 16px; font-size: 13px;
                   background: #fff3cd; color: #5c4400; border-bottom: 1px solid #f0d78c; }
    .demo-banner mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; }
    @media (max-width: 599px) {
      .toolbar { padding: 0 4px 0 0; }
      .demo-banner { padding: 6px 12px; font-size: 12px; }
    }
    .nav-badge { margin-left: 8px; padding: 0 7px; border-radius: 10px; font-size: 12px;
                 background: var(--mat-sys-error); color: var(--mat-sys-on-error); }
  `,
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly demo = inject(DemoInfoService);
  protected readonly resetsIn = resetsIn;
  /** Phones and narrow windows: the menu slides over the page instead of taking a column. */
  protected readonly handset = toSignal(
    inject(BreakpointObserver).observe('(max-width: 959px)').pipe(map((s) => s.matches)),
    { initialValue: false },
  );
  private readonly unreadMessages = inject(UnreadMessages);
  /** Unread client messages: refreshed on every page change and whenever a thread is read or answered. */
  protected readonly unread = this.unreadMessages.count;
  private readonly waitingRequests = inject(WaitingRequests);
  protected readonly waiting = this.waitingRequests.count;

  constructor() {
    this.demo.load();
    this.refresh();
    inject(Router).events.pipe(filter((e) => e instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => this.refresh());
  }

  private refresh(): void {
    this.unreadMessages.refresh();
    this.waitingRequests.refresh();
  }

  protected readonly nav = computed(() => NAV.filter((item) => this.auth.hasAnyRole(...item.roles)));
  protected readonly roleLabel = computed(() =>
    (this.auth.user()?.roles ?? []).map((r) => r.replace('_', ' ').toLowerCase()).join(', '),
  );
}
