import {DatePipe} from '@angular/common';
import {Component, inject} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {AuditApi, AuditEntry} from '../../api/audit-api';
import {CHANNEL_LABELS, STATUS_LABELS} from '../../core/credit-labels';
import {LatestRequest} from '../../core/latest-request';
import {displayMoney} from '../../money';
import {BankStore} from '../../state/bank-store';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-audit-page',
  standalone: true,
  imports: [DatePipe, FormsModule],
  templateUrl: './audit.page.html',
})
export class AuditPage {
  private readonly api = inject(AuditApi);
  private readonly page = inject(PageState);
  private readonly loading = new LatestRequest();
  readonly bank = inject(BankStore);
  readonly money = displayMoney;
  readonly statusLabels = STATUS_LABELS;
  readonly channelLabels = CHANNEL_LABELS;
  readonly eventLabels = {CREDIT_REQUESTED: 'Dépôt de la demande', CREDIT_DECIDED: 'Décision du conseiller'};

  reference = '';
  searched = '';
  entries: AuditEntry[] = [];

  search(): void {
    const reference = this.reference.trim().toUpperCase();
    if (!reference) {
      return;
    }
    this.page.clear();
    void this.loading.run(
      () => this.api.history(reference),
      entries => {
        this.searched = reference;
        this.entries = entries;
      },
      error => {
        this.searched = '';
        this.entries = [];
        this.page.fail(error);
      },
    );
  }
}
