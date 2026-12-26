import {DatePipe} from '@angular/common';
import {Component, OnInit, inject} from '@angular/core';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {LinkCode, TelegramLink, TelegramLinkApi} from '../../api/telegram-api';
import {LatestRequest} from '../../core/latest-request';
import {PageState} from '../../state/page-state';

@Component({
  selector: 'app-telegram-page',
  standalone: true,
  imports: [DatePipe],
  templateUrl: './telegram.page.html',
})
export class TelegramPage implements OnInit {
  private readonly api = inject(TelegramLinkApi);
  private readonly loading = new LatestRequest();
  readonly page = inject(PageState);

  link: TelegramLink | null = null;
  code: LinkCode | null = null;

  constructor() {
    this.page.refresh.pipe(takeUntilDestroyed()).subscribe(() => this.load());
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    void this.loading.run(
      () => this.api.status(),
      link => {
        this.link = link;
        if (link.linked) {
          this.code = null;
        }
      },
      error => this.page.fail(error),
    );
  }

  createCode(): Promise<void> {
    return this.page.run(async () => {
      this.code = await this.api.createCode();
    });
  }

  unlink(): Promise<void> {
    return this.page.run(async () => {
      await this.api.unlink();
      this.code = null;
      this.load();
    });
  }
}
