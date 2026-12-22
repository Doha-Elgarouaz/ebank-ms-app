import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { Home } from './pages/home/home';
import { MesDemandes } from './pages/mes-demandes/mes-demandes';
import { authGuard } from './guards/auth.guard';
import { Conseiller } from './pages/conseiller/conseiller';
import { Dashboard } from './pages/dashboard/dashboard';
import { OperationsAnalytics } from './pages/operations-analytics/operations-analytics';

const routes: Routes = [
  { path: '', component: Home },
  { path: 'mes-demandes', component: MesDemandes, canActivate: [authGuard], data: { role: 'CLIENT' } },
  { path: 'conseiller', component: Conseiller, canActivate: [authGuard], data: { role: 'CONSEILLER' } },
  { path: 'dashboard', component: Dashboard, canActivate: [authGuard], data: { role: 'CONSEILLER' } },
  { path: 'operations-analytics', component: OperationsAnalytics, canActivate: [authGuard], data: { role: 'CONSEILLER' } },
  { path: '**', redirectTo: '' }
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule {}
