import { defineStore } from 'pinia'
import { ref } from 'vue'
import { api, ApiError, invalidateCsrf } from '../api/http'

export interface User {
  id: string
  email: string
  displayName: string
}

export const useAuthStore = defineStore('auth', () => {
  const user = ref<User | null>(null)
  const initialized = ref(false)
  const loading = ref(false)

  async function restore() {
    if (initialized.value) return
    loading.value = true
    try {
      user.value = await api<User>('/api/auth/me')
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) user.value = null
      else throw error
    } finally {
      initialized.value = true
      loading.value = false
    }
  }

  async function login(email: string, password: string) {
    await invalidateCsrf()
    user.value = await api<User>('/api/auth/login', {
      method: 'POST', body: JSON.stringify({ email, password }),
    })
    initialized.value = true
  }

  async function logout() {
    await api<void>('/api/auth/logout', { method: 'POST' })
    user.value = null
    initialized.value = false
  }

  return { user, initialized, loading, restore, login, logout }
})
