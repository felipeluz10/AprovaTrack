import { beforeEach, describe, expect, it, vi } from 'vitest'

describe('API HTTP client', () => {
  beforeEach(() => {
    vi.resetModules()
    vi.unstubAllGlobals()
  })

  it('sends GET requests with session credentials and JSON accept header', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ ok: true }), {
      status: 200,
      headers: { 'Content-Type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)
    const { api } = await import('./http')

    await expect(api<{ ok: boolean }>('/api/example')).resolves.toEqual({ ok: true })

    expect(fetchMock).toHaveBeenCalledOnce()
    const request = fetchMock.mock.calls[0]
    expect(request[1]?.method).toBe('GET')
    expect(request[1]?.credentials).toBe('include')
    expect(new Headers(request[1]?.headers).get('Accept')).toBe('application/json')
  })

  it('fetches CSRF first and sends it with state-changing requests', async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: 'csrf-test-token' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ created: true }), {
        status: 201,
        headers: { 'Content-Type': 'application/json' },
      }))
    vi.stubGlobal('fetch', fetchMock)
    const { api } = await import('./http')

    await expect(api<{ created: boolean }>('/api/example', {
      method: 'POST',
      body: JSON.stringify({ name: 'Teste' }),
    })).resolves.toEqual({ created: true })

    expect(fetchMock).toHaveBeenCalledTimes(2)
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/auth/csrf', { credentials: 'include' })
    const request = fetchMock.mock.calls[1]
    const headers = new Headers(request[1]?.headers)
    expect(headers.get('X-CSRF-TOKEN')).toBe('csrf-test-token')
    expect(headers.get('Content-Type')).toBe('application/json')
    expect(request[1]?.credentials).toBe('include')
  })

  it('returns undefined for no-content responses', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)
    const { api } = await import('./http')

    await expect(api<void>('/api/example')).resolves.toBeUndefined()
  })

  it('converts forbidden responses into an ApiError with a useful message', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({}), {
      status: 403,
      headers: { 'Content-Type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)
    const { api, ApiError } = await import('./http')

    await expect(api('/api/protected')).rejects.toMatchObject({
      name: 'ApiError',
      status: 403,
      message: 'Você não tem permissão para realizar esta ação.',
    })
    expect(ApiError).toBeDefined()
  })

  it('uses the API detail message when an error response provides one', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ detail: 'Acesso negado pela regra de negócio.' }), {
      status: 403,
      headers: { 'Content-Type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)
    const { api } = await import('./http')

    await expect(api('/api/protected')).rejects.toMatchObject({
      status: 403,
      message: 'Acesso negado pela regra de negócio.',
    })
  })

  it('refreshes the CSRF token when explicitly invalidated', async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: 'old-token' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: 'new-token' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)
    const { api, invalidateCsrf } = await import('./http')

    await api('/api/first-change', { method: 'POST', body: '{}' })
    await invalidateCsrf()
    await api('/api/second-change', { method: 'POST', body: '{}' })

    const lastRequest = fetchMock.mock.calls[3]
    expect(new Headers(lastRequest[1]?.headers).get('X-CSRF-TOKEN')).toBe('new-token')
  })
})
