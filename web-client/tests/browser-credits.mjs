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

  await client.locator('input[name=creditAmount]').fill('20000');
  await client.locator('input[name=creditDuration]').fill('12');
  await client.getByRole('button', { name: 'Continuer' }).click();
  await client.getByRole('button', { name: 'Confirmer le dépôt' }).click();
  await client.locator('.reference').filter({ hasNotText: credit.reference }).waitFor();
  const contested = (await client.locator('.reference').innerText()).trim();
  const colleague = await login(browser, 'conseiller');
  for (const page of [advisor, colleague]) {
    await open(page, 'Demandes de crédit');
    await page.locator('select[name=statusFilter]').selectOption('PENDING');
    await row(page, contested).click();
    await page.locator('textarea[name=reason]').fill(page === advisor ? 'Premier avis' : 'Second avis');
  }
  await advisor.getByRole('button', { name: 'Enregistrer la décision' }).click();
  await advisor.locator('.detail .reason').getByText('Premier avis').waitFor();
  await colleague.getByRole('button', { name: 'Enregistrer la décision' }).click();
  await colleague.locator('.alert.err').getByText('déjà traitée').waitFor();
  await colleague.locator('.detail .reason').getByText('Premier avis').waitFor();
  assert.equal(await colleague.locator('textarea[name=reason]').count(), 0);
  console.log('PASS: the second advisor gets a conflict and sees the recorded decision');

  const sample = { ...credit, reference: 'CR-2026-SAMPLE', status: 'PENDING' };
  let emptied = false;
  await colleague.route(url => url.pathname === '/api/credits', route => {
    const asked = Number(new URL(route.request().url()).searchParams.get('page'));
    const items = asked === 1 && emptied ? [] : [sample];
    return route.fulfill({ json: { items, page: asked, size: 10, totalItems: 11, totalPages: emptied ? 1 : 2 } });
  });
  await colleague.getByRole('button', { name: 'Actualiser' }).click();
  await colleague.getByRole('button', { name: 'Suivant →' }).click();
  await colleague.getByText('Page 2 / 2').waitFor();
  emptied = true;
  await colleague.getByRole('button', { name: 'Actualiser' }).click();
  await colleague.getByText('Page 2 / 2').waitFor({ state: 'detached' });
  await row(colleague, sample.reference).waitFor();
  console.log('PASS: an emptied last page falls back to the previous one');

  await client.getByRole('button', { name: 'Actualiser' }).click();
  await row(client, credit.reference).getByText('Acceptée').waitFor();
  const notification = client.locator('.notification-row').filter({ hasText: credit.reference });
  const both = client.locator('.notification-row').filter({ hasText: new RegExp(credit.reference + '|' + contested) });
  await open(client, 'Notifications');
  for (let attempt = 0; attempt < 20 && (await both.count()) < 2; attempt++) {
    await client.waitForTimeout(1000);
    await client.getByRole('button', { name: 'Actualiser' }).click();
  }
  assert.equal(await both.count(), 2);
  assert.equal(await notification.count(), 1);
  assert.equal(await notification.locator('.reason b').count(), 0);
  const unread = Number(await client.locator('nav .badge').innerText());
  await notification.getByRole('button', { name: 'Marquer comme lue' }).click();
  await notification.getByText('Lue', { exact: true }).waitFor();
  const remaining = client.locator('nav .badge');
  assert.equal(await remaining.count() ? Number(await remaining.innerText()) : 0, unread - 1);
  console.log('PASS: client reads the decision notification and the unread count drops');

  await open(advisor, 'Journal d’audit');
  await advisor.locator('input[name=auditReference]').fill(credit.reference.toLowerCase());
  await advisor.getByRole('button', { name: 'Afficher l’historique' }).click();
  await advisor.locator('.audit-row').nth(1).waitFor();
  const history = await advisor.locator('.audit-row strong').allInnerTexts();
  assert.deepEqual(history, ['Dépôt de la demande', 'Décision du conseiller']);
  console.log('PASS: advisor finds the ordered history by reference');

  await client.goto(HOME + '/pilotage', { waitUntil: 'domcontentloaded' });
  await client.waitForURL(url => url.pathname === '/' && !url.hash, { timeout: 30000, waitUntil: 'domcontentloaded' });
  console.log('PASS: client sees the decision and cannot open the advisor dashboard');
} finally {
  await browser.close();
}
