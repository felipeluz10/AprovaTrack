const baseUrl = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')
let csrfToken: string | null = null

async function refreshCsrf(): Promise<void> {
  const response = await fetch(`${baseUrl}/api/auth/csrf`, { credentials: 'include' })
  if (!response.ok) throw new Error('Não foi possível iniciar uma sessão segura.')
  const body = await response.json() as { token: string }
  csrfToken = body.token
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase()
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  if (init.body) headers.set('Content-Type', 'application/json')
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    if (!csrfToken) await refreshCsrf()
    headers.set('X-CSRF-TOKEN', csrfToken ?? '')
  }
  const response = await fetch(`${baseUrl}${path}`, {
    ...init, method, headers, credentials: 'include',
  })
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { detail?: string; message?: string } | null
    if (response.status === 401) {
      const message = path === '/api/auth/login'
        ? 'E-mail ou senha inválidos. Confira suas credenciais.'
        : path === '/api/auth/me'
          ? 'Não há uma sessão autenticada.'
          : 'Sua sessão expirou. Entre novamente.'
      const error = new Error(body?.detail ?? body?.message ?? message) as Error & { status: number }
      error.status = 401
      throw error
    }
    throw new Error(body?.detail ?? body?.message ?? `Falha na API (${response.status}).`)
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

export async function invalidateCsrf(): Promise<void> {
  csrfToken = null
  await refreshCsrf()
}
