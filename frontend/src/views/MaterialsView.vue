<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { api } from '../api/http'
import { useRoute } from 'vue-router'

type MaterialType = 'BOOK'|'CHAPTER'|'HANDOUT'|'VIDEO'|'COURSE'|'ARTICLE'|'DOCUMENTATION'|'EXTERNAL_LINK'
interface Material { id:string; title:string; type:MaterialType; authorOrganization:string|null; description:string|null; externalUrl:string|null; editionVersion:string|null; languageCode:string|null; notes:string|null }
interface Content { id:string; name:string; description:string|null }
interface Depth { id:string; contentId:string; code:string; name:string; sequenceOrder:number }
interface Progress { status:'NOT_STARTED'|'IN_PROGRESS'|'COMPLETED'; progressPercent:number }
interface ReadingPosition { id:string|null; materialId:string; contentId:string|null; pageNumber:number|null; locator:string|null; progressPercent:number; updatedAt:string|null }
interface ReadingSession { id:string; materialId:string; contentId:string|null; status:'RUNNING'|'PAUSED'|'COMPLETED'; startedAt:string; pausedAt:string|null; endedAt:string|null; activeSeconds:number }
interface Annotation { id:string; materialId:string; contentId:string|null; pageNumber:number|null; locator:string|null; body:string; createdAt:string; updatedAt:string }
const auth=useAuthStore(), route=useRoute()
const materials=ref<Material[]>([]), contents=ref<Content[]>([]), depths=ref<Depth[]>([])
const query=ref(''), typeFilter=ref(''), selected=ref<Material|null>(null)
const loading=ref(true), busy=ref(false), error=ref(''), notice=ref('')
const showForm=ref(false), editingId=ref<string|null>(null)
const title=ref(''), type=ref<MaterialType>('BOOK'), authorOrganization=ref(''), description=ref(''), externalUrl=ref(''), editionVersion=ref(''), languageCode=ref('pt-BR'), notes=ref('')
const selectedContentId=ref(''), selectedDepthId=ref(''), role=ref('COMPLEMENTARY'), recommendationNote=ref('')
const progress=ref<Progress>({status:'NOT_STARTED',progressPercent:0})
const readingPosition=ref<ReadingPosition>({id:null,materialId:'',contentId:null,pageNumber:null,locator:null,progressPercent:0,updatedAt:null})
const readingSession=ref<ReadingSession|null>(null), readingHistory=ref<ReadingSession[]>([]), annotations=ref<Annotation[]>([])
const annotationBody=ref(''), annotationPage=ref<number|null>(null), annotationLocator=ref(''), editingAnnotationId=ref<string|null>(null)
const readingBusy=ref(false), tick=ref(0)
let ticker:number|undefined
const elapsedReadingSeconds=computed(()=> (readingSession.value?.activeSeconds??0)+(readingSession.value?.status==='RUNNING'?tick.value:0))
function durationLabel(seconds:number){const h=Math.floor(seconds/3600),m=Math.floor((seconds%3600)/60),s=seconds%60;return [h,m,s].map(v=>String(v).padStart(2,'0')).join(':')}
function readingUrl(suffix:string){const params=new URLSearchParams();if(selectedContentId.value)params.set('contentId',selectedContentId.value);return '/api/library/materials/'+selected.value?.id+suffix+(params.size?'?'+params.toString():'')}
const types: {value:MaterialType;label:string}[]=[
 {value:'BOOK',label:'Livro'},{value:'CHAPTER',label:'Capítulo'},{value:'HANDOUT',label:'Apostila'},{value:'VIDEO',label:'Vídeo'},
 {value:'COURSE',label:'Curso'},{value:'ARTICLE',label:'Artigo'},{value:'DOCUMENTATION',label:'Documentação'},{value:'EXTERNAL_LINK',label:'Link externo'}
]
const filtered= computed(()=>materials.value)
function typeName(value:string){return types.find(x=>x.value===value)?.label??value}
async function load(){
 loading.value=true;error.value=''
 try{
  const params=new URLSearchParams({page:'0',size:'100'})
  if(query.value.trim())params.set('q',query.value.trim())
  if(typeFilter.value)params.set('type',typeFilter.value)
  const [m,c]=await Promise.all([api<Material[]>('/api/library/materials?'+params),api<Content[]>('/api/library/contents?page=0&size=100')])
  materials.value=m;contents.value=c
  if(selected.value&&!m.some(x=>x.id===selected.value?.id))selected.value=null
  const requestedMaterial=String(route.query.materialId??'')
  if(requestedMaterial){const match=m.find(x=>x.id===requestedMaterial);if(match){selectedContentId.value=String(route.query.contentId??'');await selectMaterial(match)}}
 }catch(e){error.value=e instanceof Error?e.message:'Não foi possível carregar os materiais.'}
 finally{loading.value=false}
}
function resetForm(){
 editingId.value=null;title.value='';type.value='BOOK';authorOrganization.value='';description.value='';externalUrl.value='';editionVersion.value='';languageCode.value='pt-BR';notes.value='';showForm.value=true
}
function editMaterial(m:Material){
 editingId.value=m.id;title.value=m.title;type.value=m.type;authorOrganization.value=m.authorOrganization??'';description.value=m.description??''
 externalUrl.value=m.externalUrl??'';editionVersion.value=m.editionVersion??'';languageCode.value=m.languageCode??'';notes.value=m.notes??'';showForm.value=true
}
async function saveMaterial(){
 if(!title.value.trim())return
 if(externalUrl.value.trim()){try{const u=new URL(externalUrl.value);if(!['http:','https:'].includes(u.protocol))throw new Error()}catch{error.value='Informe uma URL válida começando com http:// ou https://.';return}}
 busy.value=true;error.value=''
 const payload={title:title.value.trim(),type:type.value,authorOrganization:authorOrganization.value||null,description:description.value||null,externalUrl:externalUrl.value||null,editionVersion:editionVersion.value||null,languageCode:languageCode.value||null,notes:notes.value||null}
 try{
  const saved=await api<Material>(editingId.value?'/api/library/materials/'+editingId.value:'/api/library/materials',{method:editingId.value?'PUT':'POST',body:JSON.stringify(payload)})
  showForm.value=false;await load();await selectMaterial(saved);notice.value=editingId.value?'Material atualizado.':'Material cadastrado.'
 }catch(e){error.value=e instanceof Error?e.message:'Não foi possível salvar o material.'}
 finally{busy.value=false}
}
async function loadReading(){
 if(!selected.value)return
 readingBusy.value=true
 try{
  const base='/api/library/materials/'+selected.value.id
  const [position,session,history,notes]=await Promise.all([api<ReadingPosition>(readingUrl('/reading-position')),api<ReadingSession|null>(base+'/reading-sessions/current'),api<ReadingSession[]>(base+'/reading-sessions'),api<Annotation[]>(readingUrl('/annotations'))])
  readingPosition.value=position;readingSession.value=session??null;readingHistory.value=history;annotations.value=notes;tick.value=0
  if(ticker!==undefined)window.clearInterval(ticker)
  ticker=window.setInterval(()=>{if(readingSession.value?.status==='RUNNING')tick.value++},1000)
 }catch(e){error.value=e instanceof Error?e.message:'Não foi possível carregar o acompanhamento de leitura.'}
 finally{readingBusy.value=false}
}
async function readingAction(action:'start'|'pause'|'resume'|'finish'){
 if(!selected.value)return
 readingBusy.value=true;error.value=''
 try{
  const base='/api/library/materials/'+selected.value.id
  const url=action==='start'?readingUrl('/reading-sessions'):base+'/reading-sessions/'+readingSession.value?.id+'/'+action
  readingSession.value=await api<ReadingSession>(url,{method:'POST'})
  await loadReading()
  notice.value='Sessão de leitura atualizada.'
 }catch(e){error.value=e instanceof Error?e.message:'Não foi possível atualizar a sessão.'}
 finally{readingBusy.value=false}
}
async function saveReadingPosition(){
 if(!selected.value)return
 readingBusy.value=true
 try{readingPosition.value=await api<ReadingPosition>(readingUrl('/reading-position'),{method:'PUT',body:JSON.stringify({pageNumber:readingPosition.value.pageNumber,locator:readingPosition.value.locator,progressPercent:readingPosition.value.progressPercent})});notice.value='Posição de leitura salva.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível salvar a posição.'}
 finally{readingBusy.value=false}
}
function resetAnnotation(){editingAnnotationId.value=null;annotationBody.value='';annotationPage.value=readingPosition.value.pageNumber;annotationLocator.value=''}
function editAnnotation(note:Annotation){editingAnnotationId.value=note.id;annotationBody.value=note.body;annotationPage.value=note.pageNumber;annotationLocator.value=note.locator??''}
async function saveAnnotation(){
 if(!selected.value||!annotationBody.value.trim())return
 readingBusy.value=true
 try{const base='/api/library/materials/'+selected.value.id;const url=editingAnnotationId.value?base+'/annotations/'+editingAnnotationId.value:readingUrl('/annotations');await api<Annotation>(url,{method:editingAnnotationId.value?'PUT':'POST',body:JSON.stringify({pageNumber:annotationPage.value,locator:annotationLocator.value||null,body:annotationBody.value.trim()})});resetAnnotation();await loadReading();notice.value='Anotação salva.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível salvar a anotação.'}
 finally{readingBusy.value=false}
}
async function deleteAnnotation(note:Annotation){
 if(!selected.value||!window.confirm('Arquivar esta anotação?'))return
 readingBusy.value=true
 try{await api('/api/library/materials/'+selected.value.id+'/annotations/'+note.id,{method:'DELETE'});await loadReading();notice.value='Anotação arquivada.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível arquivar a anotação.'}
 finally{readingBusy.value=false}
}
async function selectMaterial(m:Material){
 selected.value=m;error.value='';readingSession.value=null;readingHistory.value=[];annotations.value=[];resetAnnotation()
 try{
  progress.value=await api<Progress>('/api/library/materials/'+m.id+'/progress');await loadReading()
 }catch(e){error.value=e instanceof Error?e.message:'Não foi possível carregar os detalhes.'}
}
async function loadDepths(){depths.value=selectedContentId.value?await api<Depth[]>('/api/library/contents/'+selectedContentId.value+'/depths'):[];selectedDepthId.value='';if(selected.value)await loadReading()}
async function associateContent(){
 if(!selected.value||!selectedContentId.value)return
 busy.value=true;try{await api('/api/library/contents/'+selectedContentId.value+'/materials/'+selected.value.id,{method:'PUT',body:JSON.stringify({role:role.value,recommendationNote:recommendationNote.value||null})});await selectMaterial(selected.value);notice.value='Material associado ao conteúdo.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível associar o material.'}finally{busy.value=false}
}
async function associateDepth(){
 if(!selected.value||!selectedDepthId.value)return
 busy.value=true;try{await api('/api/library/depths/'+selectedDepthId.value+'/materials/'+selected.value.id,{method:'PUT',body:JSON.stringify({role:role.value,recommendationNote:recommendationNote.value||null})});await selectMaterial(selected.value);notice.value='Material recomendado para a profundidade.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível associar à profundidade.'}finally{busy.value=false}
}
function normalizeProgress(){
 if(progress.value.status==='NOT_STARTED')progress.value.progressPercent=0
 else if(progress.value.status==='COMPLETED')progress.value.progressPercent=100
 else if(progress.value.progressPercent<1||progress.value.progressPercent>99)progress.value.progressPercent=1
}
async function updateProgress(){
 if(!selected.value)return
 normalizeProgress()
 busy.value=true;try{progress.value=await api<Progress>('/api/library/materials/'+selected.value.id+'/progress',{method:'PUT',body:JSON.stringify(progress.value)});notice.value='Progresso atualizado.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível atualizar o progresso.'}finally{busy.value=false}
}
async function archiveMaterial(m:Material){
 if(!window.confirm('Arquivar este material? O histórico e as associações serão preservados.'))return
 busy.value=true;try{await api('/api/library/materials/'+m.id+'/archive',{method:'POST'});selected.value=null;await load();notice.value='Material arquivado.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível arquivar o material.'}finally{busy.value=false}
}
onMounted(load)
onUnmounted(()=>{if(ticker!==undefined)window.clearInterval(ticker)})
</script>

