<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { api } from '../api/http'

interface Review {
  id:string; contentId:string; sourceActivityId:string|null; dueDate:string; status:string;
  modality:string; intervalDays:number; rationale:string; completedAt:string|null; createdAt:string;
}
interface Content {id:string;name:string}
interface Attempt {
  id:string; reviewId:string; performance:number; difficulty:number; confidence:number;
  questionCount:number; correctCount:number; durationMinutes:number; notes:string|null; attemptedAt:string;
}
const auth=useAuthStore(), reviews=ref<Review[]>([]), attempts=ref<Record<string,Attempt[]>>({}), contentNames=ref<Record<string,string>>({})
const newDates=ref<Record<string,string>>({}), loading=ref(true), busy=ref(false), error=ref(''), notice=ref('')
const filter=ref('OPEN'), today=new Date().toISOString().slice(0,10), selected=ref<string|null>(null)
const filtered=computed(()=>reviews.value.filter(r=>{
  if(filter.value==='OPEN')return ['PENDING','POSTPONED'].includes(r.status)
  if(filter.value==='OVERDUE')return ['PENDING','POSTPONED'].includes(r.status)&&r.dueDate<today
  if(filter.value==='COMPLETED')return r.status==='COMPLETED'
  return true
}))
const modalityLabel=(m:string)=>({REREADING:'Releitura',ACTIVE_RECALL:'Recuperação ativa',QUESTIONS:'Questões',FLASHCARDS:'Flashcards'}[m]??m)
const dateLabel=(v:string)=>new Date(v+'T12:00:00').toLocaleDateString('pt-BR',{day:'2-digit',month:'long',year:'numeric'})
async function load(){loading.value=true;error.value='';try{reviews.value=await api<Review[]>('/api/reviews');for(const r of reviews.value){newDates.value[r.id]=r.dueDate;if(!contentNames.value[r.contentId]){try{const content=await api<Content>('/api/library/contents/'+r.contentId);contentNames.value[r.contentId]=content.name}catch{contentNames.value[r.contentId]='Conteúdo indisponível'}}}if(selected.value)await loadAttempts(selected.value)}catch(e){error.value=e instanceof Error?e.message:'Não foi possível carregar as revisões.'}finally{loading.value=false}}
async function loadAttempts(id:string){selected.value=id;try{attempts.value[id]=await api<Attempt[]>('/api/reviews/'+id+'/attempts')}catch(e){error.value=e instanceof Error?e.message:'Não foi possível carregar as tentativas.'}}
async function postpone(r:Review){const dueDate=newDates.value[r.id];if(!dueDate||dueDate<today){error.value='Escolha uma data igual ou posterior a hoje.';return}busy.value=true;error.value='';try{await api('/api/reviews/'+r.id+'/postpone',{method:'PUT',body:JSON.stringify({dueDate})});notice.value='Data da revisão atualizada.';await load()}catch(e){error.value=e instanceof Error?e.message:'Não foi possível adiar a revisão.'}finally{busy.value=false}}
async function cancel(r:Review){if(!window.confirm('Cancelar esta revisão? O histórico será preservado.'))return;busy.value=true;error.value='';try{await api('/api/reviews/'+r.id+'/cancel',{method:'POST'});notice.value='Revisão cancelada.';await load()}catch(e){error.value=e instanceof Error?e.message:'Não foi possível cancelar a revisão.'}finally{busy.value=false}}
onMounted(load)
</script>
<template>
<main class="app-shell">
<header class="topbar"><a class="wordmark" href="/">aprova<span>track</span></a><nav class="main-nav"><RouterLink to="/">Painel</RouterLink><RouterLink to="/library">Biblioteca</RouterLink><RouterLink to="/goals">Metas</RouterLink><RouterLink to="/contests">Concursos</RouterLink><RouterLink to="/settings">Configurações</RouterLink><RouterLink to="/planning">Planejamento</RouterLink><RouterLink to="/activities">Execução</RouterLink><RouterLink to="/reviews">Revisões</RouterLink><RouterLink to="/flashcards">Flashcards</RouterLink></nav><div class="user-area"><span>{{auth.user?.displayName}}</span><button class="text-button" @click="auth.logout().then(()=>$router.replace('/login'))">Sair</button></div></header>
<section class="page-content"><div class="page-heading"><div><p class="eyebrow">CICLO DE APRENDIZAGEM</p><h1>Revisões adaptativas</h1><p class="muted">Acompanhe as datas, entenda as recomendações e ajuste sua rotina.</p></div></div>
<div class="week-toolbar"><strong>{{filtered.length}} revisões</strong><select v-model="filter" class="filter-select"><option value="OPEN">Pendentes e adiadas</option><option value="OVERDUE">Atrasadas</option><option value="COMPLETED">Concluídas</option><option value="ALL">Todas</option></select><RouterLink to="/activities" class="primary-button compact">Ir para execução</RouterLink></div>
<p v-if="error" class="notice" role="alert">{{error}}</p><p v-if="notice" class="success-notice" role="status">{{notice}}</p><p v-if="loading" class="muted">Carregando revisões...</p>
<section v-else-if="filtered.length" class="review-list"><article v-for="r in filtered" :key="r.id" class="review-card">
<div class="review-card-head"><div><span class="review-status" :class="r.status.toLowerCase()">{{r.status}}</span><h2>{{contentNames[r.contentId]||'Carregando conteúdo...'}}</h2></div><strong :class="{'overdue-text':r.dueDate<today&&['PENDING','POSTPONED'].includes(r.status)}">{{dateLabel(r.dueDate)}}</strong></div>
<p>{{modalityLabel(r.modality)}} · intervalo atual: {{r.intervalDays}} dia(s)</p><p class="muted">{{r.rationale}}</p>
<div v-if="['PENDING','POSTPONED'].includes(r.status)" class="review-actions"><label>Nova data<input v-model="newDates[r.id]" type="date" :min="today"></label><button class="secondary-button" :disabled="busy" @click="postpone(r)">Adiar</button><button class="text-button danger-text" :disabled="busy" @click="cancel(r)">Cancelar</button></div>
<div class="review-actions"><RouterLink v-if="['PENDING','POSTPONED'].includes(r.status)" :to="{path:'/activities',query:{reviewId:r.id}}" class="primary-button compact">Abrir atividade</RouterLink><button class="text-button" @click="loadAttempts(r.id)">{{selected===r.id?'Atualizar histórico':'Ver tentativas'}}</button></div>
<div v-if="selected===r.id" class="attempt-list"><p v-if="!attempts[r.id]?.length" class="muted">Nenhuma tentativa registrada.</p><div v-for="a in attempts[r.id]||[]" :key="a.id" class="progress-row"><span>{{dateLabel(a.attemptedAt.slice(0,10))}} · desempenho {{a.performance}}/5 · dificuldade {{a.difficulty}}/5 · confiança {{a.confidence}}/5</span><strong>{{a.correctCount}}/{{a.questionCount}} questões · {{a.durationMinutes}} min</strong></div><p v-if="attempts[r.id]?.[0]?.notes" class="muted">{{attempts[r.id][0].notes}}</p></div>
</article></section><div v-else class="empty-state"><h3>Nenhuma revisão neste filtro</h3><p>As revisões pendentes aparecerão aqui quando forem agendadas pelo planejamento ou pelo ciclo adaptativo.</p><RouterLink to="/planning" class="primary-button compact">Ver planejamento</RouterLink></div>
</section></main>
</template>