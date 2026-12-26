"""Authenticate demo users through the actual Angular/Keycloak PKCE browser flow."""
import json, os, subprocess, urllib.parse, urllib.request
from pathlib import Path

ISSUER='http://localhost:8180/realms/ebank'
BROWSER_HELPER=Path(__file__).resolve().parents[1]/'web-client'/'tests'/'get-token.mjs'

def post_token(data):
    req=urllib.request.Request(ISSUER+'/protocol/openid-connect/token',
        data=urllib.parse.urlencode(data).encode(),headers={'Content-Type':'application/x-www-form-urlencoded'})
    with urllib.request.urlopen(req,timeout=20) as res:
        return json.load(res)['access_token']

def user_token(username):
    try:
        result=subprocess.run(['node',str(BROWSER_HELPER),username],
            capture_output=True,text=True,encoding='utf-8',timeout=120,check=False)
    except FileNotFoundError as ex:
        raise RuntimeError('Install Node.js 22 and Playwright as documented in README') from ex
    if result.returncode:
        raise RuntimeError('Browser login failed for '+username+': '+result.stderr.strip()[:500])
    token=result.stdout.strip()
    if len(token.split('.'))!=3:
        raise RuntimeError('Browser did not return a JWT')
    return token

def mcp_token():
    return post_token({'grant_type':'client_credentials','client_id':'ebank-mcp',
        'client_secret':os.getenv('MCP_CLIENT_SECRET','local_mcp_demo_only')})

def credit_channel_token():
    return post_token({'grant_type':'client_credentials','client_id':'ebank-credit-channel',
        'client_secret':os.getenv('CREDIT_CHANNEL_CLIENT_SECRET','local_credit_channel_demo_only')})
