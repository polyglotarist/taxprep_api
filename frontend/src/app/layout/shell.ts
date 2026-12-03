import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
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
  { label: 'Clients', icon: 'groups', link: '/clients', roles: STAFF },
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
      <mat-icon class="logo">receipt_long</mat-icon>
      <span class="brand">TaxPrep</span>
      <span class="spacer"></span>
      @if (auth.user(); as user) {
        <button mat-button [matMenuTriggerFor]="userMenu" data-testid="user-menu">
          <mat-icon>account_circle</mat-icon>
          {{ user.email }}
        </button>
        <mat-menu #userMenu="matMenu">
          <div class="role" mat-menu-item disabled>{{ roleLabel() }}</div>
          <button mat-menu-item (click)="auth.logout()">
            <mat-icon>logout</mat-icon>
            Sign out
          </button>
        </mat-menu>
      }
    </mat-toolbar>

    <mat-sidenav-container class="container">
      <mat-sidenav mode="side" opened class="sidenav">
        <mat-nav-list>
          @for (item of nav(); track item.link) {
            <a mat-list-item [routerLink]="item.link" routerLinkActive #rla="routerLinkActive" [activated]="rla.isActive">
              <mat-icon matListItemIcon>{{ item.icon }}</mat-icon>
              <span matListItemTitle>{{ item.label }}</span>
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
    :host { display: flex; flex-direction: column; height: 100vh; }
    .toolbar { background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); gap: 8px; }
    .toolbar button { color: inherit; }
    .brand { font: var(--mat-sys-title-large); }
    .container { flex: 1; }
    .sidenav { width: 232px; border-right: 1px solid var(--mat-sys-outline-variant); }
    .role { font-size: 12px; }
  `,
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly nav = computed(() => NAV.filter((item) => this.auth.hasAnyRole(...item.roles)));
  protected readonly roleLabel = computed(() =>
    (this.auth.user()?.roles ?? []).map((r) => r.replace('_', ' ').toLowerCase()).join(', '),
  );
}
