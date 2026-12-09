#!/usr/bin/env python3
"""MCP protocol smoke checks for both demo servers (not authentication tests)."""
import json
import sys
import urllib.request
import urllib.error
from auth import credit_channel_token,mcp_token,user_token
TOKEN=None

def exchange(port, method, params=None, session=None, notification=False, version='2025-03-26', token=None):
    payload={'jsonrpc':'2.0','method':method}
    if not notification:
        payload['id']=1
    if params is not None:
        payload['params']=params
    headers={'Content-Type':'application/json','Accept':'application/json, text/event-stream',
             'MCP-Protocol-Version':version}
    if token or TOKEN: headers['Authorization']='Bearer '+(token or TOKEN)
    if session:
        headers['Mcp-Session-Id']=session
    req=urllib.request.Request(f'http://localhost:{port}/mcp',
        data=json.dumps(payload).encode(),headers=headers,method='POST')
    with urllib.request.urlopen(req,timeout=20) as response:
        sid=response.headers.get('Mcp-Session-Id')
        if notification:
            assert response.status in (200,202,204), response.status
            return None,sid
        if response.headers.get_content_type()=='text/event-stream':
            parts=[]
            for line in response:
                line=line.decode().rstrip('\r\n')
                if line.startswith('data:'):
                    parts.append(line[5:].lstrip())
                elif not line and parts:
                    msg=json.loads('\n'.join(parts))
                    parts=[]
                    if msg.get('id')==1:
                        break
            else:
                raise AssertionError('No JSON-RPC response')
        else:
            msg=json.load(response)
        assert msg.get('jsonrpc')=='2.0' and msg.get('id')==1, msg
        assert 'error' not in msg and 'result' in msg, msg
        return msg['result'],sid

def main():
    global TOKEN
    client=user_token('amina')
    credit_channel=credit_channel_token()
    for port in (8081,8082):
        for refused in (client,credit_channel):
            try: exchange(port,'tools/list',{},token=refused)
            except urllib.error.HTTPError as ex: assert ex.code==403, ex.code
            else: raise AssertionError('Unauthorized identity reached privileged MCP endpoint')
    print('PASS: clients and the credit channel cannot reach the banking MCP servers')
    TOKEN=mcp_token()
    for port,expected,tool in [(8081,{'listCustomers','getCustomer'},'listCustomers'),
                               (8082,{'listBankAccounts','getBankAccount','accountsForCustomer','getAccountOperations'},'listBankAccounts')]:
        initial,sid=exchange(port,'initialize',{'protocolVersion':'2025-03-26','capabilities':{},
                                                'clientInfo':{'name':'smoke-test','version':'1.0'}})
        version=initial['protocolVersion']
        exchange(port,'notifications/initialized',session=sid,notification=True,version=version)
        result,_=exchange(port,'tools/list',{},sid,version=version)
        names={item['name'] for item in result['tools']}
        assert names==expected, names
        call,_=exchange(port,'tools/call',{'name':tool,'arguments':{}},sid,version=version)
        assert not call.get('isError',False), call
        print('PASS: MCP handshake, exact tool list and read-only tool call on',port)

if __name__=='__main__':
    try:
        main()
    except Exception as ex:
        print('FAIL: MCP:',str(ex),file=sys.stderr)
        sys.exit(1)
