import {Component, inject} from '@angular/core';
import {Router, RouterLink} from '@angular/router';
import {Account} from '../../api/account-api';
import {shortId} from '../../core/format';
import {displayMoney} from '../../money';
import {BankStore} from '../../state/bank-store';

@Component({
  selector: 'app-overview-page',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './overview.page.html',
})
export class OverviewPage {
  private readonly router = inject(Router);
  readonly bank = inject(BankStore);
  readonly money = displayMoney;
  readonly shortId = shortId;

  get recentAccounts(): Account[] {
    return this.bank.accounts.slice().reverse().slice(0, 7);
  }

  open(account: Account): void {
    void this.bank.selectAccount(account);
    void this.router.navigate(['/comptes']);
  }
}
