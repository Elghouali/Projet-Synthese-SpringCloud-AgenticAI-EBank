import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';
import {auth} from '../auth';

@Injectable({providedIn: 'root'})
export class IdempotentWriter {
  private readonly http = inject(HttpClient);

  async post<T>(path: string, body: unknown): Promise<T> {
    const slot = await this.slot(path, body);
    const key = sessionStorage.getItem(slot) ?? crypto.randomUUID();
    sessionStorage.setItem(slot, key);
    try {
      const result = await firstValueFrom(this.http.post<T>(path, body, {headers: {'Idempotency-Key': key}}));
      sessionStorage.removeItem(slot);
      return result;
    } catch (error) {
      if (this.isFinal((error as {status?: number}).status)) {
        sessionStorage.removeItem(slot);
      }
      throw error;
    }
  }

  private async slot(path: string, body: unknown): Promise<string> {
    const bytes = new TextEncoder().encode(JSON.stringify([auth.subject, path, body]));
    const digest = new Uint8Array(await crypto.subtle.digest('SHA-256', bytes));
    return 'ebank:pending:' + Array.from(digest, b => b.toString(16).padStart(2, '0')).join('');
  }

  private isFinal(status?: number): boolean {
    return !!status && status >= 400 && status < 500 && status !== 408 && status !== 429;
  }
}