<template>
<main class="app-shell">
<header class="topbar"><RouterLink class="wordmark" to="/">aprova<span>track</span></RouterLink>
<nav class="main-nav"><RouterLink to="/">Painel</RouterLink><RouterLink to="/library">Biblioteca</RouterLink><RouterLink to="/materials">Materiais</RouterLink><RouterLink to="/goals">Metas</RouterLink><RouterLink to="/contests">Concursos</RouterLink><RouterLink to="/planning">Planejamento</RouterLink><RouterLink to="/activities">Execução</RouterLink><RouterLink to="/reviews">Revisões</RouterLink><RouterLink to="/flashcards">Flashcards</RouterLink></nav>
<div class="user-area"><span>{{auth.user?.displayName}}</span><button class="text-button" @click="auth.logout().then(()=>$router.replace('/login'))">Sair</button></div></header>
<section class="page-content">
<div class="page-heading"><div><p class="eyebrow">BIBLIOTECA DE ESTUDOS</p><h1>Materiais</h1><p class="muted">Cadastre fontes de estudo, associe-as aos conteúdos e acompanhe seu progresso.</p></div><button class="primary-button compact" @click="resetForm">Novo material</button></div>
<p v-if="error" class="notice" role="alert">{{error}}</p><p v-if="notice" class="success-notice" role="status">{{notice}}</p>
<div class="material-toolbar"><input v-model="query" placeholder="Buscar por título ou autor..." @keyup.enter="load"><select v-model="typeFilter" @change="load"><option value="">Todos os tipos</option><option v-for="t in types" :key="t.value" :value="t.value">{{t.label}}</option></select><button class="secondary-button" @click="load">Buscar</button></div>
<p v-if="loading" class="muted">Carregando materiais...</p>
<div v-else class="materials-layout">
<section class="panel"><h2>Catálogo <span class="count-pill">{{filtered.length}}</span></h2>
<button v-for="m in filtered" :key="m.id" class="material-list-item" :class="{selected:selected?.id===m.id}" @click="selectMaterial(m)">
<span class="material-list-head"><strong>{{m.title}}</strong><small>{{typeName(m.type)}}</small></span><small>{{m.authorOrganization||m.editionVersion||'Sem autoria informada'}}</small>
</button><p v-if="!filtered.length" class="muted">Nenhum material encontrado. Cadastre seu primeiro material.</p></section>
<section class="panel">
<template v-if="selected">
<div class="section-toolbar"><div><p class="eyebrow">MATERIAL SELECIONADO</p><h2>{{selected.title}}</h2></div><button class="text-button" @click="editMaterial(selected)">Editar</button></div>
<p class="muted">{{typeName(selected.type)}} · {{selected.authorOrganization||'Autoria não informada'}} <span v-if="selected.editionVersion">· {{selected.editionVersion}}</span></p>
<p>{{selected.description||'Sem descrição.'}}</p><p v-if="selected.externalUrl"><a :href="selected.externalUrl" target="_blank" rel="noopener noreferrer">Abrir material em nova aba ↗</a></p>
<div v-if="selected.notes" class="material-notes"><strong>Notas</strong><p>{{selected.notes}}</p></div>
<h3>Progresso geral</h3><div class="material-progress-form"><label>Status<select v-model="progress.status" @change="normalizeProgress"><option value="NOT_STARTED">Não iniciado</option><option value="IN_PROGRESS">Em andamento</option><option value="COMPLETED">Concluído</option></select></label><label>Progresso (%)<input v-model.number="progress.progressPercent" type="number" min="0" max="100"></label><button class="secondary-button" :disabled="busy" @click="updateProgress">Salvar progresso</button></div>
<h3>Associar a conteúdo</h3><div class="association-form"><select v-model="selectedContentId" @change="loadDepths"><option value="">Selecione um conteúdo</option><option v-for="c in contents" :key="c.id" :value="c.id">{{c.name}}</option></select><select v-model="role"><option value="MAIN">Principal</option><option value="COMPLEMENTARY">Complementar</option></select><input v-model="recommendationNote" placeholder="Orientação de estudo (opcional)"><button class="secondary-button" :disabled="busy||!selectedContentId" @click="associateContent">Associar conteúdo</button></div>
<div v-if="depths.length" class="association-form"><select v-model="selectedDepthId"><option value="">Profundidade (opcional)</option><option v-for="d in depths" :key="d.id" :value="d.id">{{d.sequenceOrder}} · {{d.name}}</option></select><button class="secondary-button" :disabled="busy||!selectedDepthId" @click="associateDepth">Recomendar nesta profundidade</button></div>
<section v-if="selected.externalUrl && /\\.pdf(?:$|[?#])/i.test(selected.externalUrl)" class="pdf-reader-panel">
<div class="section-toolbar"><div><h3>Leitor PDF</h3><p class="muted">Visualização no navegador. A posição da página pode ser salva no acompanhamento abaixo.</p></div><a :href="selected.externalUrl" target="_blank" rel="noopener noreferrer">Abrir em nova aba ↗</a></div>
<iframe class="pdf-reader-frame" :src="selected.externalUrl + (selected.externalUrl.includes('#') ? '&' : '#') + 'page=' + (readingPosition.pageNumber || 1)" title="Leitor do documento PDF" loading="lazy"></iframe>
</section>
<h3>Acompanhamento de leitura</h3>
<div class='reading-session-panel'><div class='reading-timer'><strong>{{durationLabel(elapsedReadingSeconds)}}</strong><small>tempo ativo nesta sessão</small></div><div class='activity-actions'>
<button v-if="!readingSession||readingSession.status==='COMPLETED'" class='primary-button compact' :disabled='readingBusy' @click="readingAction('start')">Iniciar leitura</button>
<button v-if="readingSession?.status==='RUNNING'" class='secondary-button' :disabled='readingBusy' @click="readingAction('pause')">Pausar</button>
<button v-if="readingSession?.status==='PAUSED'" class='primary-button compact' :disabled='readingBusy' @click="readingAction('resume')">Retomar</button>
<button v-if="readingSession&&readingSession.status!=='COMPLETED'" class='secondary-button' :disabled='readingBusy' @click="readingAction('finish')">Finalizar</button></div><p class='muted'>O tempo é contabilizado pelo servidor; pausas não entram no total.</p></div>
<div class='reading-position-form'><label>Página<input v-model.number='readingPosition.pageNumber' type='number' min='1' placeholder='Página atual'></label><label>Progresso (%)<input v-model.number='readingPosition.progressPercent' type='number' min='0' max='100'></label><label>Localizador<input v-model='readingPosition.locator' maxlength='1000' placeholder='Capítulo, seção ou posição'></label><button class='secondary-button' :disabled='readingBusy' @click='saveReadingPosition'>Salvar posição</button></div>
<p v-if='readingPosition.updatedAt' class='muted'>Última posição salva em {{new Date(readingPosition.updatedAt).toLocaleString('pt-BR')}}</p>
<h3>Anotações</h3><form class='reading-annotation-form' @submit.prevent='saveAnnotation'><label>Página<input v-model.number='annotationPage' type='number' min='1' placeholder='Página (opcional)'></label><label>Localizador<input v-model='annotationLocator' maxlength='1000' placeholder='Seção ou referência'></label><label>Anotação<textarea v-model='annotationBody' rows='3' maxlength='10000' placeholder='Registre uma ideia, dúvida ou resumo...' required></textarea></label><div class='modal-actions'><button v-if='editingAnnotationId' type='button' class='secondary-button' @click='resetAnnotation'>Cancelar edição</button><button class='primary-button compact' :disabled='readingBusy||!annotationBody.trim()'>{{editingAnnotationId?'Atualizar anotação':'Adicionar anotação'}}</button></div></form>
<div v-for='note in annotations' :key='note.id' class='reading-note'><div><strong>{{note.pageNumber?'Página '+note.pageNumber:'Anotação geral'}}</strong><small v-if='note.locator'> · {{note.locator}}</small></div><p>{{note.body}}</p><div class='button-row'><button class='text-button' @click='editAnnotation(note)'>Editar</button><button class='text-button danger-text' @click='deleteAnnotation(note)'>Arquivar</button></div></div><p v-if='!annotations.length' class='muted'>Nenhuma anotação registrada para este contexto.</p>
<h3>Histórico de sessões</h3><div v-for='session in readingHistory' :key='session.id' class='progress-row'><span>{{new Date(session.startedAt).toLocaleString("pt-BR")}} · {{session.status==='COMPLETED'?'Concluída':session.status==='PAUSED'?'Pausada':'Em andamento'}}</span><strong>{{durationLabel(session.activeSeconds)}}</strong></div><p v-if='!readingHistory.length' class='muted'>As sessões realizadas aparecerão aqui.</p>
<div class="button-row material-footer"><button class="secondary-button danger-outline" :disabled="busy" @click="archiveMaterial(selected)">Arquivar material</button></div>
</template>
<div v-else class="empty-state"><h3>Selecione um material</h3><p>Os detalhes, progresso e associações serão exibidos aqui.</p></div>
</section></div>
</section>
<div v-if="showForm" class="modal-backdrop" @click.self="showForm=false"><form class="modal-card material-modal" @submit.prevent="saveMaterial">
<h2>{{editingId?'Editar material':'Novo material'}}</h2><label>Título<input v-model="title" maxlength="240" required></label>
<label>Tipo<select v-model="type"><option v-for="t in types" :key="t.value" :value="t.value">{{t.label}}</option></select></label>
<label>Autor ou organização<input v-model="authorOrganization" maxlength="180"></label><label>Descrição<textarea v-model="description" rows="3"></textarea></label>
<label>URL externa<input v-model="externalUrl" type="url" placeholder="https://..."></label><div class="form-grid"><label>Edição / versão<input v-model="editionVersion" maxlength="120"></label><label>Idioma<input v-model="languageCode" maxlength="20"></label></div>
<label>Notas<textarea v-model="notes" rows="2"></textarea></label><div class="modal-actions"><button type="button" class="secondary-button" @click="showForm=false">Cancelar</button><button type="submit" class="primary-button compact" :disabled="busy">{{busy?'Salvando...':'Salvar material'}}</button></div>
</form></div>
</main>
</template>