import { Routes } from '@angular/router';
import { allow, signedOut } from './core/guards';

/** Pages load on demand, so that signing in does not download the map and the charts. */
export const routes: Routes = [
  {
    path: 'login', title: 'Sign in | SafetyAlert', canActivate: [signedOut],
    loadComponent: () => import('./pages/login').then((m) => m.Login),
  },
  {
    path: 'register', title: 'Create an account | SafetyAlert', canActivate: [signedOut],
    loadComponent: () => import('./pages/register').then((m) => m.Register),
  },
  {
    path: 'report', title: 'Report an alert | SafetyAlert', canActivate: [allow('CITIZEN')],
    loadComponent: () => import('./pages/report').then((m) => m.Report),
  },
  {
    path: 'my-alerts', title: 'My alerts | SafetyAlert', canActivate: [allow('CITIZEN')],
    loadComponent: () => import('./pages/my-alerts').then((m) => m.MyAlerts),
  },
  {
    path: 'contacts', title: 'Emergency contacts | SafetyAlert', canActivate: [allow('CITIZEN')],
    loadComponent: () => import('./pages/contacts').then((m) => m.Contacts),
  },
  {
    path: 'nearby', title: 'Nearby alerts | SafetyAlert', canActivate: [allow('RESPONDER', 'ADMIN')],
    loadComponent: () => import('./pages/nearby').then((m) => m.Nearby),
  },
  {
    path: 'dashboard', title: 'Dashboard | SafetyAlert', canActivate: [allow('RESPONDER', 'ADMIN')],
    loadComponent: () => import('./pages/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'users', title: 'Users | SafetyAlert', canActivate: [allow('ADMIN')],
    loadComponent: () => import('./pages/users').then((m) => m.Users),
  },
  { path: '**', redirectTo: 'login' },
];
