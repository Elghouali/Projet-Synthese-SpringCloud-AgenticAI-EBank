import {Component, OnInit, inject} from '@angular/core';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {FormsModule} from '@angular/forms';
import {CreditApi, CreditStats} from '../../api/credit-api';
import {readableDelay} from '../../core/credit-labels';
import {LatestRequest} from '../../core/latest-request';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-credit-dashboard-page',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './credit-dashboard.page.html',
})
export class CreditDashboardPage implements OnInit {
  private readonly api = inject(CreditApi);
  private readonly page = inject(PageState);
  private readonly loading = new LatestRequest();
  readonly readableDelay = readableDelay;

  period = {from: '', to: ''};
  stats: CreditStats | null = null;

  constructor() {
    this.page.refresh.pipe(takeUntilDestroyed()).subscribe(() => this.load());
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.page.error = '';
    void this.loading.run(
      () => this.api.stats(this.period),
      stats => (this.stats = stats),
      error => {
        this.stats = null;
        this.page.fail(error);
      },
    );
  }

  reset(): void {
    this.period = {from: '', to: ''};
    this.load();
  }
}
