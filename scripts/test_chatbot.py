"""Test real OAuth, Spring AI -> MCP tool round trip with deterministic model fixture."""
import sys,os
from auth import user_token,post_token
from smoke_test import call,expect_error
advisor=user_token('conseiller')
client=user_token('amina')
bot=post_token({'grant_type':'client_credentials','client_id':'ebank-bots','client_secret':os.getenv('BOT_CLIENT_SECRET','local_bot_demo_only')})
direct='http://localhost:8083'
expect_error(401,lambda:call('/api/chat/ask','POST',{'message':'test'},token='',base=direct))
expect_error(403,lambda:call('/api/chat/ask','POST',{'message':'test'},token=client,base=direct))
expect_error(403,lambda:call('/api/accounts',token=bot))
expect_error(403,lambda:call('/api/customers',token=bot,base='http://localhost:8081'))
print('PASS: chatbot and bot role restrictions',flush=True)
assert call('/api/chat/ask','POST',{'message':'CI_MODEL_CONNECTIVITY_PROBE'},token=advisor,base=direct,timeout=60)['reply']=='MODEL_FIXTURE_OK'
print('PASS: Spring AI model connectivity (fixture)',flush=True)
assert call('/api/chat/ask','POST',{'message':'List customers'},token=advisor,base=direct,timeout=60)['reply']=='MCP_FIXTURE_OK'
print('PASS: Spring AI actual MCP tool round trip',flush=True)
# Wait only on an idempotent GET until Eureka has exposed the new chat route.
from smoke_test import wait
import smoke_test
smoke_test.TOKEN=advisor
wait('/api/chat/health')
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'bot-adapters'))
os.environ.setdefault('BOT_CLIENT_SECRET','local_bot_demo_only')
from common import ask_chatbot
assert ask_chatbot('List customers')=='MCP_FIXTURE_OK'
print('PASS: JWT chatbot protection, actual Spring AI MCP tool call and bot gateway authentication (model fixture)')

# Simulate a provider failure without changing the real service security or banking data.
expect_error(503,lambda:call('/api/chat/ask','POST',{'message':'CI_MODEL_FAILURE_PROBE'},token=advisor,base=direct,timeout=60))
assert isinstance(call('/api/accounts',token=advisor),list)
assert call('/api/chat/ask','POST',{'message':'List customers'},token=advisor,base=direct,timeout=60)['reply']=='MCP_FIXTURE_OK'
print('PASS: upstream model failure isolated from banking; next AI request recovers',flush=True)
