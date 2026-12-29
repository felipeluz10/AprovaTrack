import assert from 'node:assert/strict'
import { chromium } from 'playwright'

const baseUrl = process.env.E2E_BASE_URL ?? 'http://127.0.0.1:5173'
const token = process.env.E2E_BOOTSTRAP_TOKEN
assert.ok(token, 'E2E_BOOTSTRAP_TOKEN must be configured for this isolated test run')

const browser = await chromium.launch({ headless: true })
const context = await browser.newContext()
const page = await context.newPage()
const failures = []
page.on('pageerror', error => failures.push(error.message))

try {
  await page.goto(`${baseUrl}/login`)
  await page.getByRole('heading', { name: 'Configure sua conta' }).waitFor()

  // Invalid bootstrap credentials must be rejected before a valid first-account setup.
  await page.getByLabel('Nome').fill('Conta E2E AprovaTrack')
  await page.getByLabel('E-mail').fill('e2e@aprovatrack.test')
  await page.getByLabel('Token de configuração').fill('token-invalido-de-proposito')
  await page.getByLabel('Senha (mínimo de 12 caracteres)').fill('SenhaE2E-Segura-2026!')
  await page.getByLabel('Confirme a senha').fill('SenhaE2E-Segura-2026!')
  await page.getByRole('button', { name: 'Criar conta e entrar' }).click()
  await page.getByRole('alert').waitFor()
  assert.equal(await page.getByRole('heading', { name: 'Configure sua conta' }).count(), 1,
    'invalid bootstrap token must keep the user on account setup')

  await page.getByLabel('Token de configuração').fill(token)
  await page.getByRole('button', { name: 'Criar conta e entrar' }).click()
  await page.getByRole('heading', { name: 'Seu ritmo de estudos' }).waitFor()
  await page.getByText('Conta E2E AprovaTrack').waitFor()
  let sessionCookie = (await context.cookies()).find(cookie => cookie.name === 'APPROVATRACK_SESSION')
  assert.ok(sessionCookie, 'backend session cookie must be present')
  assert.equal(sessionCookie.httpOnly, true, 'session cookie must be HttpOnly')

  await page.reload()
  await page.getByRole('heading', { name: 'Seu ritmo de estudos' }).waitFor()
  await page.getByText('Conta E2E AprovaTrack').waitFor()

  await page.getByRole('button', { name: 'Sair' }).click()
  await page.getByRole('button', { name: 'Entrar na plataforma' }).waitFor()
  await page.getByLabel('E-mail').fill('email-invalido')
  await page.getByLabel('Senha').fill('SenhaE2E-Segura-2026!')
  await page.getByRole('button', { name: 'Entrar na plataforma' }).click()
  const emailValidity = await page.getByLabel('E-mail').evaluate(input => input.validity.typeMismatch)
  assert.equal(emailValidity, true, 'browser must reject malformed email before submitting')
  assert.equal(await page.getByRole('heading', { name: 'Estude com estratégia.' }).count(), 1)
  assert.equal(await page.getByRole('alert').count(), 0, 'client-side validation must prevent API submission')

  await page.getByLabel('E-mail').fill('e2e@aprovatrack.test')
  await page.getByLabel('Senha').fill('senha-incorreta-de-proposito')
  await page.getByRole('button', { name: 'Entrar na plataforma' }).click()
  await page.getByRole('alert').waitFor()
  assert.equal(await page.getByRole('heading', { name: 'Estude com estratégia.' }).count(), 1)
  assert.equal(await page.getByRole('button', { name: 'Entrar na plataforma' }).count(), 1)

  await page.getByLabel('Senha').fill('SenhaE2E-Segura-2026!')
  await page.getByRole('button', { name: 'Entrar na plataforma' }).click()
  await page.getByRole('heading', { name: 'Seu ritmo de estudos' }).waitFor()
  await page.getByText('Conta E2E AprovaTrack').waitFor()

  assert.deepEqual(failures, [], 'browser must not emit uncaught page errors')
  console.log('PASS: bootstrap -> authenticated dashboard -> session restore after reload -> logout -> login')
} finally {
  await browser.close()
}
