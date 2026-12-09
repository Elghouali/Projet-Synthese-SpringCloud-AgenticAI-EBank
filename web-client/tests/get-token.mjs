// Local test helper only. Never log tokens or run against an external server.
import { chromium } from 'playwright';

const username=process.argv[2];
const users=new Set(['conseiller','amina','youssef']);
if(!users.has(username)) {
  console.error('Unknown local demo user');
  process.exit(1);
}

let browser;
try {
  browser=await chromium.launch({headless:true});
  const context=await browser.newContext();
  const page=await context.newPage();
  await page.goto('http://localhost:4200/',{waitUntil:'domcontentloaded',timeout:45000});
  await page.locator('#username').fill(username,{timeout:30000});
  await page.locator('#password').fill('EbankDemo-2026!');
  const exchange=page.waitForResponse(response=>{
    const request=response.request();
    return response.url()==='http://localhost:8180/realms/ebank/protocol/openid-connect/token'
      && request.method()==='POST'
      && new URLSearchParams(request.postData()??'').get('grant_type')==='authorization_code';
  },{timeout:45000});
  await page.locator('#kc-login').click();
  const response=await exchange;
  if(response.status()!==200) throw new Error('OIDC token exchange HTTP '+response.status());
  const token=(await response.json()).access_token;
  if(typeof token!=='string'||token.split('.').length!==3)throw new Error('No access token returned');
  process.stdout.write(token);
} catch(error) {
  // Only controlled diagnostics; do not dump response bodies, headers or authorization codes.
  console.error('OIDC browser flow unsuccessful: '+(error?.name??'Error'));
  process.exitCode=1;
} finally {
  await browser?.close();
}
