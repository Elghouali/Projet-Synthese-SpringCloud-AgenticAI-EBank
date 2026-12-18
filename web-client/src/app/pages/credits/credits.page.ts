import {DatePipe} from '@angular/common';
import {Component, OnInit, inject} from '@angular/core';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {FormsModule} from '@angular/forms';
import {Credit, CreditApi, CreditDecision, CreditPage, CreditStatus} from '../../api/credit-api';
import {CHANNEL_LABELS, STATUS_LABELS} from '../../core/credit-labels';
import {LatestRequest} from '../../core/latest-request';
import {displayMoney} from '../../money';
import {BankStore} from '../../state/bank-store';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-credits-page',
  standalone: true,
  imports: [DatePipe, FormsModule],
  templateUrl: './credits.page.html',
})
export class CreditsPage implements OnInit {
  private readonly api = inject(CreditApi);
  private readonly loading = new LatestRequest();
  readonly page = inject(PageState);
  readonly bank = inject(BankStore);
  readonly money = displayMoney;
  readonly statusLabels = STATUS_LABELS;
  readonly channelLabels = CHANNEL_LABELS;

  status: CreditStatus | '' = '';
  credits: CreditPage | null = null;
  selected: Credit | null = null;
  decision: CreditDecision = 'ACCEPTED';
  reason = '';

  constructor() {
    this.page.refresh.pipe(takeUntilDestroyed()).subscribe(() => this.load(this.credits?.page ?? 0));
  }

  ngOnInit(): void {
    this.load(0);
  }

  load(page: number): void {
    void this.loading.run(
      () => this.api.search(page, this.status),
      credits => {
        if (!credits.items.length && page > 0) {
          this.load(Math.max(0, credits.totalPages - 1));
          return;
        }
        this.credits = credits;
        this.selected = credits.items.find(credit => credit.reference === this.selected?.reference) ?? this.selected;
      },
      error => this.page.fail(error),
    );
  }

  filter(status: CreditStatus | ''): void {
    this.page.clear();
    this.status = status;
    this.selected = null;
    this.load(0);
  }

  turnTo(page: number): void {
    this.page.clear();
    this.load(page);
  }

  select(credit: Credit): void {
    this.selected = credit;
    this.decision = 'ACCEPTED';
    this.reason = '';
    this.page.clear();
  }

  decide(): Promise<void> {
    return this.page.run(async () => {
      if (!this.selected) {
        return;
      }
      const {reference} = this.selected;
      try {
        this.selected = await this.api.decide(reference, this.decision, this.reason.trim());
        this.page.notice = `Demande ${reference} : ${STATUS_LABELS[this.selected.status].toLowerCase()}.`;
      } catch (error) {
        this.selected = await this.api.get(reference).catch(() => this.selected);
        throw error;
      } finally {
        this.load(this.credits?.page ?? 0);
      }
    });
  }
}
