"""Deterministic OpenAI-compatible fixture; test-only, no external calls."""
import json,time
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        try:
            req=json.loads(self.rfile.read(int(self.headers['Content-Length'])))
            messages=req['messages']
            tools=req.get('tools') or []
            results=[m for m in messages if m.get('role')=='tool']
            if results:
                assert any('customer' in str(m).lower() or '"id"' in str(m) or 'email' in str(m).lower() for m in results), 'No customer data'
                message={'role':'assistant','content':'MCP_FIXTURE_OK'}
                finish='stop'
            else:
                tool=next(t['function']['name'] for t in tools if 'listcustomers' in t['function']['name'].lower().replace('_',''))
                message={'role':'assistant','content':None,'tool_calls':[{'id':'fixture-call-1','type':'function','function':{'name':tool,'arguments':'{}'}}]}
                finish='tool_calls'
            result={'id':'chatcmpl-fixture','object':'chat.completion','created':int(time.time()),'model':req.get('model','fixture'),'choices':[{'index':0,'message':message,'finish_reason':finish}],'usage':{'prompt_tokens':1,'completion_tokens':1,'total_tokens':2}}
            data=json.dumps(result).encode()
            self.send_response(200)
        except Exception:
            data=b'{"error":{"message":"fixture rejected request","type":"invalid_request_error"}}'
            self.send_response(400)
        self.send_header('Content-Type','application/json')
        self.send_header('Content-Length',str(len(data)))
        self.end_headers();self.wfile.write(data)
    def log_message(self,*args): pass
ThreadingHTTPServer(('0.0.0.0',8000),Handler).serve_forever()
