import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const browser=await chromium.launch({headless:true});
try {
  for(const [username,advisor] of [['conseiller',true],['amina',false]]) {
    const context=await browser.newContext();
    try {
      const page=await context.newPage();
      const home=await page.goto('http://localhost:4200/',{waitUntil:'domcontentloaded'});
      assert.equal(home.headers()['x-content-type-options'],'nosniff');
      assert.equal(home.headers()['x-frame-options'],'DENY');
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
        }finally{unblock();await page.unroute('**/api/accounts/'+a.id+'/operations');}
        // Exercise actual Angular forms, HTTP writes, decimal inputs and error handling.
        await page.locator('input[name=balance]').fill('100,25');
        const created=page.waitForResponse(r=>r.url().endsWith('/api/accounts')&&r.request().method()==='POST');
        await page.getByRole('button',{name:'Créer le compte',exact:true}).click();
        const creation=await created;assert.equal(creation.status(),201);
        const account=await creation.json();assert.equal(account.balance,'100.25');
        await row(account.id).click();
        await page.locator('input[name=amount]').fill('0,75');
        const deposited=page.waitForResponse(r=>r.url().endsWith('/api/accounts/'+account.id+'/deposit'));
        await page.getByRole('button',{name:'Valider',exact:true}).click();
        const deposit=await deposited;assert.equal(deposit.status(),200);assert.equal((await deposit.json()).balance,'101.00');
        await page.waitForFunction(()=>document.querySelector('.operation-row strong')?.textContent==='DEPOSIT');
        await page.getByRole('button',{name:'Valider',exact:true}).isEnabled();
        await page.locator('select[name=action]').selectOption('withdraw');
        await page.locator('input[name=amount]').fill('102');
        const rejected=page.waitForResponse(r=>r.url().endsWith('/api/accounts/'+account.id+'/withdraw'));
        await page.getByRole('button',{name:'Valider',exact:true}).click();
        assert.equal((await rejected).status(),409);
        await page.locator('.alert.err').waitFor();
        assert.equal((await row(account.id).locator('.amount').innerText()).replace(/\s/g,''),'101,00MAD');
        console.log('PASS: actual browser create, decimal deposit and rejected overdraft');
      }
      const heading=name=>page.getByRole('heading',{level:1,name,exact:true}).waitFor({timeout:30000});
      await page.goto('http://localhost:4200/comptes',{waitUntil:'domcontentloaded'});
      await heading('Comptes bancaires');
      await page.goto('http://localhost:4200/assistant',{waitUntil:'domcontentloaded'});
      await page.waitForURL(url=>url.pathname===(advisor?'/assistant':'/')&&!url.hash,{timeout:30000,waitUntil:'domcontentloaded'});
      await heading(advisor?'Assistant bancaire intelligent':'Tableau de bord');
      await page.goto('http://localhost:4200/page-inconnue',{waitUntil:'domcontentloaded'});
      await page.waitForURL(url=>url.pathname==='/'&&!url.hash,{timeout:30000,waitUntil:'domcontentloaded'});
      await heading('Tableau de bord');
      console.log('PASS: direct links, advisor route guard and unknown route redirect for',username);
      await page.getByRole('button',{name:'Déconnexion',exact:true}).click();
      await page.locator('#username').waitFor({timeout:30000});
      console.log('PASS: browser login, scoped API, role-specific interface and logout for',username);
    } finally { await context.close(); }
  }
} finally { await browser.close(); }
