"""Strict deterministic OpenAI-compatible fixture; logs protocol metadata, never request contents."""
import json,re,time
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer

class Handler(BaseHTTPRequestHandler):
    protocol_version='HTTP/1.1'
    def reply(self,status,obj):
        data=json.dumps(obj).encode()
        self.send_response(status)
        self.send_header('Content-Type','application/json')
        self.send_header('Content-Length',str(len(data)))
        self.end_headers()
        self.wfile.write(data)
    def do_GET(self):
        self.reply(200 if self.path=='/health' else 404,{'status':'ready'})
    def read_json(self):
        if self.headers.get('Transfer-Encoding','').lower()=='chunked':
            chunks=[]
            total=0
            while True:
                size=int(self.rfile.readline().split(b';',1)[0],16)
                if not size:
                    while self.rfile.readline() not in (b'\r\n',b'\n',b''): pass
                    break
                total+=size
                if total>2_000_000: raise ValueError('Request too large')
                chunks.append(self.rfile.read(size))
                if self.rfile.read(2)!=b'\r\n': raise ValueError('Bad chunk ending')
            return json.loads(b''.join(chunks))
        size=int(self.headers.get('Content-Length','0'))
        if not 0<size<=2_000_000: raise ValueError('Invalid content length')
        return json.loads(self.rfile.read(size))
    def do_POST(self):
        stage='parse'
        try:
            if self.path!='/v1/chat/completions':
                self.reply(404,{'error':{'message':'Unexpected fixture endpoint','type':'invalid_request_error'}})
                print('FIXTURE reject: unexpected endpoint',flush=True)
                return
            req=self.read_json()
            messages=req['messages']
            tools=req.get('tools') or []
            results=[m for m in messages if m.get('role')=='tool']
            print('FIXTURE request: messages=%d tools=%d tool_results=%d'%(len(messages),len(tools),len(results)),flush=True)
            stage='select'
            # Groq refuses a request that repeats the reasoning of the model.
            if any('reasoning_content' in m for m in messages):
                raise ValueError('Reasoning sent back to the model')
            if any(m.get('role')=='user' and m.get('content')=='CI_MODEL_SLOW_PROBE' for m in messages):
                time.sleep(15)
            if any(m.get('role')=='user' and m.get('content')=='CI_MODEL_FAILURE_PROBE' for m in messages):
                print('FIXTURE deliberate upstream 503',flush=True)
                self.reply(503,{'error':{'message':'Fixture temporarily unavailable','type':'server_error'}})
                return
            if results:
                stage='verify-tool-data'
                # Require real returned customer data, not a tool error or fabricated completion.
                contents=' '.join(str(m.get('content','')) for m in results).lower()
                accounts=any(m.get('role')=='user' and m.get('content')=='CI_LIST_ACCOUNTS' for m in messages)
                expected=('balance','customerid') if accounts else ('email','id','name')
                if any(field not in contents for field in expected):
                    raise ValueError('Expected result fields missing')
                message={'role':'assistant','content':'ACCOUNTS_FIXTURE_OK' if accounts else 'MCP_FIXTURE_OK'}
                finish='stop'
                print('FIXTURE verified customer tool response',flush=True)
            elif any(m.get('role')=='user' and m.get('content')=='CI_MODEL_CONNECTIVITY_PROBE' for m in messages):
                message={'role':'assistant','content':'MODEL_FIXTURE_OK'}
                finish='stop'
                print('FIXTURE basic model connectivity',flush=True)
            elif [t['function']['name'] for t in tools]==['prepareDraft']:
                print('FIXTURE available tool names: prepareDraft',flush=True)
                said=str(next(m['content'] for m in reversed(messages) if m.get('role')=='user'))
                values=re.search(r'(\d[\d ]*) sur (\d+) ans',said)
                if values:
                    arguments={'amount':values[1].replace(' ',''),'durationMonths':int(values[2])*12}
                    message={'role':'assistant','content':'','tool_calls':[{'id':'fixture-call-1','type':'function','function':{'name':'prepareDraft','arguments':json.dumps(arguments)}}]}
                    finish='tool_calls'
                else:
                    message={'role':'assistant','content':'Votre demande est déposée.'}
                    finish='stop'
            else:
                def normalized(name):return ''.join(c for c in name.lower() if c.isalnum())
                names=[t['function']['name'] for t in tools]
                print('FIXTURE available tool names: '+','.join(names),flush=True)
                tool=next(n for n in names if normalized(n).endswith('listbankaccounts' if any(m.get('content')=='CI_LIST_ACCOUNTS' for m in messages) else 'listcustomers'))
                message={'role':'assistant','content':'','tool_calls':[{'id':'fixture-call-1','type':'function','function':{'name':tool,'arguments':'{}'}}]}
                finish='tool_calls'
                print('FIXTURE requesting customer tool',flush=True)
            stage='respond'
            message['reasoning']='fixture reasoning'
            self.reply(200,{'id':'chatcmpl-fixture','object':'chat.completion','created':int(time.time()),'model':req.get('model','fixture'),'choices':[{'index':0,'message':message,'finish_reason':finish}],'usage':{'prompt_tokens':1,'completion_tokens':1,'total_tokens':2}})
        except Exception as ex:
            print('FIXTURE rejected stage='+stage+' type='+type(ex).__name__,flush=True)
            self.reply(400,{'error':{'message':'fixture rejected stage '+stage,'type':'invalid_request_error'}})
    def log_message(self,*args): pass
ThreadingHTTPServer(('0.0.0.0',8000),Handler).serve_forever()
