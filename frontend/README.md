# Frontend AprovaTrack

Aplicação web em Vue 3 + TypeScript + Vite. O frontend consome a API REST; regras de negócio e autorização permanecem no backend.

## Requisitos
- Node.js 22+
- Backend Spring Boot em execução e PostgreSQL disponível.

## Configuração
Copie `.env.example` para `.env.local` quando necessário. Por padrão, o cliente usa a mesma origem; configure `VITE_API_BASE_URL` apenas quando frontend e API estiverem em origens diferentes. Nesse caso, CORS e cookies também precisam estar configurados no backend.

## Desenvolvimento
```bash
npm install
npm run dev
```

## Verificação
```bash
npm run build
```

A autenticação usa sessão HTTP, credenciais incluídas nas requisições e token CSRF obtido em `/api/auth/csrf`. A tela inicial apresenta os indicadores reais de `GET /api/dashboard/overview`; telas de planejamento, biblioteca e execução serão adicionadas por jornadas verticais.
