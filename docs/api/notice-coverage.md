# Cobertura de edital — API MVP

- `GET /api/notice-versions/{versionId}/coverage` — cobertura de mapeamento confirmada por versão.
- `GET /api/contests/{contestId}/coverage` — cobertura da última versão publicada de cada edital do concurso.

A resposta apresenta folhas totais/mapeadas, pesos total e coberto, percentual, método de ponderação e detalhamento por item. Somente mapeamentos CONFIRMED contam como cobertura; SUGGESTED e REJECTED aparecem nos contadores, mas não entram no numerador.

A ponderação considera somente itens folha para evitar dupla contagem de pais e filhos. Se todas as folhas não tiverem peso oficial, cada folha recebe peso 1 (ponderação equivalente). Se houver pesos oficiais em parte das folhas, os pesos informados são usados e folhas sem peso recebem peso unitário. Pesos de itens pais são ignorados quando existem descendentes.

Este indicador mede cobertura do mapeamento edital-conteúdo, não estudo realizado, domínio ou desempenho. Profundidade exigida é exibida no endpoint de mapeamentos e não é tratada como evidência de domínio.
