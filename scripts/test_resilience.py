"""Disposable Compose integration only: stop Customer Service, prove fail-closed then recovery."""
import subprocess,time,urllib.error
from uuid import uuid4
from auth import user_token
import smoke_test as api

def compose(*args):
    subprocess.run(['docker','compose',*args],check=True,timeout=120)

def main():
    api.TOKEN=user_token('conseiller')
    base='http://localhost:8082'
    path='/api/accounts'
    payload={'customerId':1,'type':'CURRENT','initialBalance':30}
    existing=api.call(path,'POST',payload,base=base)['id']
    before={a['id'] for a in api.call(path,base=base)}
    key=str(uuid4())
    api.expect_error(404,lambda:api.call(path,'POST',{'customerId':99999999,'type':'CURRENT','initialBalance':1},base=base))
    compose('stop','customer-service')
    try:
        api.expect_error(503,lambda:api.call(path,'POST',payload,key=key,base=base,timeout=15))
        assert {a['id'] for a in api.call(path,base=base)}==before
        # Existing-account operations don't depend on Customer Service.
        assert api.call(path+'/'+existing+'/deposit','POST',{'amount':2},base=base)['balance']=='32.00'
        print('PASS: customer outage rejects account creation without phantom account; existing operations available',flush=True)
    finally:
        compose('up','-d','--no-deps','--no-build','--pull','never','--wait','--wait-timeout','90','customer-service')
    # Replaying exactly the failed command with its original key is safe after a failed/rolled-back request.
    deadline=time.monotonic()+75
    while True:
        try:
            result=api.call(path,'POST',payload,key=key,base=base,timeout=15)
            break
        except (OSError,urllib.error.URLError) as ex:
            if isinstance(ex,urllib.error.HTTPError) and ex.code!=503:raise
            if time.monotonic()>=deadline:raise
            time.sleep(3)
    assert result==api.call(path,'POST',payload,key=key,base=base)
    assert {a['id'] for a in api.call(path,base=base)}==before|{result['id']}
    assert len(api.call(path+'/'+result['id']+'/operations',base=base))==1
    api.wait('/api/customers')
    print('PASS: customer recovery and same-key replay create exactly one account',flush=True)

if __name__=='__main__':main()
