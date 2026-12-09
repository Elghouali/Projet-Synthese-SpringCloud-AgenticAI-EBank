"""PostgreSQL transactional and concurrent transfer integration tests (synthetic data only)."""
from concurrent.futures import ThreadPoolExecutor
from decimal import Decimal
from uuid import uuid4
from auth import user_token
import smoke_test as api

def main():
    api.TOKEN=user_token('conseiller')
    client=user_token('amina')
    def create(customer,balance,key=None):
        return api.call('/api/accounts','POST',{'customerId':customer,'type':'CURRENT','initialBalance':str(balance)},key=key,exact_money=True)
    def balance(a):
        return Decimal(str(api.call('/api/accounts/'+a,exact_money=True)['balance']))
    def history(a):
        return api.call('/api/accounts/'+a+'/operations',exact_money=True)
    def transfer(a,b,amount,key=None,token=None):
        return api.call('/api/accounts/'+a+'/transfer','POST',{'destinationAccountId':b,'amount':str(amount)},key=key,token=token,timeout=25,exact_money=True)
    a=create(1,1000)['id']
    b=create(2,500)['id']
    key=str(uuid4())
    result=transfer(a,b,'125.25',key)
    assert Decimal(str(result['balance']))==Decimal('874.75')
    assert balance(a)==Decimal('874.75') and balance(b)==Decimal('625.25')
    first=history(a);second=history(b)
    assert len(first)==len(second)==2
    event=first[0]
    assert event==second[0] and event['operationType']=='TRANSFER'
    assert event['sourceId']==a and event['destinationId']==b and Decimal(str(event['amount']))==Decimal('125.25')
    assert transfer(a,b,'125.2500'.rstrip('0'),key)==result
    api.expect_error(409,lambda:transfer(a,b,'125.26',key))
    assert history(a)==first and history(b)==second
    assert balance(a)+balance(b)==1500
    print('PASS: transfer conservation, shared history and idempotent replay',flush=True)
    for amount in ['0','-1','0.001','50000.01']:
        api.expect_error(400,lambda amount=amount:transfer(a,b,amount))
    api.expect_error(400,lambda:transfer(a,a,1))
    api.expect_error(404,lambda:transfer(a,str(uuid4()),1))
    api.expect_error(403,lambda:transfer(a,b,1,token=client))
    api.expect_error(409,lambda:transfer(a,b,1000))
    assert history(a)==first and history(b)==second
    assert balance(a)==Decimal('874.75') and balance(b)==Decimal('625.25')
    print('PASS: invalid transfers, ownership/role restrictions and insufficient funds leave no changes',flush=True)
    # Receiver overflow happens AFTER sender.withdraw inside the real service transaction.
    full=create(2,'99999999999999999.99')['id']
    assert api.call('/api/accounts/'+full)['balance']=='99999999999999999.99'
    original_full=history(full)
    assert original_full[0]['amount']=='99999999999999999.99'
    failed_key=str(uuid4())
    api.expect_error(409,lambda:transfer(a,full,1,failed_key))
    assert balance(a)==Decimal('874.75') and balance(full)==Decimal('99999999999999999.99')
    assert history(a)==first and history(full)==original_full
    api.call('/api/accounts/'+full+'/withdraw','POST',{'amount':1})
    transfer(a,full,1,failed_key) # the failed idempotency claim must also have rolled back
    assert balance(a)==Decimal('873.75') and balance(full)==Decimal('99999999999999999.99')
    assert len(history(a))==3 and len(history(full))==3
    print('PASS: atomic rollback on destination overflow and reuse of failed operation key',flush=True)
    x=create(1,1000)['id'];y=create(2,1000)['id']
    # Bidirectional transfers force contention on the same pair of rows.
    def race(i):
        return transfer(x,y,10) if i%2==0 else transfer(y,x,10)
    with ThreadPoolExecutor(max_workers=8) as pool:
        results=list(pool.map(race,range(16)))
    assert len(results)==16
    assert balance(x)==balance(y)==Decimal('1000')
    xhist=history(x);yhist=history(y)
    assert len(xhist)==len(yhist)==17
    assert {e['id'] for e in xhist if e['operationType']=='TRANSFER'}=={e['id'] for e in yhist if e['operationType']=='TRANSFER'}
    print('PASS: 16 concurrent bidirectional transfers, no lost updates or duplicate history',flush=True)

if __name__=='__main__':main()
