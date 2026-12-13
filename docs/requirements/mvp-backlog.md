# Backlog do MVP — AprovaTrack

**Versão:** 1.0  
**Status:** Baseline inicial  
**Referências:** `product-scope.md`, `architecture.md`, `domain-model.md`, `AGENTS.md`

## 1. Objetivo do MVP

Entregar uma jornada funcional que permita configurar o ambiente de estudo, organizar uma biblioteca reutilizável, cadastrar um concurso e seu edital, mapear os requisitos para conteúdos e gerar um planejamento semanal executável. O sistema deve registrar a execução e apresentar indicadores essenciais.

O backlog é incremental. Uma história só será considerada concluída quando seus critérios de aceitação e testes aplicáveis forem atendidos.

## 2. Priorização

- **P0 — Obrigatório para a primeira versão utilizável:** necessário para a jornada principal.
- **P1 — Importante no MVP:** necessário para completar o ciclo básico de estudo, mas pode entrar após a primeira jornada vertical.
- **P2 — Posterior:** versão 1.1 ou 2.0; não antecipar sem decisão registrada.

## 3. Épicos

| Épico | Nome | Prioridade | Resultado |
|---|---|---:|---|
| EP-01 | Fundação técnica | P0 | Aplicações executáveis, banco e testes básicos |
| EP-02 | Identidade e configuração | P0 | Preferências, disponibilidade e dados do usuário |
| EP-03 | Biblioteca de conhecimento | P0 | Categorias, disciplinas e conteúdos reutilizáveis |
| EP-04 | Concursos e editais | P0 | Cadastro de concurso, edital e itens versionados |
| EP-05 | Mapeamento do edital | P0 | Associação entre itens do edital e conteúdos |
| EP-06 | Metas e planejamento | P0 | Metas e geração revisável de plano semanal |
| EP-07 | Atividades e calendário | P0 | Atividades, blocos e estados de execução |
| EP-08 | Sessões de estudo | P0 | Cronômetro, recuperação e histórico de sessões |
| EP-09 | Evidências e avaliações básicas | P1 | Autoavaliação e registro agregado de questões |
| EP-10 | Revisões básicas | P1 | Agendamento e registro de revisões |
| EP-11 | Dashboard essencial | P1 | Tempo, execução, progresso e cobertura |
| EP-12 | Segurança e proteção de dados | P0 | Autenticação, propriedade, backup e exportação básica |

## 4. Histórias de usuário

### EP-01 — Fundação técnica

**US-001 — Inicializar backend**  
Como pessoa desenvolvedora, quero uma aplicação Spring Boot inicializada para implementar os casos de uso do AprovaTrack.

Critérios de aceitação:
- Projeto Maven executa localmente.
- Java e Spring Boot utilizados são versões compatíveis e registradas.
- Endpoint de saúde responde.
- Configurações por ambiente não contêm segredos.
- Teste de contexto da aplicação passa.

Tarefas técnicas:
- Validar versões e compatibilidade do toolchain.
- Criar projeto Spring Boot.
- Configurar estrutura inicial por feature.
- Configurar tratamento global de erros e validação básica.
- Adicionar teste de contexto.

**US-002 — Subir PostgreSQL localmente**  
Como pessoa desenvolvedora, quero iniciar o PostgreSQL por Docker Compose para ter um ambiente reproduzível.

Critérios:
- Serviço inicia com volume persistente.
- Credenciais vêm de variáveis locais não versionadas.
- Existe arquivo `.env.example` sem segredos.
- Healthcheck confirma disponibilidade.
- Instruções de inicialização e encerramento estão documentadas.

**US-003 — Versionar o esquema do banco**  
Como pessoa desenvolvedora, quero gerenciar alterações do banco com Flyway.

Critérios:
- Migrações executam na inicialização do ambiente de desenvolvimento.
- Falha de migração interrompe a inicialização de forma visível.
- Uma migração de teste é aplicada em banco PostgreSQL real.
- Não utilizar `ddl-auto=update` como mecanismo de evolução do esquema.

