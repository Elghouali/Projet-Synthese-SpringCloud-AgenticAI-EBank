import {HttpClient} from '@angular/common/http';
import {Injectable, inject} from '@angular/core';
import {firstValueFrom} from 'rxjs';

@Injectable({providedIn: 'root'})
export class ChatApi {
  private readonly http = inject(HttpClient);

  async ask(message: string): Promise<string> {
    const response = await firstValueFrom(this.http.post<{reply: string}>('/api/chat/ask', {message}));
    return response.reply;
  }
}
