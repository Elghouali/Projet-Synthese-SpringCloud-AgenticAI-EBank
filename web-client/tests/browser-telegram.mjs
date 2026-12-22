import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const HOME = 'http://localhost:4200';
const STUB = 'http://localhost:8099/control/';
const USER = Math.floor(Date.now() / 1000);

async function login(browser, username) {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto(HOME + '/telegram', { waitUntil: 'domcontentloaded' });
  await page.locator('#username').fill(username);
  await page.locator('#password').fill('EbankDemo-2026!');
  await page.locator('#kc-login').click();
  return page;
}

async function sendToBot(text) {
  const message = { from: { id: USER }, chat: { id: USER, type: 'private' }, text };
  await fetch(STUB + 'push', { method: 'POST', body: JSON.stringify({ message }) });
  for (let attempt = 0; attempt < 60; attempt++) {
    const { sent } = await (await fetch(STUB + 'state')).json();
    const answer = sent.find(item => item.method === 'sendMessage' && item.chat_id === USER);
    if (answer) return answer.text;
    await new Promise(resolve => setTimeout(resolve, 500));
  }
  throw new Error('The bot did not answer');
}

const browser = await chromium.launch({ headless: true });
try {
  const client = await login(browser, 'amina');
  await client.getByRole('heading', { level: 1, name: 'Lier mon Telegram' }).waitFor({ timeout: 60000 });
  const status = client.locator('.link-status');
  await status.waitFor();
  if ((await status.innerText()) === 'Compte lié') {
    await client.getByRole('button', { name: 'Délier ce compte' }).click();
  }
  await client.getByRole('button', { name: 'Créer un code' }).click();
  const command = (await client.locator('.link-code').innerText()).trim();
  assert.match(command, /^\/lier [2-9A-HJ-NP-Z]{10}$/);

  assert.match(await sendToBot(command), /^Compte lié/);
  await client.getByRole('button', { name: 'Actualiser' }).click();
  await client.getByText('Compte lié', { exact: true }).waitFor();
  const panel = await client.locator('.telegram-panel').innerText();
  assert.ok(panel.includes('•••' + String(USER).slice(-3)) && !panel.includes(String(USER)));
  assert.equal(await client.locator('.link-code').count(), 0);
  console.log('PASS: client creates a code, the bot links the account, the page masks the identifier');

  await client.getByRole('button', { name: 'Délier ce compte' }).click();
  await client.getByText('Non lié', { exact: true }).waitFor();
  console.log('PASS: client unlinks the account');

  const advisor = await login(browser, 'conseiller');
  await advisor.getByRole('heading', { level: 1, name: 'Tableau de bord', exact: true }).waitFor({ timeout: 60000 });
  assert.equal(await advisor.locator('nav button').filter({ hasText: 'Lier mon Telegram' }).count(), 0);
  console.log('PASS: advisor has no linking page');
} finally {
  await browser.close();
}
