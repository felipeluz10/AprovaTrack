import assert from 'node:assert/strict'
import { chromium } from 'playwright'

const baseUrl = process.env.E2E_BASE_URL ?? 'http://127.0.0.1:5173'
const email = 'e2e@aprovatrack.test'
const password = 'SenhaE2E-Segura-2026!'
const browser = await chromium.launch({ headless: true })
let context = await browser.newContext()
let page = await context.newPage()

let csrfToken
async function api(path, method = 'GET', body) {
  const headers = body ? { 'content-type': 'application/json' } : {}
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    if (!csrfToken) {
      const csrfResponse = await page.request.get(`${baseUrl}/api/auth/csrf`)
      assert.ok(csrfResponse.ok(), `CSRF bootstrap failed: ${csrfResponse.status()}`)
      csrfToken = (await csrfResponse.json()).token
    }
    headers['X-CSRF-TOKEN'] = csrfToken
  }
  const response = await page.request.fetch(`${baseUrl}${path}`, {
    method,
    headers,
    data: body ? JSON.stringify(body) : undefined
  })
  const raw = await response.text()
  assert.ok(response.ok(), `${method} ${path} failed: ${response.status()} ${raw}`)
  return raw ? JSON.parse(raw) : null
}

async function login() {
  await page.goto(`${baseUrl}/login`)
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Senha').fill(password)
  await page.getByRole('button', { name: 'Entrar na plataforma' }).click()
  await page.getByRole('heading', { name: 'Seu ritmo de estudos' }).waitFor()
}

try {
  await login()
  const today = new Date()
  const monday = new Date(today)
  monday.setHours(12, 0, 0, 0)
  monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7))
  const sunday = new Date(monday)
  sunday.setDate(sunday.getDate() + 6)
  const iso = d => d.toISOString().slice(0, 10)
  const weekStart = iso(monday)

  await api('/api/profile/availability', 'PUT', {
    availabilityType: 'HYBRID', weeklyMaxMinutes: 300,
    dailyTargetMinutes: 60, dailyMaxMinutes: 120, bufferPercent: 10
  })
  await api('/api/profile/availability/windows', 'POST', {
    dayOfWeek: 1, startTime: '08:00', endTime: '12:00', preference: 'PREFERRED'
  })
  const content = await api('/api/library/contents', 'POST', {
    name: 'CT11 - conteúdo de teste', description: 'Conteúdo mínimo para gerar atividade no teste de interrupção'
  })
  await api('/api/study-goals', 'POST', {
    contentId: content.id, title: 'CT11 - sessão interrompida', type: 'TIME', periodType: 'WEEKLY',
    startDate: weekStart, endDate: iso(sunday), targetValue: 60, unit: 'MINUTES'
  })
  const plan = await api('/api/study-plans/generate', 'POST', { weekStart })
  assert.ok(plan.items?.length, 'generated plan must contain at least one activity')
  await api(`/api/study-plans/${plan.id}/approve`, 'POST')
  const activities = await api(`/api/study-plans/${plan.id}/activities`, 'POST')
  assert.ok(activities.length, 'approved plan must materialize an activity')
  const activity = activities[0]
  const session = await api(`/api/activities/${activity.id}/sessions`, 'POST')
  assert.equal(session.status, 'RUNNING')
  await new Promise(resolve => setTimeout(resolve, 4000))
  await api(`/api/study-sessions/${session.id}/heartbeat`, 'POST')

  // Closing the browser context simulates an abrupt tab/browser loss: no pause or finish request.
  await context.close()
  await new Promise(resolve => setTimeout(resolve, 7000))

  context = await browser.newContext()
  page = await context.newPage()
  await login()
  const recoveredActivity = await api(`/api/activities/${activity.id}`)
  assert.equal(recoveredActivity.status, 'IN_PROGRESS')
  const recoveredSession = await api(`/api/study-sessions/${session.id}`)
  assert.equal(recoveredSession.status, 'PAUSED', 'stale session must be recovered as PAUSED')
  assert.ok(recoveredSession.activeSeconds >= 3, 'active time before interruption must be retained')
  assert.ok(recoveredSession.activeSeconds <= 7, 'downtime after browser closure must not be counted')
  assert.ok(recoveredSession.pausedAt, 'recovery timestamp must be the last heartbeat')
  console.log(`PASS: abrupt browser interruption recovered as PAUSED; activeSeconds=${recoveredSession.activeSeconds}`)
} finally {
  await browser.close()
}
