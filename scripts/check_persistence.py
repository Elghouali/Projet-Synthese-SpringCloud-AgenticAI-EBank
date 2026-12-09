#!/usr/bin/env python3
"""Check the account produced by smoke_test.py after a service restart."""
from pathlib import Path
from decimal import Decimal
import sys
import smoke_test
from auth import user_token
smoke_test.TOKEN=user_token('conseiller')
from smoke_test import wait

account_id=Path(sys.argv[1]).read_text(encoding='utf-8').strip()
account=wait('/api/accounts/'+account_id)
assert Decimal(str(account['balance'])) == Decimal('1150'), account
ops=wait('/api/accounts/'+account_id+'/operations')
assert len(ops)>=3, ops
print('PASS: account and operations survived restart')
