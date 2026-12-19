import {Injectable, inject} from '@angular/core';
import {CreditNotification, NotificationApi} from '../api/notification-api';
import {LatestRequest} from '../core/latest-request';

@Injectable({providedIn: 'root'})
export class NotificationStore {
  private readonly api = inject(NotificationApi);
  private readonly loading = new LatestRequest();

  items: CreditNotification[] = [];
  unread = 0;
  unavailable = false;

  reload(): Promise<void> {
    return this.loading.run(
      () => this.api.list(),
      list => {
        this.items = list.items;
        this.unread = list.unread;
        this.unavailable = false;
      },
      () => (this.unavailable = true),
    );
  }

  async markRead(notification: CreditNotification): Promise<void> {
    await this.api.markRead(notification.id);
    await this.reload();
  }
}
