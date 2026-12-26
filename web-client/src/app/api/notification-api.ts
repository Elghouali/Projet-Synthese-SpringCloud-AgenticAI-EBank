import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';

export type CreditNotification = {
  id: number;
  reference: string;
  status: 'ACCEPTED' | 'REJECTED';
  amount: string;
  reason: string;
  decidedAt: string;
  read: boolean;
};
export type NotificationList = {unread: number; items: CreditNotification[]};

@Injectable({providedIn: 'root'})
export class NotificationApi {
  private readonly http = inject(HttpClient);

  list(): Promise<NotificationList> {
    return firstValueFrom(this.http.get<NotificationList>('/api/notifications'));
  }

  markRead(id: number): Promise<CreditNotification> {
    return firstValueFrom(this.http.post<CreditNotification>(`/api/notifications/${id}/read`, null));
  }
}
