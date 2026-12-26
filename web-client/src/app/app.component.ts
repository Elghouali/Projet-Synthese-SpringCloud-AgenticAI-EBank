import {Component, OnInit, inject} from '@angular/core';
import {ActivatedRoute, NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet} from '@angular/router';
import {filter} from 'rxjs';
import {auth, isAdvisor, isClient} from './auth';
import {BankStore} from './state/bank-store';
import {NotificationStore} from './state/notification-store';
import {PageState} from './state/page-state';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './app.component.html',
})
export class AppComponent implements OnInit {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly bank = inject(BankStore);
  readonly notifications = inject(NotificationStore);
  readonly page = inject(PageState);
  readonly advisor = isAdvisor();
  readonly client = isClient();
  heading = 'Tableau de bord';

  constructor() {
    this.router.events.pipe(filter(event => event instanceof NavigationEnd)).subscribe(() => {
      this.heading = this.route.firstChild?.snapshot.data['heading'] ?? this.heading;
      this.loadNotifications();
    });
  }

  ngOnInit(): void {
    this.reload();
  }

  reload(): void {
    void this.bank.reload();
    this.page.refresh.next();
    this.loadNotifications();
  }

  logout(): void {
    void auth.logout({redirectUri: 'http://localhost:4200/'});
  }

  private loadNotifications(): void {
    if (this.client) {
      void this.notifications.reload();
    }
  }
}