**US-004 — Automatizar verificações**  
Como pessoa desenvolvedora, quero executar testes e build de forma reproduzível.

Critérios:
- Maven executa testes unitários.
- Testes de integração podem utilizar Testcontainers.
- Pipeline inicial executa build e testes em pull requests.
- O pipeline não declara sucesso quando testes não foram executados.

### EP-02 — Identidade e configuração

**US-010 — Configurar preferências iniciais**  
Como usuário, quero registrar preferências e objetivos profissionais para orientar as sugestões do sistema.

Critérios:
- É possível cadastrar múltiplos objetivos profissionais.
- Um objetivo pode ser principal; os demais podem ser secundários ou temporários.
- O foco estratégico em TI é uma preferência inicial editável.
- Configurações podem ser alteradas sem apagar histórico.

**US-011 — Registrar disponibilidade**  
Como usuário, quero informar disponibilidade semanal e exceções para que o planejamento respeite meus limites.

Critérios:
- Suporta disponibilidade fixa, flexível e híbrida.
- Diferencia objetivo diário, limite máximo e carga planejada.
- Permite dias de descanso e exceções temporárias.
- Reserva padrão de 15% da disponibilidade, configurável entre 10% e 20%.

### EP-03 — Biblioteca de conhecimento

**US-020 — Gerenciar categorias e disciplinas**  
Como usuário, quero organizar disciplinas em categorias para navegar pela biblioteca.

Critérios:
- Disciplina pode pertencer a mais de uma categoria.
- Disciplina não depende de hierarquia entre disciplinas.
- Arquivamento não apaga histórico.

**US-021 — Gerenciar conteúdos hierárquicos**  
Como usuário, quero criar conteúdos e subconteúdos para representar assuntos de estudo.

Critérios:
- Conteúdo pode ter hierarquia de profundidade ilimitada.
- Conteúdo pode ser associado a várias disciplinas e trilhas sem duplicação.
- Relações hierárquicas não podem formar ciclos.
- Remover associação não exclui o conteúdo.
- Conteúdos com histórico relevante são arquivados, não removidos permanentemente.

**US-022 — Configurar profundidade de aprendizagem**  
Como usuário, quero definir níveis de profundidade por conteúdo para representar o conhecimento exigido em diferentes objetivos.

Critérios:
- Níveis podem ser configuráveis.
- Profundidade é independente da posição hierárquica do conteúdo.
- Pré-requisitos podem ser registrados.
- Pré-requisitos geram alertas, mas não bloqueiam o estudo.

### EP-04 — Concursos e editais

**US-030 — Cadastrar concurso**  
Como usuário, quero cadastrar concursos de interesse para organizar minha preparação.

Critérios:
- Concurso pode existir sem edital publicado.
- Situação administrativa é separada da prioridade estratégica.
- É possível manter vários concursos e definir um principal.
- Dados e histórico de concursos concluídos permanecem disponíveis.

**US-031 — Registrar edital e versões**  
Como usuário, quero registrar os itens do edital e preservar versões para acompanhar alterações.

Critérios:
- Cadastro manual disponível no MVP.
- Itens suportam hierarquia.
- Nova versão não sobrescreve a anterior.
- Alterações relevantes podem ser comparadas.

### EP-05 — Mapeamento do edital

**US-040 — Mapear item do edital para conteúdo**  
Como usuário, quero associar itens do edital à biblioteca para medir a cobertura da preparação.

Critérios:
- Item do edital pode apontar para vários conteúdos.
- Conteúdo pode atender a vários itens e concursos.
- Associação registra profundidade exigida, importância, peso e observações.
- Sugestões do sistema precisam de confirmação.
- Cobertura não é confundida com domínio ou desempenho.

**US-041 — Consultar cobertura**  
Como usuário, quero visualizar cobertura por item, disciplina e concurso.

