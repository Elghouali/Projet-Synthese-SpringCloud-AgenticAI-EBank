import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';

export type LinkCode = {code: string; expiresAt: string; deepLink: string | null};
export type TelegramLink = {linked: boolean; telegramAccount: string | null; linkedAt: string | null};

@Injectable({providedIn: 'root'})
export class TelegramLinkApi {
  private readonly http = inject(HttpClient);

  status(): Promise<TelegramLink> {
    return firstValueFrom(this.http.get<TelegramLink>('/api/telegram/link'));
  }

  createCode(): Promise<LinkCode> {
    return firstValueFrom(this.http.post<LinkCode>('/api/telegram/link-codes', null));
  }

  unlink(): Promise<void> {
    return firstValueFrom(this.http.delete<void>('/api/telegram/link'));
  }
}
