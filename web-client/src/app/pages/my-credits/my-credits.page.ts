import {DatePipe} from '@angular/common';
import {Component, OnInit, inject} from '@angular/core';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {FormsModule} from '@angular/forms';
import {Credit, CreditApi, CreditPage} from '../../api/credit-api';
import {CHANNEL_LABELS, STATUS_LABELS} from '../../core/credit-labels';
import {LatestRequest} from '../../core/latest-request';
import {displayMoney, inputMoney} from '../../money';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-my-credits-page',
  standalone: true,
  imports: [DatePipe, FormsModule],
  templateUrl: './my-credits.page.html',
})
export class MyCreditsPage implements OnInit {
  private readonly api = inject(CreditApi);
  private readonly loading = new LatestRequest();
  readonly page = inject(PageState);
  readonly money = displayMoney;
  readonly statusLabels = STATUS_LABELS;
  readonly channelLabels = CHANNEL_LABELS;

  form = {amount: '', durationMonths: ''};
  recap: {amount: string; durationMonths: number} | null = null;
  submitted: Credit | null = null;
  credits: CreditPage | null = null;

  constructor() {
    this.page.refresh.pipe(takeUntilDestroyed()).subscribe(() => this.load(this.credits?.page ?? 0));
  }

  ngOnInit(): void {
    this.load(0);
  }

  load(page: number): void {
    void this.loading.run(
      () => this.api.search(page, ''),
      credits => (this.credits = credits),
      error => this.page.fail(error),
    );
  }

  turnTo(page: number): void {
    this.page.clear();
    this.load(page);
  }

  prepare(): void {
    this.page.clear();
    this.submitted = null;
    try {
      const months = this.form.durationMonths.trim();
      if (!/^\d{1,3}$/.test(months)) {
        throw new Error('Durée invalide : saisissez un nombre entier de mois.');
      }
      this.recap = {amount: inputMoney(this.form.amount, true), durationMonths: Number(months)};
    } catch (error) {
      this.page.fail(error);
    }
  }

  cancel(): void {
    this.recap = null;
  }

  confirm(): Promise<void> {
    return this.page.run(async () => {
      if (!this.recap) {
        return;
      }
      this.submitted = await this.api.submit(this.recap.amount, this.recap.durationMonths);
      this.recap = null;
      this.form = {amount: '', durationMonths: ''};
      this.load(0);
    });
  }
}
