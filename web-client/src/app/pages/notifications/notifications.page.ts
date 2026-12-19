import {DatePipe} from '@angular/common';
import {Component, inject} from '@angular/core';
import {CreditNotification} from '../../api/notification-api';
import {STATUS_LABELS} from '../../core/credit-labels';
import {displayMoney} from '../../money';
import {NotificationStore} from '../../state/notification-store';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-notifications-page',
  standalone: true,
  imports: [DatePipe],
  templateUrl: './notifications.page.html',
})
export class NotificationsPage {
  readonly store = inject(NotificationStore);
  readonly page = inject(PageState);
  readonly money = displayMoney;
  readonly statusLabels = STATUS_LABELS;

  read(notification: CreditNotification): Promise<void> {
    return this.page.run(() => this.store.markRead(notification));
  }
}
