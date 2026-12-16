<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { api } from '../api/http'

interface PlanItem {
  id: string
  reviewId: string | null
  plannedDate: string
  plannedMinutes: number
  activityKind: string
  rationale: string
  goalTitle: string | null
  contentTitle: string | null
  contestName: string | null
}
interface Plan {
  id: string
  weekStart: string
  weekEnd: string
  versionNumber: number
  status: 'DRAFT' | 'APPROVED' | 'SUPERSEDED'
  plannedMinutes: number
  weeklyCapacityMinutes: number
  items: PlanItem[]
}
interface Activity { id: string; reviewId: string | null; title: string; status: string }

const auth = useAuthStore()
const monday = new Date()
monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7))
const iso = (d: Date) => d.toISOString().slice(0, 10)
const weekStart = ref(iso(monday))
const plans = ref<Plan[]>([])
const loading = ref(true)
const busy = ref(false)
const busyItem = ref<string | null>(null)
const error = ref('')
const notice = ref('')
const activities = ref<Activity[]>([])
const currentPlan = computed(() => plans.value[0] ?? null)
const weekEnd = computed(() => {
  const d = new Date(weekStart.value + 'T12:00:00')
  d.setDate(d.getDate() + 6)
  return iso(d)
})
const weekLabel = computed(() => {
  const fmt = (v: string) => new Date(v + 'T12:00:00').toLocaleDateString('pt-BR', { day: '2-digit', month: 'short' })
  return fmt(weekStart.value) + ' — ' + fmt(weekEnd.value)
})
const hours = (minutes: number) => (minutes / 60).toFixed(1).replace('.', ',')
const dayLabel = (v: string) => new Date(v + 'T12:00:00').toLocaleDateString('pt-BR', { weekday: 'short', day: '2-digit', month: 'short' })
const itemTitle = (i: PlanItem) => i.contentTitle || i.goalTitle || (i.reviewId ? 'Revisão programada' : 'Estudo')
const kindLabel = (k: string) => ({ THEORY: 'Teoria', QUESTIONS: 'Questões', REVIEW: 'Revisão', READING: 'Leitura' }[k] ?? k)

async function load() {
  loading.value = true
  error.value = ''
  try { plans.value = await api<Plan[]>('/api/study-plans?weekStart=' + weekStart.value) }
  catch (e) { error.value = e instanceof Error ? e.message : 'Não foi possível carregar o planejamento.' }
  finally { loading.value = false }
}
async function generate() {
  busy.value = true; error.value = ''; notice.value = ''
  try {
    await api<Plan>('/api/study-plans/generate', { method: 'POST', body: JSON.stringify({ weekStart: weekStart.value }) })
    await load(); notice.value = 'Nova proposta criada. Revise os blocos antes de aprová-la.'
  } catch (e) { error.value = e instanceof Error ? e.message : 'Falha ao gerar o plano.' }
  finally { busy.value = false }
}
async function saveItem(item: PlanItem) {
  if (!currentPlan.value || busyItem.value) return
  if (!item.plannedDate || item.plannedDate < currentPlan.value.weekStart || item.plannedDate > currentPlan.value.weekEnd) {
    error.value = 'A data do bloco deve estar dentro da semana do planejamento.'
    return
  }
  if (!Number.isInteger(item.plannedMinutes) || item.plannedMinutes < 25 || item.plannedMinutes > 90) {
    error.value = 'A duração deve ser um número inteiro entre 25 e 90 minutos.'
    return
  }
  busyItem.value = item.id; error.value = ''; notice.value = ''
  try {
    await api<Plan>(`/api/study-plans/${currentPlan.value.id}/items/${item.id}`, {
      method: 'PUT',
      body: JSON.stringify({ plannedDate: item.plannedDate, plannedMinutes: item.plannedMinutes }),
    })
    await load(); notice.value = 'Bloco atualizado. A capacidade diária e semanal foi revalidada.'
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Falha ao atualizar o bloco.'
    await load()
  } finally { busyItem.value = null }
}
async function removeItem(item: PlanItem) {
  if (!currentPlan.value || busyItem.value) return
  if (!window.confirm('Remover este bloco da proposta?')) return
  busyItem.value = item.id; error.value = ''; notice.value = ''
  try {
    await api<void>(`/api/study-plans/${currentPlan.value.id}/items/${item.id}`, { method: 'DELETE' })
    await load(); notice.value = 'Bloco removido da proposta.'
  } catch (e) { error.value = e instanceof Error ? e.message : 'Falha ao remover o bloco.' }
  finally { busyItem.value = null }
}
async function approve() {
  if (!currentPlan.value) return
  busy.value = true; error.value = ''
  try {
    await api<Plan>('/api/study-plans/' + currentPlan.value.id + '/approve', { method: 'POST' })
    await load(); notice.value = 'Plano aprovado. Você já pode criar as atividades.'
  } catch (e) { error.value = e instanceof Error ? e.message : 'Falha ao aprovar o plano.' }
  finally { busy.value = false }
}
async function createActivities() {
  if (!currentPlan.value) return
  busy.value = true; error.value = ''
  try {
    activities.value = await api<Activity[]>('/api/study-plans/' + currentPlan.value.id + '/activities', { method: 'POST' })
    notice.value = activities.value.length + ' atividades disponíveis para execução.'
  } catch (e) { error.value = e instanceof Error ? e.message : 'Falha ao criar atividades.' }
  finally { busy.value = false }
}
function moveWeek(delta: number) {
  const d = new Date(weekStart.value + 'T12:00:00')
  d.setDate(d.getDate() + delta * 7)
  weekStart.value = iso(d); activities.value = []; void load()
}
onMounted(load)
</script>

