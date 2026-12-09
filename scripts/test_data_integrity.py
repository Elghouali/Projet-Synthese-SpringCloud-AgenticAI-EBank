"""Disposable Compose integration: verify customer lifecycle and PostgreSQL constraints."""
import subprocess
from uuid import uuid4
from concurrent.futures import ThreadPoolExecutor
from auth import user_token
import smoke_test as api

def main():
    api.TOKEN=user_token('conseiller')
    email=f'audit-{uuid4().hex}@example.test'
    first=api.call('/api/customers','POST',{'name':'  Audit Customer  ','email':email.upper()})
    assert first['email']==email and first['name']=='Audit Customer'
    path='/api/customers/'+str(first['id'])
    assert api.call(path,'PUT',{'name':' Updated Customer ','email':email.upper()})['name']=='Updated Customer'
    api.expect_error(409,lambda:api.call(path,'PUT',{'name':'Invalid update','email':'AMINA@EXAMPLE.TEST'}))
    assert api.call(path)['name']=='Updated Customer'
    duplicate=f'race-{uuid4().hex}@example.test'
    def create(i):
        import urllib.error
        try:
            api.call('/api/customers','POST',{'name':'Concurrent Customer','email':duplicate.upper() if i else duplicate})
            return 201
        except urllib.error.HTTPError as ex:
            return ex.code
    with ThreadPoolExecutor(max_workers=2) as pool:
        assert sorted(pool.map(create,range(2)))==[201,409]
    assert len([c for c in api.call('/api/customers') if c['email']==duplicate])==1
    print('PASS: customer update, case-insensitive duplicate rejection and concurrent uniqueness',flush=True)
    sql="""
BEGIN;
SET CONSTRAINTS ALL IMMEDIATE;
DO $test$
DECLARE a varchar; missing varchar := 'audit-nonexistent-account'; actual text;
BEGIN
  SELECT id INTO STRICT a FROM bank_accounts LIMIT 1;
  IF EXISTS (SELECT 1 FROM bank_accounts WHERE id=missing) THEN
    RAISE EXCEPTION 'Unexpected fixture collision';
  END IF;
  BEGIN
    INSERT INTO account_operations VALUES ('audit-invalid-source','DEPOSIT',missing,NULL,1,now());
    RAISE EXCEPTION 'Orphan source accepted';
  EXCEPTION WHEN foreign_key_violation THEN
    GET STACKED DIAGNOSTICS actual = CONSTRAINT_NAME;
    IF actual <> 'fk_operation_source' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO account_operations VALUES ('audit-invalid-dest','TRANSFER',a,missing,1,now());
    RAISE EXCEPTION 'Orphan destination accepted';
  EXCEPTION WHEN foreign_key_violation THEN
    GET STACKED DIAGNOSTICS actual = CONSTRAINT_NAME;
    IF actual <> 'fk_operation_destination' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO account_operations VALUES ('audit-invalid-type','UNKNOWN',a,NULL,1,now());
    RAISE EXCEPTION 'Invalid type accepted';
  EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS actual = CONSTRAINT_NAME;
    IF actual <> 'ck_operation_type' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO account_operations VALUES ('audit-invalid-shape','TRANSFER',a,a,1,now());
    RAISE EXCEPTION 'Self-transfer accepted';
  EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS actual = CONSTRAINT_NAME;
    IF actual <> 'ck_operation_destination' THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO account_operations VALUES ('audit-invalid-zero','WITHDRAW',a,NULL,0,now());
    RAISE EXCEPTION 'Zero withdrawal accepted';
  EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS actual = CONSTRAINT_NAME;
    IF actual <> 'ck_operation_positive_amount' THEN RAISE; END IF;
  END;
END
$test$;
ROLLBACK;
"""
    subprocess.run(['docker','compose','exec','-T','ebank-db','psql','-X','-U','ebank_app','-d','ebank','-v','ON_ERROR_STOP=1'],input=sql,text=True,check=True,timeout=30)
    print('PASS: PostgreSQL rejects orphan references, invalid types, self-transfer and zero operations',flush=True)

if __name__=='__main__':main()
