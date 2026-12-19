import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore, type User } from './auth'
import { api, ApiError, invalidateCsrf } from '../api/http'

vi.mock('../api/http', () => ({
  api: vi.fn(),
  invalidateCsrf: vi.fn(),
  ApiError: class ApiError extends Error {
    readonly status: number
    constructor(message: string, status: number) {
      super(message)
      this.name = 'ApiError'
      this.status = status
    }
  },
}))

const mockedApi = vi.mocked(api)
const mockedInvalidateCsrf = vi.mocked(invalidateCsrf)

const user: User = {
  id: 'user-1',
  email: 'estudante@example.com',
  displayName: 'Estudante',
}

describe('auth store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('restores the authenticated user after application startup', async () => {
    mockedApi.mockResolvedValueOnce(user)
    const auth = useAuthStore()

    await auth.restore()

    expect(mockedApi).toHaveBeenCalledWith('/api/auth/me')
    expect(auth.user).toEqual(user)
    expect(auth.initialized).toBe(true)
    expect(auth.loading).toBe(false)
  })

  it('treats an expired or missing session as unauthenticated', async () => {
    mockedApi.mockRejectedValueOnce(new ApiError('Sessão expirada', 401))
    const auth = useAuthStore()

    await auth.restore()

    expect(auth.user).toBeNull()
    expect(auth.initialized).toBe(true)
    expect(auth.loading).toBe(false)
  })

  it('does not repeat the session request after initialization', async () => {
    mockedApi.mockResolvedValueOnce(user)
    const auth = useAuthStore()

    await auth.restore()
    await auth.restore()

    expect(mockedApi).toHaveBeenCalledTimes(1)
  })

  it('refreshes CSRF before logging in and stores the returned user', async () => {
    mockedApi.mockResolvedValueOnce(user)
    const auth = useAuthStore()

    await auth.login(' estudante@example.com ', 'strong-password')

    expect(mockedInvalidateCsrf).toHaveBeenCalledOnce()
    expect(mockedApi).toHaveBeenCalledWith('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email: ' estudante@example.com ', password: 'strong-password' }),
    })
    expect(auth.user).toEqual(user)
    expect(auth.initialized).toBe(true)
  })

  it('clears the authenticated user only after logout succeeds', async () => {
    mockedApi.mockResolvedValueOnce(undefined)
    const auth = useAuthStore()
    auth.user = user
    auth.initialized = true

    await auth.logout()

    expect(mockedApi).toHaveBeenCalledWith('/api/auth/logout', { method: 'POST' })
    expect(auth.user).toBeNull()
    expect(auth.initialized).toBe(false)
  })

  it('preserves the session when the logout request fails', async () => {
    mockedApi.mockRejectedValueOnce(new ApiError('Forbidden', 403))
    const auth = useAuthStore()
    auth.user = user
    auth.initialized = true

    await expect(auth.logout()).rejects.toThrow('Forbidden')
    expect(auth.user).toEqual(user)
    expect(auth.initialized).toBe(true)
  })
})
