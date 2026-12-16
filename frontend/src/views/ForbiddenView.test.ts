import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import ForbiddenView from './ForbiddenView.vue'

describe('ForbiddenView', () => {
  it('informa que o recurso não está autorizado e oferece retorno', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/', component: { template: '<div>Painel</div>' } }] })
    await router.push('/')
    await router.isReady()
    const wrapper = mount(ForbiddenView, { global: { plugins: [router] } })
    expect(wrapper.text()).toContain('Acesso não permitido')
    expect(wrapper.text()).toContain('não possui permissão')
    expect(wrapper.find('a').attributes('href')).toBe('/')
  })
})
