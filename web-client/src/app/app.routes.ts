import {Routes} from '@angular/router';
import {advisorGuard} from './advisor.guard';
import {AccountsPage} from './pages/accounts/accounts.page';
import {ChatPage} from './pages/chat/chat.page';
import {CustomersPage} from './pages/customers/customers.page';
import {OverviewPage} from './pages/overview/overview.page';

export const routes: Routes = [
  {path: '', pathMatch: 'full', component: OverviewPage, data: {heading: 'Tableau de bord'}},
  {path: 'clients', component: CustomersPage, data: {heading: 'Gestion des clients'}},
  {path: 'comptes', component: AccountsPage, data: {heading: 'Comptes bancaires'}},
  {
    path: 'assistant',
    component: ChatPage,
    canActivate: [advisorGuard],
    data: {heading: 'Assistant bancaire intelligent'},
  },
  {path: '**', redirectTo: ''},
];
