import {Component, inject} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {isAdvisor} from '../../auth';
import {BankStore} from '../../state/bank-store';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-customers-page',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './customers.page.html',
})
export class CustomersPage {
  readonly bank = inject(BankStore);
  readonly page = inject(PageState);
  readonly advisor = isAdvisor();
}
