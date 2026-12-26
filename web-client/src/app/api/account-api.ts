import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';
import {IdempotentWriter} from '../core/idempotent-writer';

export type AccountType = 'CURRENT' | 'SAVINGS';
export type Account = {id: string; customerId: number; type: AccountType; balance: string; createdAt: string};
export type Operation = {
  id: string;
  operationType: string;
  sourceId: string;
  destinationId: string | null;
  amount: string;
  occurredAt: string;
};
export type NewAccount = {customerId: number; type: AccountType; initialBalance: string};
export type OperationType = 'deposit' | 'withdraw' | 'transfer';
export type OperationBody = {amount: string; destinationAccountId?: string};

@Injectable({providedIn: 'root'})
export class AccountApi {
  private readonly http = inject(HttpClient);
  private readonly writer = inject(IdempotentWriter);

  list(): Promise<Account[]> {
    return firstValueFrom(this.http.get<Account[]>('/api/accounts'));
  }

  operations(accountId: string): Promise<Operation[]> {
    return firstValueFrom(this.http.get<Operation[]>(`/api/accounts/${encodeURIComponent(accountId)}/operations`));
  }

  create(account: NewAccount): Promise<Account> {
    return this.writer.post<Account>('/api/accounts', account);
  }

  operate(accountId: string, type: OperationType, body: OperationBody): Promise<Account> {
    return this.writer.post<Account>(`/api/accounts/${encodeURIComponent(accountId)}/${type}`, body);
  }
}
