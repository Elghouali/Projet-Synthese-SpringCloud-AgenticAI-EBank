import {Injectable, inject} from '@angular/core';
import {Account, AccountApi, AccountType, Operation, OperationType} from '../api/account-api';
import {Customer, CustomerApi} from '../api/customer-api';
import {cents, decimal, inputMoney} from '../money';
import {PageState} from './page-state';

@Injectable({providedIn: 'root'})
export class BankStore {
  private readonly customerApi = inject(CustomerApi);
  private readonly accountApi = inject(AccountApi);
  private readonly page = inject(PageState);

  customers: Customer[] = [];
  accounts: Account[] = [];
  operations: Operation[] = [];
  currentAccount: Account | null = null;
  historyLoading = false;

  customerForm = {name: '', email: ''};
  accountForm: {customerId: number | null; type: AccountType; initialBalance: string} = {
    customerId: null,
    type: 'CURRENT',
    initialBalance: '1000.00',
  };
  operationForm: {type: OperationType; amount: string; destination: string} = {
    type: 'deposit',
    amount: '100.00',
    destination: '',
  };

  private historyRequest = 0;

  get totalBalance(): string {
    return decimal(this.accounts.reduce((total, account) => total + cents(account.balance), 0n));
  }

  get currentCount(): number {
    return this.accounts.filter(account => account.type === 'CURRENT').length;
  }

  customerName(id: number): string {
    return this.customers.find(customer => customer.id === id)?.name ?? `Client #${id}`;
  }

  async reload(): Promise<void> {
    this.page.error = '';
    try {
      const [customers, accounts] = await Promise.all([this.customerApi.list(), this.accountApi.list()]);
      this.customers = customers;
      this.accounts = accounts;
      this.refreshCurrentAccount();
      if (this.accountForm.customerId === null && customers.length) {
        this.accountForm.customerId = customers[0].id;
      }
    } catch {
      this.page.error = 'Connexion au backend impossible. Démarrez Eureka, les services et Gateway.';
    }
  }

  addCustomer(): Promise<void> {
    return this.page.run(async () => {
      await this.customerApi.create(this.customerForm);
      this.customerForm = {name: '', email: ''};
      this.page.notice = 'Client créé.';
      await this.reload();
    });
  }

  async addAccount(): Promise<void> {
    const {customerId, type, initialBalance} = this.accountForm;
    if (customerId === null) {
      return;
    }
    await this.page.run(async () => {
      await this.accountApi.create({customerId, type, initialBalance: inputMoney(initialBalance)});
      this.page.notice = 'Compte créé.';
      await this.reload();
    });
  }

  async selectAccount(account: Account): Promise<void> {
    const request = ++this.historyRequest;
    this.currentAccount = account;
    this.operations = [];
    this.historyLoading = true;
    this.operationForm.destination = '';
    this.page.error = '';
    try {
      const operations = await this.accountApi.operations(account.id);
      if (request === this.historyRequest && this.currentAccount?.id === account.id) {
        this.operations = operations;
      }
    } catch (error) {
      if (request === this.historyRequest) {
        this.page.fail(error);
      }
    } finally {
      if (request === this.historyRequest) {
        this.historyLoading = false;
      }
    }
  }

  async operate(): Promise<void> {
    const account = this.currentAccount;
    if (!account) {
      return;
    }
    await this.page.run(async () => {
      const {type, destination} = this.operationForm;
      const amount = inputMoney(this.operationForm.amount, true);
      const body = type === 'transfer' ? {amount, destinationAccountId: destination} : {amount};
      await this.accountApi.operate(account.id, type, body);
      this.page.notice = 'Opération validée.';
      await this.reload();
      if (this.currentAccount) {
        await this.selectAccount(this.currentAccount);
      }
    });
  }

  private refreshCurrentAccount(): void {
    if (!this.currentAccount) {
      return;
    }
    const id = this.currentAccount.id;
    this.currentAccount = this.accounts.find(account => account.id === id) ?? null;
    if (!this.currentAccount) {
      this.historyRequest++;
      this.operations = [];
      this.historyLoading = false;
    }
  }
}
