"""Fake Telegram Bot API for CI: same methods, plus /control routes for the tests."""
import json
import os
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PREFIX = '/bot' + os.environ['TELEGRAM_BOT_TOKEN'] + '/'
CHANGED = threading.Condition()
UPDATES = []
SENT = []
STATE = {'next': 1, 'confirmed': 0, 'failing': False}


def bot_method(method, body):
    if STATE['failing']:
        return 500, {'ok': False, 'description': 'Fixture outage'}
    if method == 'getUpdates':
        deadline = time.monotonic() + min(body.get('timeout', 0), 25)
        with CHANGED:
            STATE['confirmed'] = max(STATE['confirmed'], body.get('offset', 0) - 1)
            UPDATES[:] = [update for update in UPDATES if update['update_id'] > STATE['confirmed']]
            while not UPDATES and not STATE['failing'] and time.monotonic() < deadline:
                CHANGED.wait(1)
            return 200, {'ok': True, 'result': list(UPDATES)}
    if method in ('sendMessage', 'answerCallbackQuery'):
        with CHANGED:
            SENT.append({'method': method, **body})
        return 200, {'ok': True, 'result': {}}
    return 404, {'ok': False}


def control(action, body):
    with CHANGED:
        if action == 'push':
            update = {'update_id': STATE['next'], **body}
            STATE['next'] += 1
            UPDATES.append(update)
        elif action == 'fail':
            STATE['failing'] = body['enabled']
        CHANGED.notify_all()
        return 200, {'update_id': STATE['next'] - 1}


class Handler(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'

    def reply(self, status, body):
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == '/control/state':
            with CHANGED:
                self.reply(200, {'sent': SENT, 'confirmed': STATE['confirmed']})
        else:
            self.reply(200 if self.path == '/health' else 404, {})

    def do_POST(self):
        if self.headers.get('Transfer-Encoding', '').lower() == 'chunked':
            data = b''
            while size := int(self.rfile.readline(), 16):
                data += self.rfile.read(size)
                self.rfile.readline()
            self.rfile.readline()
        else:
            data = self.rfile.read(int(self.headers.get('Content-Length', '0')))
        body = json.loads(data or b'{}')
        if self.path.startswith(PREFIX):
            self.reply(*bot_method(self.path[len(PREFIX):], body))
        elif self.path.startswith('/control/'):
            self.reply(*control(self.path[len('/control/'):], body))
        else:
            self.reply(401, {'ok': False})

    def log_message(self, *args):
        pass


ThreadingHTTPServer(('0.0.0.0', 8099), Handler).serve_forever()
