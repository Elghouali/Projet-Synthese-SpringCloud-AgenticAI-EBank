import {DatePipe} from '@angular/common';
import {Component, inject} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {isAdvisor} from '../../auth';
import {shortId} from '../../core/format';
import {displayMoney} from '../../money';
import {BankStore} from '../../state/bank-store';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-accounts-page',
  standalone: true,
  imports: [DatePipe, FormsModule],
  templateUrl: './accounts.page.html',
})
export class AccountsPage {
  readonly bank = inject(BankStore);
  readonly page = inject(PageState);
  readonly advisor = isAdvisor();
  readonly money = displayMoney;
  readonly shortId = shortId;
}
