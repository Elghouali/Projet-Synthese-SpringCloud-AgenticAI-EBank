import {Component, inject} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {ChatStore} from '../../state/chat-store';

@Component({
  selector: 'app-chat-page',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './chat.page.html',
})
export class ChatPage {
  readonly chat = inject(ChatStore);
}
