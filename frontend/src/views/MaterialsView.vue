<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { api } from '../api/http'

type MaterialType = 'BOOK'|'CHAPTER'|'HANDOUT'|'VIDEO'|'COURSE'|'ARTICLE'|'DOCUMENTATION'|'EXTERNAL_LINK'
interface Material { id:string; title:string; type:MaterialType; authorOrganization:string|null; description:string|null; externalUrl:string|null; editionVersion:string|null; languageCode:string|null; notes:string|null }
interface Content { id:string; name:string; description:string|null }
interface Depth { id:string; contentId:string; code:string; name:string; sequenceOrder:number }
interface Progress { status:'NOT_STARTED'|'IN_PROGRESS'|'COMPLETED'; progressPercent:number }
interface Association { materialId:string; role:string; sequenceOrder:number; recommendationNote:string|null; title:string; type:MaterialType }
const auth=useAuthStore()
const materials=ref<Material[]>([]), contents=ref<Content[]>([]), depths=ref<Depth[]>([])
const query=ref(''), typeFilter=ref(''), selected=ref<Material|null>(null)
const loading=ref(true), busy=ref(false), error=ref(''), notice=ref('')
const showForm=ref(false), editingId=ref<string|null>(null)
const title=ref(''), type=ref<MaterialType>('BOOK'), authorOrganization=ref(''), description=ref(''), externalUrl=ref(''), editionVersion=ref(''), languageCode=ref('pt-BR'), notes=ref('')
const selectedContentId=ref(''), selectedDepthId=ref(''), role=ref('COMPLEMENTARY'), recommendationNote=ref('')
const progress=ref<Progress>({status:'NOT_STARTED',progressPercent:0})
const contentAssociations=ref<Association[]>([]), depthAssociations=ref<Association[]>([])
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
async function selectMaterial(m:Material){
 selected.value=m;error.value=''
 try{
  const [p,ca,da]=await Promise.all([
   api<Progress>('/api/library/materials/'+m.id+'/progress'),
   api<Association[]>('/api/library/contents/'+(selectedContentId.value||'00000000-0000-0000-0000-000000000000')+'/materials').catch(()=>[]),
   selectedDepthId.value?api<Association[]>('/api/library/depths/'+selectedDepthId.value+'/materials').catch(()=>[]):Promise.resolve([])
  ])
  progress.value=p;contentAssociations.value=ca;depthAssociations.value=da
 }catch(e){error.value=e instanceof Error?e.message:'Não foi possível carregar os detalhes.'}
}
async function loadDepths(){depths.value=selectedContentId.value?await api<Depth[]>('/api/library/contents/'+selectedContentId.value+'/depths'):[];selectedDepthId.value=''}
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
async function updateProgress(){
 if(!selected.value)return
 busy.value=true;try{progress.value=await api<Progress>('/api/library/materials/'+selected.value.id+'/progress',{method:'PUT',body:JSON.stringify(progress.value)});notice.value='Progresso atualizado.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível atualizar o progresso.'}finally{busy.value=false}
}
async function archiveMaterial(m:Material){
 if(!window.confirm('Arquivar este material? O histórico e as associações serão preservados.'))return
 busy.value=true;try{await api('/api/library/materials/'+m.id+'/archive',{method:'POST'});selected.value=null;await load();notice.value='Material arquivado.'}
 catch(e){error.value=e instanceof Error?e.message:'Não foi possível arquivar o material.'}finally{busy.value=false}
}
onMounted(load)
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
<h3>Progresso geral</h3><div class="material-progress-form"><label>Status<select v-model="progress.status"><option value="NOT_STARTED">Não iniciado</option><option value="IN_PROGRESS">Em andamento</option><option value="COMPLETED">Concluído</option></select></label><label>Progresso (%)<input v-model.number="progress.progressPercent" type="number" min="0" max="100"></label><button class="secondary-button" :disabled="busy" @click="updateProgress">Salvar progresso</button></div>
<h3>Associar a conteúdo</h3><div class="association-form"><select v-model="selectedContentId" @change="loadDepths"><option value="">Selecione um conteúdo</option><option v-for="c in contents" :key="c.id" :value="c.id">{{c.name}}</option></select><select v-model="role"><option value="MAIN">Principal</option><option value="COMPLEMENTARY">Complementar</option></select><input v-model="recommendationNote" placeholder="Orientação de estudo (opcional)"><button class="secondary-button" :disabled="busy||!selectedContentId" @click="associateContent">Associar conteúdo</button></div>
<div v-if="depths.length" class="association-form"><select v-model="selectedDepthId"><option value="">Profundidade (opcional)</option><option v-for="d in depths" :key="d.id" :value="d.id">{{d.sequenceOrder}} · {{d.name}}</option></select><button class="secondary-button" :disabled="busy||!selectedDepthId" @click="associateDepth">Recomendar nesta profundidade</button></div>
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