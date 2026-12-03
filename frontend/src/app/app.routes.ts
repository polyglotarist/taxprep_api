import { Routes } from '@angular/router';
import { authGuard, homeRedirect, roleGuard } from './core/auth.guard';
import { Shell } from './layout/shell';

const STAFF = ['ADMIN', 'PREPARER', 'REVIEWER', 'FRONT_DESK'] as const;

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/login/login').then((m) => m.Login), title: 'Sign in · TaxPrep' },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', canActivate: [homeRedirect], children: [] },
      {
        path: 'board',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/board/board').then((m) => m.Board),
        title: 'Engagement board · TaxPrep',
      },
      {
        path: 'clients',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/clients/client-list').then((m) => m.ClientList),
        title: 'Clients · TaxPrep',
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
