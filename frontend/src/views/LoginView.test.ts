import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  api: vi.fn(),
  login: vi.fn(),
  replace: vi.fn(),
}))

vi.mock('../api/http', () => ({ api: mocks.api }))
vi.mock('../stores/auth', () => ({
  useAuthStore: () => ({ login: mocks.login }),
}))
vi.mock('vue-router', () => ({
  useRouter: () => ({ replace: mocks.replace }),
}))

import LoginView from './LoginView.vue'

describe('LoginView authentication flows', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.api.mockResolvedValue({ available: false })
    mocks.login.mockResolvedValue(undefined)
    mocks.replace.mockResolvedValue(undefined)
  })

  it('logs in with a trimmed email and navigates to the dashboard', async () => {
    const wrapper = mount(LoginView)
    await flushPromises()

    await wrapper.get('#email').setValue('  student@example.com  ')
    await wrapper.get('#password').setValue('correct-password')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mocks.login).toHaveBeenCalledWith('student@example.com', 'correct-password')
    expect(mocks.replace).toHaveBeenCalledWith({ name: 'dashboard' })
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('shows the login error and stays on the page when authentication fails', async () => {
    mocks.login.mockRejectedValueOnce(new Error('Credenciais inválidas'))
    const wrapper = mount(LoginView)
    await flushPromises()

    await wrapper.get('#email').setValue('student@example.com')
    await wrapper.get('#password').setValue('wrong-password')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toBe('Credenciais inválidas')
    expect(mocks.replace).not.toHaveBeenCalled()
  })

  it('creates the first account, authenticates it and navigates to the dashboard', async () => {
    mocks.api.mockResolvedValueOnce({ available: true }).mockResolvedValueOnce({ id: 'user-1' })
    const wrapper = mount(LoginView)
    await flushPromises()

    expect(wrapper.text()).toContain('Configure sua conta')
    await wrapper.get('#display-name').setValue('Study User')
    await wrapper.get('#email').setValue('  student@example.com  ')
    await wrapper.get('#bootstrap-token').setValue('setup-token')
    await wrapper.get('#password').setValue('a-long-password-2026')
    await wrapper.get('#confirm-password').setValue('a-long-password-2026')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mocks.api).toHaveBeenLastCalledWith('/api/auth/bootstrap', {
      method: 'POST',
      body: JSON.stringify({
        token: 'setup-token',
        email: 'student@example.com',
        displayName: 'Study User',
        password: 'a-long-password-2026',
      }),
    })
    expect(mocks.login).toHaveBeenCalledWith('student@example.com', 'a-long-password-2026')
    expect(mocks.replace).toHaveBeenCalledWith({ name: 'dashboard' })
  })

  it('does not call bootstrap when the confirmation password differs', async () => {
    mocks.api.mockResolvedValueOnce({ available: true })
    const wrapper = mount(LoginView)
    await flushPromises()

    await wrapper.get('#display-name').setValue('Study User')
    await wrapper.get('#email').setValue('student@example.com')
    await wrapper.get('#bootstrap-token').setValue('setup-token')
    await wrapper.get('#password').setValue('a-long-password-2026')
    await wrapper.get('#confirm-password').setValue('a-different-password')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toBe('As senhas não coincidem.')
    expect(mocks.api).toHaveBeenCalledTimes(1)
    expect(mocks.login).not.toHaveBeenCalled()
    expect(mocks.replace).not.toHaveBeenCalled()
  })

  it('keeps normal login available when checking bootstrap status fails', async () => {
    mocks.api.mockRejectedValueOnce(new Error('API indisponível'))
    const wrapper = mount(LoginView)
    await flushPromises()

    expect(wrapper.text()).toContain('Entrar na plataforma')
    expect(wrapper.text()).not.toContain('Configure sua conta')
  })
})
