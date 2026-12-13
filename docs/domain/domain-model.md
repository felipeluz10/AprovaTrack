# Modelo de Domínio — Visão Consolidada

Este documento apresenta os principais conceitos e invariantes. Não é um esquema físico de banco de dados.

## Contextos

### Identidade e preferências
Usuário, preferências, disponibilidade e exceções de agenda.

### Objetivos profissionais e trilhas
Objetivos profissionais, trilhas de aprendizagem, itens de trilha e pré-requisitos.

### Biblioteca de conhecimento
Categorias, disciplinas, conteúdos, relações hierárquicas, níveis de profundidade e objetivos de aprendizagem.

### Materiais e anotações
Materiais, unidades de material, associações com conteúdos, progresso, notas e associações de notas.

### Concursos e editais
Concurso, prioridade estratégica, situação administrativa, edital, versões, itens, mapeamentos para conteúdos, etapas, resultados e retrospectiva.

### Metas e planejamento
Metas, relações e dependências, progresso, planos, versões de plano, atividades, critérios de conclusão e blocos de planejamento.

### Execução e aprendizagem
Sessões, intervalos ativos, conteúdos estudados, progresso de materiais, evidências, avaliações e histórico de domínio.

### Avaliações
Questões, opções, associações com conteúdos, tentativas, listas, simulados e resultados.

### Revisões
Revisões, tentativas, flashcards, baralhos e tentativas de flashcards.

### Monitoramento
Notificações, preferências de dashboard, auditoria e backups.

## Invariantes fundamentais

1. A hierarquia de conteúdos não pode conter ciclos.
2. Dependências entre metas e atividades não podem conter ciclos.
3. Conteúdos podem ser reutilizados em várias disciplinas, trilhas e editais.
4. Histórico global de aprendizagem é reutilizável, mas requisitos de profundidade são contextuais.
5. Cobertura de edital e domínio são medidas diferentes.
6. Progresso de material e conclusão de atividade não provam domínio.
7. Ausência de avaliação é estado próprio, não domínio zero.
8. Sessões devem contabilizar tempo ativo uma única vez.
9. Planos e editais versionados preservam o estado histórico.
10. Associações entre registros devem respeitar a propriedade do usuário.
11. Concurso principal, prioridade estratégica e situação administrativa são dimensões distintas.
12. Atividade, bloco de planejamento e sessão são conceitos distintos.

## Cuidados para o modelo físico

- Evitar relações polimórficas sem integridade referencial.
- Distinguir identidade estável de item de edital e snapshots por versão.
- Associar requisitos de profundidade e peso ao contexto do edital, não globalmente ao conteúdo.
- Snapshot de plano aprovado deve preservar atributos planejados mesmo que a atividade seja editada depois.
- Tempo efetivo da sessão deve ter uma única fonte de verdade.
- Definir explicitamente domínio global e domínio por nível de profundidade.
