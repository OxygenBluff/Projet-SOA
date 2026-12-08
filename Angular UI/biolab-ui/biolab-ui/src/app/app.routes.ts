import { Routes } from '@angular/router';
import { authGuard } from './core/guards';
import { ExperimentDetailPage } from './pages/experiment-detail.page';
import { ExperimentsPage } from './pages/experiments.page';
import { LoginPage } from './pages/login.page';
import { RegisterPage } from './pages/register.page';
import { TicketsPage } from './pages/tickets.page';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'experiments' },
  { path: 'login', component: LoginPage },
  { path: 'register', component: RegisterPage },
  { path: 'experiments', component: ExperimentsPage, canActivate: [authGuard] },
  { path: 'experiments/:id', component: ExperimentDetailPage, canActivate: [authGuard] },
  { path: 'tickets', component: TicketsPage, canActivate: [authGuard] },
  { path: '**', redirectTo: 'experiments' },
];
