import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const HOME = 'http://localhost:4200';
const REASON = '<b>Dossier</b> complet & vérifié';

async function login(browser, username) {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto(HOME + '/', { waitUntil: 'domcontentloaded' });
  await page.locator('#username').fill(username);
  await page.locator('#password').fill('EbankDemo-2026!');
  await page.locator('#kc-login').click();
  await page.getByRole('heading', { level: 1, name: 'Tableau de bord', exact: true }).waitFor({ timeout: 60000 });
  return page;
}

const open = (page, label) => page.locator('nav button').filter({ hasText: label }).click();
const row = (page, reference) => page.locator('.credit-row').filter({ hasText: reference });

const browser = await chromium.launch({ headless: true });
try {
  const client = await login(browser, 'amina');
  await open(client, 'Mes demandes');
  assert.equal(await client.locator('nav button').filter({ hasText: 'Pilotage crédit' }).count(), 0);

  await client.locator('input[name=creditAmount]').fill('10');
  await client.locator('input[name=creditDuration]').fill('48');
  await client.getByRole('button', { name: 'Continuer' }).click();
  const refused = client.waitForResponse(r => r.url().endsWith('/api/credits') && r.request().method() === 'POST');
  await client.getByRole('button', { name: 'Confirmer le dépôt' }).click();
  assert.equal((await refused).status(), 400);
  await client.locator('.alert.err').waitFor();
  await client.getByRole('button', { name: 'Modifier' }).click();

  let posts = 0;
  client.on('request', r => { if (r.url().endsWith('/api/credits') && r.method() === 'POST') posts++; });
  await client.locator('input[name=creditAmount]').fill('50000,50');
  await client.getByRole('button', { name: 'Continuer' }).click();
  await client.getByRole('heading', { name: 'Vérifiez votre demande' }).waitFor();
  assert.match((await client.locator('.recap').innerText()).replace(/[\s.]/g, ''), /50000,50MAD.*48mois/);
  assert.equal(posts, 0, 'Nothing may be sent before the confirmation');
  const created = client.waitForResponse(r => r.url().endsWith('/api/credits') && r.request().method() === 'POST');
  await client.getByRole('button', { name: 'Confirmer le dépôt' }).click();
  const credit = await (await created).json();
  assert.equal(credit.amount, '50000.50');
  assert.equal((await client.locator('.reference').innerText()).trim(), credit.reference);
  await row(client, credit.reference).getByText('En attente').waitFor();
  assert.equal(posts, 1);
  console.log('PASS: client recap, explicit confirmation, reference and pending request');

  const advisor = await login(browser, 'conseiller');
  assert.equal(await advisor.locator('nav button').filter({ hasText: 'Mes demandes' }).count(), 0);
  await open(advisor, 'Pilotage crédit');
  const counter = label => advisor.locator('.credit-stats article').filter({ hasText: label }).locator('strong');
  await counter('Acceptées').waitFor();
  const before = Number(await counter('Acceptées').innerText());

  await open(advisor, 'Demandes de crédit');
  await advisor.locator('select[name=statusFilter]').selectOption('PENDING');
  await row(advisor, credit.reference).click();
  const save = advisor.getByRole('button', { name: 'Enregistrer la décision' });
  assert.equal(await save.isDisabled(), true, 'The reason is mandatory');
  await advisor.locator('textarea[name=reason]').fill(REASON);
  await save.click();
  await advisor.locator('.detail .status').getByText('Acceptée').waitFor();
  assert.equal((await advisor.locator('.detail .reason').innerText()).trim(), REASON);
  assert.equal(await advisor.locator('.detail .reason b').count(), 0, 'The reason must stay plain text');
  await row(advisor, credit.reference).waitFor({ state: 'detached' });

  await open(advisor, 'Pilotage crédit');
  await counter('Acceptées').filter({ hasText: new RegExp('^' + (before + 1) + '$') }).waitFor();
  assert.notEqual((await counter('Délai moyen').innerText()).trim(), '—');
  await advisor.locator('input[name=from]').fill('2001-01-01');
  await advisor.locator('input[name=to]').fill('2001-01-02');
  await advisor.getByRole('button', { name: 'Filtrer', exact: true }).click();
  await counter('Acceptées').filter({ hasText: /^0$/ }).waitFor();
  assert.equal((await counter('Délai moyen').innerText()).trim(), '—');
  console.log('PASS: advisor filter, decision with a plain-text reason, dashboard counters and period');

  await client.getByRole('button', { name: 'Actualiser' }).click();
  await row(client, credit.reference).getByText('Acceptée').waitFor();
  await client.goto(HOME + '/pilotage', { waitUntil: 'domcontentloaded' });
  await client.waitForURL(url => url.pathname === '/' && !url.hash, { timeout: 30000, waitUntil: 'domcontentloaded' });
  console.log('PASS: client sees the decision and cannot open the advisor dashboard');
} finally {
  await browser.close();
}