Critérios:
- Utiliza peso oficial quando disponível.
- Sem pesos oficiais, utiliza ponderação equivalente.
- Itens pais derivam o resultado dos filhos sem dupla contagem.
- Profundidade exigida é considerada.

### EP-06 — Metas e planejamento

**US-050 — Criar metas**  
Como usuário, quero definir metas de tempo, conteúdo, atividade e desempenho.

Critérios:
- Metas podem ser diárias, semanais ou de prazo maior.
- Metas podem se relacionar a concursos, disciplinas e conteúdos.
- Metas podem ter sub metas e histórico.
- Meta não é confundida com atividade ou sessão.

**US-051 — Gerar proposta de planejamento semanal**  
Como usuário, quero receber uma proposta de plano baseada em disponibilidade, prioridades e progresso.

Critérios:
- Respeita disponibilidade máxima e reserva configurada.
- Considera prioridades do concurso, peso do edital, cobertura e domínio quando houver evidências.
- Ausência de avaliação não é tratada como domínio zero.
- Apresenta justificativas básicas para a distribuição.
- Não altera o plano aprovado sem aprovação do usuário.

**US-052 — Aprovar e versionar plano**  
Como usuário, quero revisar e aprovar o planejamento para manter controle sobre minha rotina.

Critérios:
- Plano mantém proposta original, alterações e versão aprovada.
- Alterações posteriores criam nova versão ou registro equivalente.
- Histórico não é alterado retroativamente.

### EP-07 — Atividades e calendário

**US-060 — Gerenciar atividades**  
Como usuário, quero criar e acompanhar atividades de estudo.

Critérios:
- Atividade é independente do bloco de horário e da sessão.
- Suporta estados pendente, planejada, em andamento, concluída, parcial, adiada e cancelada.
- Permite prioridade e prazo.
- Conclusão não significa domínio automático.

**US-061 — Organizar blocos no calendário**  
Como usuário, quero distribuir atividades em blocos de tempo.

Critérios:
- Uma atividade pode ter vários blocos.
- Bloco planejado não contabiliza tempo efetivamente estudado.
- Reorganização preserva progresso parcial.
- Descanso não recebe compensação automática.

### EP-08 — Sessões de estudo

**US-070 — Executar sessão**  
Como usuário, quero iniciar, pausar, retomar e finalizar uma sessão.

Critérios:
- Tempo efetivo considera apenas intervalos ativos.
- Horário do servidor é referência.
- Encerrar navegador não contabiliza tempo automaticamente.
- Evita duas sessões ativas concorrentes indevidas.
- Sessão pode estar vinculada a atividade e conteúdos.

**US-071 — Recuperar sessão interrompida**  
Como usuário, quero recuperar uma sessão após fechamento inesperado.

Critérios:
- Intervalos ativos confirmados são preservados.
- Período sem atividade não é contado automaticamente.
- Usuário pode corrigir dados quando permitido, com histórico.

### EP-09 — Evidências e avaliações básicas

**US-080 — Registrar autoavaliação**  
Como usuário, quero registrar minha percepção de aprendizagem após estudar.

Critérios:
- Escala de compreensão é registrada.
- Evidência é vinculada a conteúdo e sessão quando aplicável.
- Histórico é preservado.
- Autoavaliação não é tratada como verdade absoluta.

**US-081 — Registrar resultado agregado de questões**  
Como usuário, quero registrar quantidade de questões, acertos e erros por conteúdo.

Critérios:
- Valida quantidade e consistência dos valores.
- Registra data, conteúdo, origem e observações.
- Resultados alimentam análise, sem determinar domínio isoladamente.

### EP-10 — Revisões básicas

**US-090 — Agendar e concluir revisão**  
Como usuário, quero receber sugestões de revisão e registrar sua realização.

Critérios:
- Revisões podem ser vinculadas a conteúdos.
- Data sugerida pode ser ajustada.
- Resultado da revisão gera evidência.
- Revisões pendentes não podem sobrecarregar automaticamente o planejamento.

