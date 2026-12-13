# Documentação do AprovaTrack

## Índice

### Produto e requisitos
- [Escopo do produto e baseline do MVP](requirements/product-scope.md)
- [Backlog priorizado do MVP](requirements/mvp-backlog.md)

### Arquitetura e domínio
- [Arquitetura de software](architecture/architecture.md)
- [Modelo de domínio](domain/domain-model.md)

### Decisões arquiteturais
- [ADR-001 — Monólito modular](decisions/ADR-001-modular-monolith.md)
- [ADR-002 — Stack tecnológica](decisions/ADR-002-technology-stack.md)
- [ADR-003 — Autenticação e bootstrap inicial](decisions/ADR-003-authentication.md)

### Implementação
- Biblioteca: categorias e disciplinas, com associação N:N e isolamento por usuário.

### Desenvolvimento
- [Backend — execução e testes](../backend/README.md)
- [Infraestrutura local e PostgreSQL](../infrastructure/README.md)
- [Workflow de CI](../.github/workflows/backend-ci.yml)

## Convenções

- Requisitos e decisões devem ter identificadores estáveis quando aplicável.
- Mudanças relevantes devem registrar motivação, impacto e data.
- Documentos são evolutivos; não presumir que uma proposta já esteja implementada.
- Em caso de divergência, registrar a inconsistência antes de alterar a baseline.
