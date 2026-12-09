import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const browser=await chromium.launch({headless:true});
try {
  for(const [username,advisor] of [['conseiller',true],['amina',false]]) {
    const context=await browser.newContext();
    try {
      const page=await context.newPage();
      await page.goto('http://localhost:4200/',{waitUntil:'domcontentloaded'});
      await page.locator('#username').fill(username);
      await page.locator('#password').fill('EbankDemo-2026!');
      const accounts=page.waitForResponse(r=>r.url().includes('/api/accounts') && r.request().method()==='GET',{timeout:60000});
      const customers=page.waitForResponse(r=>r.url().includes('/api/customers') && r.request().method()==='GET',{timeout:60000});
      await page.locator('#kc-login').click();
      assert.equal((await accounts).status(),200);
      assert.equal((await customers).status(),200);
      await page.getByRole('heading',{name:'Tableau de bord',exact:true}).waitFor();
      await page.locator('nav button').filter({hasText:'Comptes'}).click();
      await page.getByRole('heading',{name:'Comptes bancaires',exact:true}).first().waitFor();
      assert.equal(await page.getByRole('heading',{name:'Ouvrir un compte',exact:true}).count(),advisor?1:0);
      assert.equal(await page.locator('nav button').filter({hasText:'Agent AI'}).count(),advisor?1:0);
      await page.getByRole('button',{name:'Déconnexion',exact:true}).click();
      await page.locator('#username').waitFor({timeout:30000});
      console.log('PASS: browser login, scoped API, role-specific interface and logout for',username);
    } finally { await context.close(); }
  }
} finally { await browser.close(); }
