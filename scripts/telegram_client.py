"""Plays the phone: sends updates to the fake Telegram and reads what the bot answered."""
import json
import time
import urllib.request

STUB = 'http://localhost:8099'


def control(path, body=None):
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(STUB + '/control/' + path, data=data, headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(request, timeout=10) as response:
        return json.load(response)


class Phone:
    def __init__(self, user_id):
        self.user_id = user_id
        self.chat = {'id': user_id, 'type': 'private'}

    def messages(self):
        return [m for m in control('state')['sent']
                if m['method'] == 'sendMessage' and m['chat_id'] == self.user_id]

    def exchange(self, update, expect_answer=True, timeout=60):
        before = len(self.messages())
        update_id = control('push', update)['update_id']
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            confirmed = control('state')['confirmed'] >= update_id
            answers = self.messages()[before:]
            if confirmed and (answers or not expect_answer):
                assert expect_answer or not answers, answers
                return answers[-1] if answers else None
            time.sleep(.2)
        raise AssertionError('The bot did not answer in time')

    def say(self, text, chat=None, **options):
        return self.exchange({'message': {'from': {'id': self.user_id}, 'chat': chat or self.chat, 'text': text}},
                             **options)

    def tap(self, data, chat=None, **options):
        return self.exchange({'callback_query': {'id': 'tap', 'from': {'id': self.user_id}, 'data': data,
                                                 'message': {'chat': chat or self.chat}}}, **options)


def button(message, label):
    row = message['reply_markup']['inline_keyboard'][0]
    return next(item['callback_data'] for item in row if item['text'] == label)