### EP-11 — Dashboard essencial

**US-100 — Consultar resumo de estudos**  
Como usuário, quero visualizar minha execução e evolução.

Critérios:
- Exibe tempo planejado e realizado.
- Exibe atividades pendentes e concluídas.
- Exibe cobertura de edital separada do domínio.
- Permite filtrar por período e concurso principal.

### EP-12 — Segurança e proteção de dados

**US-110 — Proteger acesso e propriedade dos dados**  
Como usuário, quero que meus dados sejam acessíveis somente mediante autenticação e respeitem minha propriedade.

Critérios:
- Senhas são armazenadas com hash apropriado.
- Operações verificam propriedade dos registros.
- Segredos não ficam no repositório.
- Erros não expõem dados sensíveis.

**US-111 — Exportar e proteger dados**  
Como usuário, quero exportar e recuperar meus dados.

Critérios:
- Existe exportação básica documentada.
- Backup automatizado é executável e monitorável.
- Restauração exige confirmação e proteção contra sobrescrita acidental.
- Arquivos e metadados são tratados de forma consistente.

## 5. Ordem recomendada de implementação

A ordem é por dependência e entrega de valor, não por simples ordem numérica:

1. EP-01 Fundação técnica.
2. EP-12 Segurança mínima e propriedade dos dados, evoluindo junto à fundação.
3. EP-02 Identidade e configuração mínima.
4. EP-03 Biblioteca de conhecimento.
5. EP-04 Concursos e editais.
6. EP-05 Mapeamento do edital.
7. EP-06 Metas e planejamento.
8. EP-07 Atividades e calendário.
9. EP-08 Sessões de estudo.
10. EP-09 Evidências e avaliações.
11. EP-10 Revisões básicas.
12. EP-11 Dashboard essencial.
13. Completar backup, exportação e endurecimento de segurança antes da versão utilizável.

## 6. Primeira entrega vertical

A primeira entrega técnica será a fundação executável:

- Backend Spring Boot inicializado.
- PostgreSQL via Docker Compose.
- Flyway configurado.
- Testes unitários e de integração iniciais.
- Endpoint de saúde.
- Configuração segura por ambiente.
- CI básico para build e testes.

Não incluir ainda regras de biblioteca, concursos ou planejamento nessa entrega.

## 7. Definição de pronto (Definition of Done)

Uma história só estará concluída quando:

1. Critérios de aceitação forem atendidos.
2. Regras de domínio estiverem cobertas por testes apropriados.
3. Testes relevantes forem executados e resultados informados.
4. Migrações forem versionadas quando houver alteração no banco.
5. API estiver documentada quando houver contrato externo.
6. Não houver segredos ou dados locais versionados.
7. Documentação for atualizada quando necessário.
8. Mudanças respeitarem os limites modulares.
9. Não houver alteração silenciosa de decisões de produto.
10. Pull request apresentar resumo, testes e impactos.

## 8. Itens explicitamente fora do primeiro incremento

- Banco completo de questões e importadores.
- Simulados avançados.
- Flashcards.
- Leitor PDF integrado.
- IA.
- Planejamento preditivo/adaptativo avançado.
- Integrações externas.
- PWA/offline.
- Microsserviços e mensageria distribuída.

Esses itens permanecem no roadmap posterior e não devem entrar na primeira entrega por conveniência técnica.

## 9. Riscos e decisões a fechar durante a implementação

- Validar versões exatas do Java, Spring Boot, PostgreSQL e ferramentas.
- Fechar modelo físico de identidade, conteúdo e associação.
- Definir política de sessão e recuperação do cronômetro.
- Definir snapshots de edital e plano aprovado.
- Definir autenticação e recuperação de senha.
- Definir estratégia de backup e armazenamento de arquivos.
- Refinar pesos e fórmulas do planejador com testes e exemplos reais.

Toda decisão que alterar arquitetura ou comportamento de produto deve ser registrada em ADR ou documentação de requisitos.
