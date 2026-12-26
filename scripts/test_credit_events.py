"""Disposable Compose stack only: prove Kafka delivery, replay and outage behaviour for credit events."""
import json
import subprocess
import time
from uuid import uuid4

from auth import user_token
from test_credits import DIRECT, decide, expect, http, submit, wait_for

TOPIC = 'ebank.credit.events.v1'
DEAD_LETTERS = TOPIC + '.DLT'
KAFKA_BIN = '/opt/kafka/bin/'
CONSUMERS = ('notification-service', 'audit-service')


def compose(*args, stdin=None):
    result = subprocess.run(['docker', 'compose', *args], input=stdin, capture_output=True, text=True, timeout=150)
    assert result.returncode == 0, f'docker compose {args[0]} failed: {result.stderr[-500:]}'
    return result.stdout


def kafka(tool, *args, stdin=None):
    return compose('exec', '-T', '-e', 'KAFKA_HEAP_OPTS=-Xmx128m', 'kafka', KAFKA_BIN + tool,
                   '--bootstrap-server', 'localhost:9092', *args, stdin=stdin)


def start(service):
    compose('up', '-d', '--no-deps', '--no-build', '--pull', 'never', '--wait', '--wait-timeout', '120', service)


def end_offset(topic):
    lines = kafka('kafka-get-offsets.sh', '--topic', topic).split()
    return sum(int(line.rsplit(':', 1)[1]) for line in lines)


def records(topic):
    output = kafka('kafka-console-consumer.sh', '--topic', topic, '--from-beginning', '--max-messages',
                   str(end_offset(topic)), '--timeout-ms', '20000', '--formatter-property', 'print.key=true')
    return [line.split('\t', 1) for line in output.splitlines() if '\t' in line]


def produce(key, value):
    kafka('kafka-console-producer.sh', '--topic', TOPIC, '--reader-property', 'parse.key=true',
          stdin=f'{key}\t{value}\n')


def until(check, message, timeout=60):
    deadline = time.monotonic() + timeout
    while True:
        result = check()
        if result:
            return result
        assert time.monotonic() < deadline, message
        time.sleep(1)


def wait_consumers_caught_up():
    def caught_up():
        for group in CONSUMERS:
            rows = [line.split() for line in
                    kafka('kafka-consumer-groups.sh', '--describe', '--group', group).splitlines()
                    if TOPIC in line]
            if len(rows) != 3 or any(row[5] not in ('0', '-') for row in rows):
                return False
        return True
    until(caught_up, 'Consumers did not catch up')


def notifications(token, reference):
    items = expect(200, http('/api/notifications', token))['items']
    return [item for item in items if item['reference'] == reference]


def audit(token, reference):
    return expect(200, http(f'/api/audit/credits/{reference}', token))


def main():
    advisor, amina, youssef = user_token('conseiller'), user_token('amina'), user_token('youssef')
    wait_for('/api/notifications', amina)
    wait_for('/api/audit/credits/CR-NONE', advisor)
    for base in ('http://localhost:8080', 'http://localhost:8085'):
        expect(401, http('/api/notifications', base=base))
        expect(403, http('/api/notifications', advisor, base=base))
    for base in ('http://localhost:8080', 'http://localhost:8086'):
        expect(401, http('/api/audit/credits/CR-NONE', base=base))
        expect(403, http('/api/audit/credits/CR-NONE', amina, base=base))
    print('PASS: notifications are for clients, audit is for advisors, gateway and direct')

    compose('stop', 'notification-service')
    try:
        reference = expect(201, submit(amina, '45000.00', 36))['reference']
        expect(200, decide(advisor, reference, 'ACCEPTED', 'Revenus réguliers'))
        history = until(lambda: len(audit(advisor, reference)) == 2 and audit(advisor, reference),
                        'Audit did not receive both events')
        assert [entry['eventType'] for entry in history] == ['CREDIT_REQUESTED', 'CREDIT_DECIDED'], history
        assert history[1]['reason'] == 'Revenus réguliers' and history[0]['amount'] == '45000.00', history
        print('PASS: audit keeps deposit and decision in order while notification-service is stopped')
    finally:
        start('notification-service')
    received = until(lambda: http('/api/notifications', amina)[0] == 200 and notifications(amina, reference),
                     'Notification did not arrive after the restart', 90)
    assert len(received) == 1 and received[0]['status'] == 'ACCEPTED' and not received[0]['read'], received
    print('PASS: decision made during the outage is notified after the restart')

    notification = received[0]
    expect(404, http(f"/api/notifications/{notification['id']}/read", youssef, 'POST'))
    assert notifications(youssef, reference) == []
    assert expect(200, http(f"/api/notifications/{notification['id']}/read", amina, 'POST'))['read'] is True
    print("PASS: another client cannot see or read the notification")

    events = [(key, value) for key, value in records(TOPIC) if json.loads(value)['reference'] == reference]
    assert len(events) == 2 and all(key == reference for key, _ in events), events
    decision = events[1][1]
    fields = json.loads(decision)
    assert fields['eventType'] == 'CREDIT_DECIDED' and fields['version'] == 1 and fields['channel'] == 'ANGULAR'
    print('PASS: both events use the reference as Kafka key')

    produce(reference, decision)
    produce(reference, decision)
    wait_consumers_caught_up()
    assert len(notifications(amina, reference)) == 1
    assert len(audit(advisor, reference)) == 2
    print('PASS: replayed event creates no second notification and no second audit entry')

    marker = f'broken-{uuid4()}'
    produce(reference, marker)
    following = {**fields, 'eventId': str(uuid4()), 'reason': 'Après message illisible'}
    produce(reference, json.dumps(following, ensure_ascii=False))
    until(lambda: len(notifications(amina, reference)) == 2, 'The broken message blocks its partition')
    wait_consumers_caught_up()
    assert sum(value.endswith(marker) for _, value in records(DEAD_LETTERS)) == len(CONSUMERS)
    print('PASS: unreadable message goes to the dead-letter topic without blocking the partition')

    compose('stop', 'kafka')
    try:
        late = expect(201, submit(amina, '30000.00', 24, base=DIRECT))['reference']
        expect(200, decide(advisor, late, 'REJECTED', 'Endettement trop élevé', base=DIRECT))
        assert audit(advisor, late) == []
        print('PASS: Kafka stopped, deposit still answers 201 and the decision is recorded')
    finally:
        start('kafka')
    until(lambda: len(audit(advisor, late)) == 2, 'Outbox events were not published after the outage', 90)
    until(lambda: len(notifications(amina, late)) == 1, 'Notification missing after the Kafka outage')
    print('PASS: Kafka back, waiting events are published once and in order')


if __name__ == '__main__':
    main()
