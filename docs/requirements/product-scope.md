# Escopo do Produto e Baseline do MVP

## Visão

AprovaTrack é um sistema pessoal para organizar estudos para concursos, com foco estratégico em carreiras de TI. Seu objetivo central é transformar editais e objetivos em planos executáveis, acompanhar a execução e utilizar resultados para melhorar o planejamento seguinte.

## Princípios de produto

- O sistema sugere; o usuário mantém controle e aprova mudanças relevantes.
- O usuário pode começar por uma base geral de TI ou por um concurso específico.
- Múltiplos concursos podem coexistir, com um concurso principal.
- Conteúdos e histórico de aprendizagem são reutilizáveis entre concursos.
- A biblioteca de conhecimento existe independentemente dos editais.
- Cobertura, domínio, desempenho, execução, progresso de materiais e tempo são indicadores distintos.
- Ausência de evidência não deve ser interpretada como domínio ou desconhecimento.
- O sistema preserva histórico e versões importantes.

## Escopo do MVP

1. Configuração inicial, preferências e disponibilidade.
2. Objetivos profissionais e trilhas básicas.
3. Biblioteca de disciplinas e conteúdos hierárquicos.
4. Profundidades de aprendizagem e objetivos de aprendizagem básicos.
5. Cadastro manual de concursos e editais.
6. Mapeamento de itens do edital para conteúdos da biblioteca.
7. Metas e planejamento semanal com sugestões revisáveis.
8. Atividades, calendário e blocos de planejamento.
9. Sessões de estudo, cronômetro, recuperação e autoavaliação.
10. Registro manual agregado de resultados de questões.
11. Revisões básicas.
12. Dashboard essencial, cobertura do edital, progresso e tempo.
13. Autenticação, histórico, backup e exportação básica.

## Fora do MVP

### Versão 1.1
- Gestão avançada de arquivos e materiais.
- Leitor PDF integrado e rastreamento automático de posição.
- Banco de questões completo e importação.
- Simulados completos.
- Flashcards e relatórios avançados.
- Exportações avançadas.

### Versão 2.0
- Geração assistida por IA.
- Planejamento adaptativo avançado e previsões.
- PWA/offline.
- Integrações externas e monitoramento automático de concursos.

## Conceitos que devem permanecer separados

- Concurso: objetivo de preparação.
- Edital: versão publicada dos requisitos do concurso.
- Item de edital: conteúdo exigido no contexto daquele edital.
- Conteúdo: unidade reutilizável da biblioteca.
- Atividade: trabalho a realizar.
- Bloco de planejamento: horário reservado.
- Sessão: execução real.
- Progresso do material: avanço em livro, aula ou arquivo.
- Cobertura: quanto dos requisitos do edital foi estudado no nível exigido.
- Domínio: estimativa de aprendizagem baseada em evidências.
- Desempenho: resultados observados em questões e avaliações.
- Meta: resultado desejado em um período.

## Regras de controle

- Mudanças em planos aprovados devem ser versionadas.
- Replanejamentos devem preservar atividades concluídas e progresso parcial.
- O sistema não deve alterar silenciosamente um plano aprovado.
- A conclusão de uma atividade não equivale automaticamente ao domínio do conteúdo.
- Itens de edital sem peso oficial podem usar ponderação equivalente, conforme regra definida no produto.
- O escopo não deve crescer sem avaliação do impacto no MVP.

## Estado

Este documento consolida decisões de produto já discutidas. A especificação detalhada e a rastreabilidade formal dos requisitos serão refinadas no backlog antes da implementação.