<template>
  <main class="app-shell">
    <header class="topbar">
      <a class="wordmark" href="/">aprova<span>track</span></a>
      <nav class="main-nav"><RouterLink to="/">Painel</RouterLink><RouterLink to="/library">Biblioteca</RouterLink><RouterLink to="/goals">Metas</RouterLink><RouterLink to="/contests">Concursos</RouterLink><RouterLink to="/settings">Configurações</RouterLink><RouterLink to="/planning">Planejamento</RouterLink><RouterLink to="/activities">Execução</RouterLink><RouterLink to="/reviews">Revisões</RouterLink><RouterLink to="/flashcards">Flashcards</RouterLink></nav>
      <div class="user-area"><span>{{ auth.user?.displayName }}</span><button class="text-button" @click="auth.logout().then(() => $router.replace('/login'))">Sair</button></div>
    </header>
    <section class="page-content">
      <div class="page-heading"><div><p class="eyebrow">PLANEJAMENTO SEMANAL</p><h1>Transforme metas em blocos de estudo</h1><p class="muted">Gere uma proposta, revise a distribuição e aprove antes de criar atividades.</p></div></div>
      <div class="week-toolbar">
        <div class="week-switch"><button class="secondary-button" aria-label="Semana anterior" @click="moveWeek(-1)">←</button><strong>{{ weekLabel }}</strong><button class="secondary-button" aria-label="Próxima semana" @click="moveWeek(1)">→</button></div>
        <button class="primary-button compact" :disabled="busy || loading" @click="generate">{{ busy ? 'Processando…' : 'Gerar nova proposta' }}</button>
      </div>
      <p v-if="error" class="notice" role="alert">{{ error }}</p><p v-if="notice" class="success-notice" role="status">{{ notice }}</p>
      <p v-if="loading" class="muted">Carregando versões do planejamento…</p>
      <template v-else-if="currentPlan">
        <section class="plan-summary">
          <div><span class="eyebrow">VERSÃO {{ currentPlan.versionNumber }}</span><h2>{{ currentPlan.status === 'DRAFT' ? 'Proposta aguardando aprovação' : currentPlan.status === 'APPROVED' ? 'Plano aprovado' : 'Versão anterior' }}</h2><p class="muted">{{ currentPlan.items.length }} blocos · {{ hours(currentPlan.plannedMinutes) }}h planejadas · {{ hours(currentPlan.weeklyCapacityMinutes) }}h de capacidade</p></div>
          <span class="status-pill" :class="currentPlan.status.toLowerCase()">{{ currentPlan.status === 'DRAFT' ? 'Rascunho' : currentPlan.status === 'APPROVED' ? 'Aprovado' : 'Substituído' }}</span>
        </section>
        <div class="plan-actions">
          <button v-if="currentPlan.status === 'DRAFT'" class="primary-button compact" :disabled="busy || !currentPlan.items.length || !!busyItem" @click="approve">Aprovar plano</button>
          <button v-if="currentPlan.status === 'APPROVED'" class="secondary-button" :disabled="busy" @click="createActivities">Criar atividades</button>
        </div>
        <section v-if="currentPlan.items.length" class="plan-list">
          <article v-for="item in currentPlan.items" :key="item.id" class="plan-item">
            <div class="plan-item-date">{{ dayLabel(item.plannedDate) }}</div>
            <div class="plan-item-main">
              <div class="plan-item-title">{{ itemTitle(item) }} <span v-if="item.reviewId" class="review-tag">Revisão</span></div>
              <p>{{ kindLabel(item.activityKind) }}<span v-if="item.contestName"> · {{ item.contestName }}</span></p><small>{{ item.rationale }}</small>
              <div v-if="currentPlan.status === 'DRAFT'" class="item-editor">
                <label>Data <input v-model="item.plannedDate" type="date" :min="currentPlan.weekStart" :max="currentPlan.weekEnd" :disabled="!!busyItem"></label>
                <label>Duração (min) <input v-model.number="item.plannedMinutes" type="number" min="25" max="90" step="5" :disabled="!!busyItem"></label>
                <button class="secondary-button" :disabled="!!busyItem" @click="saveItem(item)">{{ busyItem === item.id ? 'Salvando…' : 'Salvar bloco' }}</button>
                <button class="text-button danger-button" :disabled="!!busyItem" @click="removeItem(item)">Remover</button>
              </div>
            </div>
            <strong class="duration">{{ item.plannedMinutes }} min</strong>
          </article>
        </section>
        <div v-else class="empty-state"><h3>Nenhum bloco nesta semana</h3><p>Verifique suas metas e disponibilidade antes de gerar o planejamento.</p></div>
        <p v-if="activities.length" class="success-notice">{{ activities.length }} atividades materializadas. Os vínculos de revisões foram preservados.</p>
        <section v-if="plans.length > 1" class="panel version-panel"><h3>Versões anteriores</h3><div v-for="plan in plans.slice(1)" :key="plan.id" class="progress-row"><span>Versão {{ plan.versionNumber }} · {{ plan.status }}</span><strong>{{ plan.plannedMinutes }} min</strong></div></section>
      </template>
      <div v-else class="empty-state"><h3>Você ainda não tem um plano para esta semana</h3><p>Gere uma proposta com base nas suas metas e disponibilidade cadastradas.</p><button class="primary-button compact" :disabled="busy" @click="generate">Gerar meu primeiro plano</button></div>
    </section>
  </main>
</template>