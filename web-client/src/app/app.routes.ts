import {Routes} from '@angular/router';
import {advisorGuard} from './advisor.guard';
import {clientGuard} from './client.guard';
import {AccountsPage} from './pages/accounts/accounts.page';
import {AuditPage} from './pages/audit/audit.page';
import {ChatPage} from './pages/chat/chat.page';
import {CreditDashboardPage} from './pages/credit-dashboard/credit-dashboard.page';
import {CreditsPage} from './pages/credits/credits.page';
import {CustomersPage} from './pages/customers/customers.page';
import {MyCreditsPage} from './pages/my-credits/my-credits.page';
import {NotificationsPage} from './pages/notifications/notifications.page';
import {OverviewPage} from './pages/overview/overview.page';
import {TelegramPage} from './pages/telegram/telegram.page';

export const routes: Routes = [
  {path: '', pathMatch: 'full', component: OverviewPage, data: {heading: 'Tableau de bord'}},
  {path: 'clients', component: CustomersPage, data: {heading: 'Gestion des clients'}},
  {path: 'comptes', component: AccountsPage, data: {heading: 'Comptes bancaires'}},
  {
    path: 'mes-demandes',
    component: MyCreditsPage,
    canActivate: [clientGuard],
    data: {heading: 'Mes demandes de crédit'},
  },
  {
    path: 'notifications',
    component: NotificationsPage,
    canActivate: [clientGuard],
    data: {heading: 'Notifications'},
  },
  {
    path: 'telegram',
    component: TelegramPage,
    canActivate: [clientGuard],
    data: {heading: 'Lier mon Telegram'},
  },
  {
    path: 'credits',
    component: CreditsPage,
    canActivate: [advisorGuard],
    data: {heading: 'Demandes de crédit'},
  },
  {
    path: 'pilotage',
    component: CreditDashboardPage,
    canActivate: [advisorGuard],
    data: {heading: 'Tableau de bord crédit'},
  },
  {
    path: 'audit',
    component: AuditPage,
    canActivate: [advisorGuard],
    data: {heading: 'Journal d’audit'},
  },
  {
    path: 'assistant',
    component: ChatPage,
    canActivate: [advisorGuard],
    data: {heading: 'Assistant bancaire intelligent'},
  },
  {path: '**', redirectTo: ''},
];
