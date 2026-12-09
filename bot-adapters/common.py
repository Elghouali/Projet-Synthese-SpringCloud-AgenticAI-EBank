"""Allowlisted local demo bot transport; machine identity has chat permission only."""
from __future__ import annotations
import json, os, time, threading, urllib.request, urllib.error, urllib.parse

CHATBOT_ENDPOINT = os.getenv('CHATBOT_ENDPOINT', 'http://localhost:8080/api/chat/ask')
TOKEN_URL = os.getenv('BOT_TOKEN_URL','http://localhost:8180/realms/ebank/protocol/openid-connect/token')
_lock=threading.Lock()
_token=''
_refresh=0.0

def allowed_ids(name: str) -> set[str]:
    return {s.strip() for s in os.getenv(name, '').split(',') if s.strip()}

def access_token():
    global _token,_refresh
    with _lock:
        if _token and time.monotonic()<_refresh:
            return _token
        secret=os.environ.get('BOT_CLIENT_SECRET','').strip()
        if not secret:
            raise ValueError('Set BOT_CLIENT_SECRET for local bot')
        data=urllib.parse.urlencode({'grant_type':'client_credentials','client_id':'ebank-bots','client_secret':secret}).encode()
        req=urllib.request.Request(TOKEN_URL,data=data,headers={'Content-Type':'application/x-www-form-urlencoded'})
        with urllib.request.urlopen(req,timeout=10) as res:
            result=json.load(res)
        _token=result['access_token']
        _refresh=time.monotonic()+max(1,int(result.get('expires_in',60))-30)
        return _token

def ask_chatbot(message: str) -> str:
    if not message.strip():
        return 'Veuillez écrire une question.'
    try:
        data=json.dumps({'message':message[:3000]}).encode()
        req=urllib.request.Request(CHATBOT_ENDPOINT,data=data,headers={'Content-Type':'application/json','Authorization':'Bearer '+access_token()},method='POST')
        with urllib.request.urlopen(req,timeout=60) as response:
            return str(json.load(response).get('reply','Aucune réponse'))[:3900]
    except (OSError,ValueError,KeyError):
        return 'Service AI momentanément indisponible. Vérifiez le chatbot et sa configuration.'
