<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const email = ref('')
const password = ref('')
const displayName = ref('')
const bootstrapToken = ref('')
const confirmPassword = ref('')
const firstRunAvailable = ref(false)
const checkingFirstRun = ref(true)
const error = ref('')
const submitting = ref(false)

onMounted(async () => {
  try {
    const status = await api<{ available: boolean }>('/api/auth/bootstrap/status')
    firstRunAvailable.value = status.available
  } catch {
    // A falha na consulta não deve impedir o login normal.
  } finally {
    checkingFirstRun.value = false
  }
})

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    await auth.login(email.value.trim(), password.value)
    await router.replace({ name: 'dashboard' })
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : 'Não foi possível entrar.'
  } finally {
    submitting.value = false
  }
}

async function createInitialAccount() {
  error.value = ''
  if (password.value !== confirmPassword.value) {
    error.value = 'As senhas não coincidem.'
    return
  }
  submitting.value = true
  try {
    await api('/api/auth/bootstrap', {
      method: 'POST',
      body: JSON.stringify({
        token: bootstrapToken.value,
        email: email.value.trim(),
        displayName: displayName.value.trim(),
        password: password.value,
      }),
    })
    firstRunAvailable.value = false
    await auth.login(email.value.trim(), password.value)
    await router.replace({ name: 'dashboard' })
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : 'Não foi possível criar a conta inicial.'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card">
      <div class="brand-mark">A</div>
      <p class="eyebrow">SEU PRÓXIMO PASSO COMEÇA AQUI</p>
      <h1>Estude com estratégia.</h1>
      <p class="muted">Transforme metas em uma rotina executável e acompanhe sua evolução.</p>

      <template v-if="firstRunAvailable">
        <h2>Configure sua conta</h2>
        <p class="muted">Este é o primeiro acesso. Crie a conta administradora para começar a usar o AprovaTrack.</p>
        <form @submit.prevent="createInitialAccount">
          <label for="display-name">Nome</label>
          <input id="display-name" v-model="displayName" type="text" autocomplete="name" maxlength="120" required />
          <label for="email">E-mail</label>
          <input id="email" v-model="email" type="email" autocomplete="username" required />
          <label for="bootstrap-token">Token de configuração</label>
          <input id="bootstrap-token" v-model="bootstrapToken" type="password" autocomplete="off" required />
          <label for="password">Senha (mínimo de 12 caracteres)</label>
          <input id="password" v-model="password" type="password" autocomplete="new-password" minlength="12" maxlength="128" required />
          <label for="confirm-password">Confirme a senha</label>
          <input id="confirm-password" v-model="confirmPassword" type="password" autocomplete="new-password" minlength="12" maxlength="128" required />
          <p v-if="error" class="error" role="alert">{{ error }}</p>
          <button class="primary-button" type="submit" :disabled="submitting || checkingFirstRun">
            {{ submitting ? 'Configurando…' : 'Criar conta e entrar' }}
          </button>
        </form>
      </template>

      <template v-else>
        <form @submit.prevent="submit">
          <label for="email">E-mail</label>
          <input id="email" v-model="email" type="email" autocomplete="username" required />
          <label for="password">Senha</label>
          <input id="password" v-model="password" type="password" autocomplete="current-password" required />
          <p v-if="error" class="error" role="alert">{{ error }}</p>
          <button class="primary-button" type="submit" :disabled="submitting">
            {{ submitting ? 'Entrando…' : 'Entrar na plataforma' }}
          </button>
        </form>
      </template>
      <p class="login-footnote">Acesso pessoal e seguro</p>
    </section>
  </main>
</template>