import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';
import {CreditStatus} from './credit-api';

export type AuditEntry = {
  eventId: string;
  eventType: 'CREDIT_REQUESTED' | 'CREDIT_DECIDED';
  reference: string;
  customerId: number;
  amount: string;
  durationMonths: number;
  channel: 'ANGULAR' | 'TELEGRAM';
  status: CreditStatus;
  reason: string | null;
  occurredAt: string;
};

@Injectable({providedIn: 'root'})
export class AuditApi {
  private readonly http = inject(HttpClient);

  history(reference: string): Promise<AuditEntry[]> {
    return firstValueFrom(this.http.get<AuditEntry[]>(`/api/audit/credits/${encodeURIComponent(reference)}`));
  }
}
