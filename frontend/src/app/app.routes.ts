import { Routes } from '@angular/router';
import { authGuard, homeRedirect, roleGuard, signedOut } from './core/auth.guard';
import { Shell } from './layout/shell';

const STAFF = ['ADMIN', 'PREPARER', 'REVIEWER', 'FRONT_DESK'] as const;

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/login/login').then((m) => m.Login), title: 'Sign in · TaxPrep' },
  { path: 'sign-up', loadComponent: () => import('./features/sign-up/sign-up').then((m) => m.SignUp), title: 'Create account · TaxPrep' },
  {
    path: '',
    pathMatch: 'full',
    canMatch: [signedOut],
    loadComponent: () => import('./features/home/home').then((m) => m.Home),
    title: 'TaxPrep · Tax returns at a fixed price',
  },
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
        path: 'requests',
        canActivate: [roleGuard('ADMIN', 'FRONT_DESK')],
        loadComponent: () => import('./features/requests/request-list').then((m) => m.RequestList),
        title: 'New requests · TaxPrep',
      },
      {
        path: 'clients',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/clients/client-list').then((m) => m.ClientList),
        title: 'Clients · TaxPrep',
      },
      {
        path: 'appointments',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/appointments/appointment-list').then((m) => m.AppointmentList),
        title: 'Appointments · TaxPrep',
      },
      {
        path: 'messages',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/messages/inbox').then((m) => m.Inbox),
        title: 'Messages · TaxPrep',
      },
      {
        path: 'reviews',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/reviews/review-queue').then((m) => m.ReviewQueue),
        title: 'Review queue · TaxPrep',
      },
      {
        path: 'staff',
        canActivate: [roleGuard('ADMIN', 'FRONT_DESK')],
        loadComponent: () => import('./features/staff/staff-list').then((m) => m.StaffList),
        title: 'Staff · TaxPrep',
      },
      {
        path: 'portal',
        canActivate: [roleGuard('CLIENT')],
        loadComponent: () => import('./features/portal/portal-home').then((m) => m.PortalHome),
        title: 'My tax returns · TaxPrep',
      },
      {
        path: 'clients/:id',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/clients/client-detail').then((m) => m.ClientDetail),
        title: 'Client · TaxPrep',
      },
      {
        path: 'engagements/:id',
        canActivate: [roleGuard(...STAFF)],
        loadComponent: () => import('./features/engagement/engagement-detail').then((m) => m.EngagementDetail),
        title: 'Engagement · TaxPrep',
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
