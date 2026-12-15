<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { api } from '../api/http'

interface Overview {
  from: string
  to: string
  plannedMinutes: number
  activeSeconds: number
  activityCount: number
  completedActivities: number
  partialActivities: number
  pendingActivities: number
  questionCount: number
  correctCount: number
  incorrectCount: number
  accuracy: number | null
  overdueReviews: number
  upcomingReviews: number
}
const auth = useAuthStore()
const overview = ref<Overview | null>(null)
const loading = ref(true)
const error = ref('')
const today = new Date()
const monday = new Date(today)
monday.setDate(today.getDate() - ((today.getDay() + 6) % 7))
const sunday = new Date(monday)
sunday.setDate(monday.getDate() + 6)
const date = (value: Date) => value.toISOString().slice(0, 10)
const range = `from=${date(monday)}&to=${date(sunday)}`

onMounted(async () => {
  try {
    overview.value = await api<Overview>(`/api/dashboard/overview?${range}`)
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : 'Não foi possível carregar o painel.'
  } finally {
    loading.value = false
  }
})
const hours = (seconds: number) => (seconds / 3600).toFixed(1).replace('.', ',')
</script>

<template>
  <main class="app-shell">
    <header class="topbar">
      <a class="wordmark" href="/">aprova<span>track</span></a>
      <nav class="main-nav"><RouterLink to="/">Painel</RouterLink><RouterLink to="/library">Biblioteca</RouterLink><RouterLink to="/goals">Metas</RouterLink><RouterLink to="/contests">Concursos</RouterLink><RouterLink to="/settings">Configurações</RouterLink><RouterLink to="/planning">Planejamento</RouterLink><RouterLink to="/activities">Execução</RouterLink><RouterLink to="/reviews">Revisões</RouterLink><RouterLink to="/flashcards">Flashcards</RouterLink></nav>
      <div class="user-area">
        <span>{{ auth.user?.displayName }}</span>
        <button class="text-button" @click="auth.logout().then(() => $router.replace('/login'))">Sair</button>
      </div>
    </header>
    <section class="page-content">
      <div class="page-heading">
        <div><p class="eyebrow">VISÃO GERAL</p><h1>Seu ritmo de estudos</h1>
          <p class="muted">Acompanhe execução e aprendizagem nesta semana.</p></div>
        <span class="week-pill">Esta semana</span>
      </div>
      <p v-if="loading" class="muted">Carregando seus indicadores…</p>
      <div v-else-if="error" class="notice" role="alert">{{ error }}</div>
      <template v-else-if="overview">
        <div class="metric-grid">
          <article class="metric-card"><span>Tempo estudado</span><strong>{{ hours(overview.activeSeconds) }}h</strong><small>Tempo ativo registrado</small></article>
          <article class="metric-card"><span>Tempo planejado</span><strong>{{ (overview.plannedMinutes / 60).toFixed(1).replace('.', ',') }}h</strong><small>Nos blocos aprovados</small></article>
          <article class="metric-card"><span>Atividades concluídas</span><strong>{{ overview.completedActivities }}</strong><small>De {{ overview.activityCount }} atividades</small></article>
          <article class="metric-card"><span>Precisão em questões</span><strong>{{ overview.accuracy == null ? '—' : overview.accuracy.toFixed(1).replace('.', ',') + '%' }}</strong><small>{{ overview.correctCount }} acertos de {{ overview.questionCount }}</small></article>
        </div>
        <section class="panel">
          <div class="panel-heading"><div><p class="eyebrow">ACOMPANHAMENTO</p><h2>Visão da semana</h2></div></div>
          <div class="progress-row"><span>Atividades pendentes</span><strong>{{ overview.pendingActivities }}</strong></div>
          <div class="progress-row"><span>Atividades parciais</span><strong>{{ overview.partialActivities }}</strong></div>
          <div class="progress-row"><span>Revisões atrasadas</span><strong>{{ overview.overdueReviews }}</strong></div>
          <div class="progress-row"><span>Próximas revisões</span><strong>{{ overview.upcomingReviews }}</strong></div>
        </section>
      </template>
    </section>
  </main>
</template>