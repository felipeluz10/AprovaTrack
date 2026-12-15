<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const email = ref('')
const password = ref('')
const error = ref('')
const submitting = ref(false)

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
</script>

<template>
  <main class="login-page">
    <section class="login-card">
      <div class="brand-mark">A</div>
      <p class="eyebrow">SEU PRÓXIMO PASSO COMEÇA AQUI</p>
      <h1>Estude com estratégia.</h1>
      <p class="muted">Transforme metas em uma rotina executável e acompanhe sua evolução.</p>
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
      <p class="login-footnote">Acesso pessoal e seguro</p>
    </section>
  </main>
</template>