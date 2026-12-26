import {Injectable, inject} from '@angular/core';
import {ChatApi} from '../api/chat-api';
import {PageState} from './page-state';

export type ChatMessage = {role: 'user' | 'assistant'; text: string};

@Injectable({providedIn: 'root'})
export class ChatStore {
  private readonly api = inject(ChatApi);
  private readonly page = inject(PageState);

  draft = '';
  messages: ChatMessage[] = [];
  loading = false;

  async send(): Promise<void> {
    const message = this.draft.trim();
    if (!message || this.loading) {
      return;
    }
    this.draft = '';
    this.loading = true;
    this.page.error = '';
    this.messages.push({role: 'user', text: message});
    try {
      this.messages.push({role: 'assistant', text: await this.api.ask(message)});
    } catch {
      this.messages.push({
        role: 'assistant',
        text: 'Chatbot indisponible. Démarrez le profil AI et configurez une nouvelle clé OpenAI.',
      });
    } finally {
      this.loading = false;
    }
  }
}
