"""Real-stack tests for credit requests: roles, ownership, idempotency, decision and statistics."""
import json
import re
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from uuid import uuid4
from zoneinfo import ZoneInfo

from auth import user_token

GATEWAY = 'http://localhost:8080'
DIRECT = 'http://localhost:8084'
REFERENCE = r'^CR-\d{4}-[2-9A-HJ-NP-Z]{12}$'


def http(path, token='', method='GET', body=None, key=None, base=GATEWAY):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    if key:
        headers['Idempotency-Key'] = key
    data = json.dumps(body).encode() if body is not None else None
    request = urllib.request.Request(base + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as error:
        raw = error.read()
        try:
            return error.code, json.loads(raw)
        except ValueError:
            return error.code, None


def expect(status, response):
    assert response[0] == status, f'Expected HTTP {status}, got {response}'
    return response[1]


def wait_for(path, token, timeout=90):
    deadline = time.monotonic() + timeout
    while True:
        status, body = http(path, token)
        if status == 200:
            return body
        assert time.monotonic() < deadline, f'{path} still answers {status}'
        time.sleep(1)


def submit(token, amount='50000.00', months=48, key=None, base=GATEWAY):
    return http('/api/credits', token, 'POST', {'amount': amount, 'durationMonths': months},
                key or str(uuid4()), base)


def decide(token, reference, decision='ACCEPTED', reason='Dossier complet', base=GATEWAY):
    return http(f'/api/credits/{reference}/decision', token, 'POST', {'decision': decision, 'reason': reason}, base=base)


def main():
    advisor, amina, youssef = user_token('conseiller'), user_token('amina'), user_token('youssef')
    wait_for('/api/credits', amina)
    before = expect(200, http('/api/credits/stats', advisor))

    for base in (GATEWAY, DIRECT):
        expect(401, http('/api/credits', base=base))
        expect(401, http('/api/credits', 'invalid', base=base))
        expect(401, submit('', base=base))
        expect(403, http('/api/credits/stats', amina, base=base))
        expect(403, submit(advisor, base=base))
    print('PASS: anonymous 401, client 403 on statistics, advisor 403 on deposit, gateway and direct')

    key = str(uuid4())
    with ThreadPoolExecutor(max_workers=6) as pool:
        replies = list(pool.map(lambda _: submit(amina, key=key), range(6)))
    created = expect(201, replies[0])
    assert all(reply == replies[0] for reply in replies), replies
    reference = created['reference']
    assert re.match(REFERENCE, reference), reference
    assert created['status'] == 'PENDING' and created['amount'] == '50000.00', created
    assert created['customerId'] == 1 and created['channel'] == 'ANGULAR', created
    expect(409, submit(amina, amount='50001.00', key=key))
    expect(400, http('/api/credits', amina, 'POST', {'amount': '50000.00', 'durationMonths': 48}))
    print('PASS: concurrent deposits with one key create one request, reused key with other terms is 409')

    for amount, months in (('999.99', 48), ('1000000.01', 48), ('5000.001', 48), ('-1', 48), ('abc', 48),
                           ('5000', 5), ('5000', 361), (None, 48), ('5000', None)):
        expect(400, submit(amina, amount, months))
    print('PASS: amounts and durations outside the limits are 400')

    other = expect(201, submit(youssef, '20000', 12))['reference']
    for base in (GATEWAY, DIRECT):
        expect(404, http(f'/api/credits/{reference}', youssef, base=base))
        expect(200, http(f'/api/credits/{reference}', amina, base=base))
        expect(200, http(f'/api/credits/{reference}', advisor, base=base))
        expect(403, decide(amina, reference, base=base))
    mine = expect(200, http('/api/credits?size=100', amina))['items']
    assert mine and all(item['customerId'] == 1 for item in mine), mine
    assert [item['createdAt'] for item in mine] == sorted((item['createdAt'] for item in mine), reverse=True)
    everyone = {item['reference'] for item in expect(200, http('/api/credits?size=100', advisor))['items']}
    assert {reference, other} <= everyone, everyone
    print("PASS: another client's request is 404, client decision is 403, lists are scoped and newest first")

    expect(400, decide(advisor, reference, reason='   '))
    expect(404, decide(advisor, 'CR-2026-UNKNOWN'))
    choices = ['ACCEPTED', 'REJECTED'] * 3
    with ThreadPoolExecutor(max_workers=6) as pool:
        results = list(pool.map(lambda choice: decide(advisor, reference, choice, 'Motif ' + choice), choices))
    assert sorted(status for status, _ in results) == [200] + [409] * 5, results
    winner = next(body for status, body in results if status == 200)
    final = expect(200, http(f'/api/credits/{reference}', amina))
    assert final == winner and final['reason'] == 'Motif ' + final['status'] and final['decidedAt'], final
    expect(409, decide(advisor, reference, 'REJECTED', 'Changement'))
    assert expect(200, http(f'/api/credits/{reference}', amina)) == final
    print('PASS: concurrent decisions give one 200, the others 409, and the first decision never changes')

    today = datetime.now(ZoneInfo('Africa/Casablanca')).date()
    after = expect(200, http('/api/credits/stats', advisor))
    decided = 'accepted' if final['status'] == 'ACCEPTED' else 'rejected'
    assert after[decided] == before[decided] + 1 and after['pending'] == before['pending'] + 1, (before, after)
    assert after['averageDecisionSeconds'] is not None, after
    in_period = expect(200, http(f'/api/credits/stats?from={today}&to={today}', advisor))
    assert in_period['pending'] + in_period['accepted'] + in_period['rejected'] >= 2, in_period
    future = today + timedelta(days=30)
    empty = expect(200, http(f'/api/credits/stats?from={future}&to={future}', advisor))
    assert empty == {'pending': 0, 'accepted': 0, 'rejected': 0, 'averageDecisionSeconds': None}, empty
    assert expect(200, http(f'/api/credits?from={future}', advisor))['items'] == []
    expect(400, http(f'/api/credits/stats?from={today}&to={today - timedelta(days=1)}', advisor))
    filtered = expect(200, http(f"/api/credits?status={final['status']}&size=100", advisor))['items']
    assert reference in {item['reference'] for item in filtered}
    assert all(item['status'] == final['status'] for item in filtered)
    print('PASS: statistics, period filter with both days included, status filter')


if __name__ == '__main__':
    main()
