import {HttpClient, HttpParams} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';
import {IdempotentWriter} from '../core/idempotent-writer';

export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type CreditDecision = 'ACCEPTED' | 'REJECTED';
export type Credit = {
  reference: string;
  customerId: number;
  amount: string;
  durationMonths: number;
  channel: 'ANGULAR' | 'TELEGRAM';
  status: CreditStatus;
  createdAt: string;
  reason: string | null;
  decidedAt: string | null;
};
export type CreditPage = {items: Credit[]; page: number; size: number; totalItems: number; totalPages: number};
export type CreditStats = {
  pending: number;
  accepted: number;
  rejected: number;
  averageDecisionSeconds: number | null;
};
export type Period = {from: string; to: string};

@Injectable({providedIn: 'root'})
export class CreditApi {
  private readonly http = inject(HttpClient);
  private readonly writer = inject(IdempotentWriter);

  submit(amount: string, durationMonths: number): Promise<Credit> {
    return this.writer.post<Credit>('/api/credits', {amount, durationMonths});
  }

  search(page: number, status: CreditStatus | ''): Promise<CreditPage> {
    const params = this.params({page: String(page), size: '10', status});
    return firstValueFrom(this.http.get<CreditPage>('/api/credits', {params}));
  }

  get(reference: string): Promise<Credit> {
    return firstValueFrom(this.http.get<Credit>(`/api/credits/${encodeURIComponent(reference)}`));
  }

  decide(reference: string, decision: CreditDecision, reason: string): Promise<Credit> {
    const path = `/api/credits/${encodeURIComponent(reference)}/decision`;
    return firstValueFrom(this.http.post<Credit>(path, {decision, reason}));
  }

  stats(period: Period): Promise<CreditStats> {
    return firstValueFrom(this.http.get<CreditStats>('/api/credits/stats', {params: this.params(period)}));
  }

  private params(values: Record<string, string>): HttpParams {
    const filled = Object.entries(values).filter(([, value]) => value !== '');
    return new HttpParams({fromObject: Object.fromEntries(filled)});
  }
}
