import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from './api/http'

const authState = vi.hoisted(() => ({
  user: null as null | { id: string; email: string; displayName: string },
  restore: vi.fn<() => Promise<void>>(),
}))

vi.mock('./stores/auth', () => ({
  useAuthStore: () => authState,
}))

import { router } from './router'

describe('router authentication guards', () => {
  beforeEach(async () => {
    authState.user = null
    authState.restore.mockReset().mockResolvedValue(undefined)
    await router.push('/login')
    authState.restore.mockClear()
  })

  it('redirects unauthenticated users from protected pages to login', async () => {
    await router.push('/planning')

    expect(authState.restore).toHaveBeenCalledOnce()
    expect(router.currentRoute.value.name).toBe('login')
  })

  it('allows authenticated users to access protected pages', async () => {
    authState.user = {
      id: 'user-1',
      email: 'estudante@example.com',
      displayName: 'Estudante',
    }

    await router.push('/planning')

    expect(router.currentRoute.value.name).toBe('planning')
  })

  it('redirects authenticated users away from the login page', async () => {
    authState.user = {
      id: 'user-1',
      email: 'estudante@example.com',
      displayName: 'Estudante',
    }

    await router.push('/planning')
    await router.push('/login')

    expect(router.currentRoute.value.name).toBe('dashboard')
  })

  it('redirects to forbidden when session restoration returns 403', async () => {
    authState.restore.mockRejectedValueOnce(new ApiError('Acesso negado', 403))

    await router.push('/planning')

    expect(router.currentRoute.value.name).toBe('forbidden')
  })
})
