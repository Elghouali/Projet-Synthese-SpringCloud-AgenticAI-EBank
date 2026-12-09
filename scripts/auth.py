"""Local demo authentication using real OAuth authorization-code + PKCE, never password grant."""
import base64, hashlib, json, os, secrets, time, urllib.parse, urllib.request, urllib.error
from http.cookiejar import CookieJar
from html.parser import HTMLParser

ISSUER='http://localhost:8180/realms/ebank'
REDIRECT='http://localhost:4200/'
PASSWORD='EbankDemo-2026!'

class LoginForm(HTMLParser):
    def __init__(self):
        super().__init__()
        self.action=None
    def handle_starttag(self, tag, attrs):
        attrs=dict(attrs)
        if tag=='form' and attrs.get('id')=='kc-form-login':
            self.action=attrs.get('action')

class CaptureRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if newurl.startswith(REDIRECT):
            return None
        return super().redirect_request(req,fp,code,msg,headers,newurl)

def post_token(data):
    req=urllib.request.Request(ISSUER+'/protocol/openid-connect/token',
        data=urllib.parse.urlencode(data).encode(),headers={'Content-Type':'application/x-www-form-urlencoded'})
    with urllib.request.urlopen(req,timeout=20) as res:
        return json.load(res)['access_token']

def user_token(username):
    verifier=secrets.token_urlsafe(64)
    challenge=base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).decode().rstrip('=')
    state=secrets.token_urlsafe(24)
    query=urllib.parse.urlencode({'client_id':'ebank-web','redirect_uri':REDIRECT,'response_type':'code',
        'scope':'openid','state':state,'code_challenge':challenge,'code_challenge_method':'S256'})
    opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(CookieJar()),CaptureRedirect())
    with opener.open(ISSUER+'/protocol/openid-connect/auth?'+query,timeout=20) as res:
        parser=LoginForm()
        parser.feed(res.read().decode())
        action=urllib.parse.urljoin(res.url,parser.action or '')
    assert action.startswith(ISSUER+'/login-actions/'), 'Keycloak login form missing'
    req=urllib.request.Request(action,data=urllib.parse.urlencode({'username':username,'password':PASSWORD}).encode())
    try:
        with opener.open(req,timeout=20) as res:
            raise AssertionError('Expected authorization code redirect; login may have failed')
    except urllib.error.HTTPError as ex:
        assert ex.code in (302,303), ex.code
        location=ex.headers['Location']
        assert location.startswith(REDIRECT), location
        params=urllib.parse.parse_qs(urllib.parse.urlsplit(location).query)
        assert params.get('state')==[state] and 'code' in params, 'Invalid OAuth redirect'
    return post_token({'grant_type':'authorization_code','client_id':'ebank-web','redirect_uri':REDIRECT,
        'code':params['code'][0],'code_verifier':verifier})

def mcp_token():
    return post_token({'grant_type':'client_credentials','client_id':'ebank-mcp',
        'client_secret':os.getenv('MCP_CLIENT_SECRET','local_mcp_demo_only')})
