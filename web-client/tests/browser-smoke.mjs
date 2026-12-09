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
      const accountResponse=await accounts;
      assert.equal(accountResponse.status(),200);
      const data=await accountResponse.json();
      assert.equal((await customers).status(),200);
      await page.getByRole('heading',{name:'Tableau de bord',exact:true}).waitFor();
      await page.locator('nav button').filter({hasText:'Comptes'}).click();
      await page.getByRole('heading',{name:'Comptes bancaires',exact:true}).first().waitFor();
      assert.equal(await page.getByRole('heading',{name:'Ouvrir un compte',exact:true}).count(),advisor?1:0);
      assert.equal(await page.locator('nav button').filter({hasText:'Agent AI'}).count(),advisor?1:0);
      if(advisor){
        // The CI transfer suite creates at least two accounts. Test real responses in reversed order.
        assert(data.length>=2,'Transfer fixtures required for UI regression');
        const a=data[0],b=data[1];
        const row=id=>page.locator('.account-row').filter({hasText:id.slice(0,8)+'…'+id.slice(-4)});
        let unblock,entered;
        const gate=new Promise(resolve=>unblock=resolve);
        const started=new Promise(resolve=>entered=resolve);
        await page.route('**/api/accounts/'+a.id+'/operations',async route=>{
          const response=await route.fetch();entered();await gate;await route.fulfill({response});
        });
        try{
          await row(a.id).click();
          await started;
          const received=page.waitForResponse(r=>r.url().endsWith('/api/accounts/'+b.id+'/operations'));
          await row(b.id).click();
          const second=await received;
          const expected=await second.json();
          await page.waitForFunction(n=>document.querySelectorAll('.operation-row').length===n,expected.length);
          const snapshot=await page.locator('.operation-row').allTextContents();
          const stale=page.waitForResponse(r=>r.url().endsWith('/api/accounts/'+a.id+'/operations'));
          unblock();await stale;
          await page.waitForTimeout(300);
          assert.deepEqual(await page.locator('.operation-row').allTextContents(),snapshot);
          const huge=data.find(a=>a.balance==='99999999999999999.99');
          assert(huge,'large exact decimal fixture missing');
          const text=(await row(huge.id).locator('.amount').innerText()).replace(/[\s.]/g,'');
          assert.equal(text,'99999999999999999,99MAD');
          console.log('PASS: late history response ignored and large decimal rendered exactly');
        }finally{unblock();}
      }
      await page.getByRole('button',{name:'Déconnexion',exact:true}).click();
      await page.locator('#username').waitFor({timeout:30000});
      console.log('PASS: browser login, scoped API, role-specific interface and logout for',username);
    } finally { await context.close(); }
  }
} finally { await browser.close(); }
