#!/usr/bin/env python3
"""Integration smoke tests after Eureka, services and Gateway have started."""
from __future__ import annotations
import json, sys, time, urllib.error, urllib.request
from decimal import Decimal
from auth import user_token
BASE = 'http://localhost:8080'
TOKEN = None

def call(path: str, method: str='GET', payload:dict|None=None, token=None, base=BASE):
    data=json.dumps(payload).encode('utf-8') if payload is not None else None
    headers={'Content-Type':'application/json'}
    actual_token=TOKEN if token is None else token
    if actual_token: headers['Authorization']='Bearer '+actual_token
    request=urllib.request.Request(base+path,data=data,headers=headers,method=method)
    with urllib.request.urlopen(request,timeout=12) as reply:
        raw=reply.read();return json.loads(raw) if raw else None

def wait(path):
    for _ in range(60):
        try:return call(path)
        except (OSError, urllib.error.URLError, ValueError):time.sleep(3)
    raise RuntimeError('Gateway unavailable: '+path)

def expect_error(code, operation):
    try: operation()
    except urllib.error.HTTPError as ex:
        assert ex.code==code, f'Expected HTTP {code}, got {ex.code}'
    else: raise AssertionError(f'Expected HTTP {code}')

def main():
    global TOKEN
    TOKEN=user_token('conseiller')
    client=user_token('amina')
    other=user_token('youssef')
    expect_error(401,lambda:call('/api/accounts',token=''))
    expect_error(401,lambda:call('/api/accounts',token='invalid'))
    expect_error(401,lambda:call('/api/customers',token='',base='http://localhost:8081'))
    expect_error(401,lambda:call('/api/accounts',token='',base='http://localhost:8082'))
    import base64
    header,payload,signature=client.split('.')
    claims=json.loads(base64.urlsafe_b64decode(payload+'='*(-len(payload)%4)))
    assert str(claims['customer_id'])=='1', 'Unexpected customer identity'
    claims['customer_id']='2'
    forged=base64.urlsafe_b64encode(json.dumps(claims).encode()).decode().rstrip('=')
    expect_error(401,lambda:call('/api/accounts',token='.'.join((header,forged,signature))))
    users=wait('/api/customers');assert {1,2}.issubset({u['id'] for u in users}), 'Missing local demo customer fixtures'
    wait('/api/accounts')
    print('PASS: customer and account routes ready',flush=True)
    acc=call('/api/accounts','POST',{'customerId':1,'type':'CURRENT','initialBalance':1000})
    account_id=acc['id']
    acc=call(f'/api/accounts/{account_id}/deposit','POST',{'amount':200});assert Decimal(str(acc['balance']))==Decimal('1200')
    acc=call(f'/api/accounts/{account_id}/withdraw','POST',{'amount':50});assert Decimal(str(acc['balance']))==Decimal('1150')
    try:
        call(f'/api/accounts/{account_id}/withdraw','POST',{'amount':1151})
        raise AssertionError('Overdraft was accepted')
    except urllib.error.HTTPError as ex:
        assert ex.code==409, f'Expected 409, got {ex.code}'
    persisted=call(f'/api/accounts/{account_id}')
    assert Decimal(str(persisted['balance']))==Decimal('1150')
    ops=call(f'/api/accounts/{account_id}/operations')
    assert len(ops)>=3 and ops[0]['operationType']=='WITHDRAW'
    assert call('/api/accounts/'+account_id,token=client)['id']==account_id
    expect_error(404,lambda:call('/api/accounts/'+account_id,token=other))
    expect_error(404,lambda:call('/api/accounts/'+account_id+'/operations',token=other,base='http://localhost:8082'))
    expect_error(403,lambda:call('/api/accounts/'+account_id+'/deposit','POST',{'amount':1},token=client))
    expect_error(404,lambda:call('/api/customers/2',token=client,base='http://localhost:8081'))
    expect_error(403,lambda:call('/api/chat/ask','POST',{'message':'test'},token=client))
    assert all(a['customerId']==1 for a in call('/api/accounts',token=client))
    print('PASS: signed Keycloak tokens, ownership, direct-service authorization and write restrictions')
    if len(sys.argv)>1:
        from pathlib import Path
        Path(sys.argv[1]).write_text(account_id,encoding='utf-8')
    print('PASS: customer→Feign→ebank→Gateway; create/deposit/withdraw/history',account_id)

if __name__ == '__main__':
    try:main()
    except Exception as ex:print('FAIL:',ex,file=sys.stderr);sys.exit(1)
