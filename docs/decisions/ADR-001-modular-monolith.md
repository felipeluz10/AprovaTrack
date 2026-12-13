# ADR-001 — Adotar monólito modular

- **Status:** Aceita
- **Contexto:** AprovaTrack é um produto novo, inicialmente de uso individual, com domínio rico em relações e transações entre planejamento, atividades, conteúdos, sessões e aprendizagem.
- **Decisão:** Construir uma única aplicação implantável, organizada em módulos de negócio com limites explícitos e camadas internas.
- **Alternativas consideradas:** microsserviços desde o início; aplicação monolítica sem limites modulares.
- **Motivação:** Reduzir complexidade operacional e de transações distribuídas sem abrir mão de separação interna e testabilidade.
- **Consequências positivas:** implantação simples, transações locais, menor custo operacional e evolução incremental.
- **Consequências negativas:** exige disciplina para evitar acoplamento entre módulos; escala e implantação são compartilhadas inicialmente.
- **Revisão:** Reavaliar somente quando houver necessidade concreta de escala independente, implantação independente ou isolamento operacional.
