# Frontend AprovaTrack

Aplicação web em Vue 3 + TypeScript + Vite. O frontend consome a API REST; regras de negócio e autorização permanecem no backend.

## Requisitos
- Node.js 22+
- Backend Spring Boot em execução e PostgreSQL disponível.

## Configuração
Copie `.env.example` para `.env.local` quando necessário. No desenvolvimento, o Vite encaminha `/api` e `/actuator` para `http://localhost:8080`; não é necessário configurar CORS. Para outro ambiente, configure proxy reverso e cookies de sessão seguros na mesma origem.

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
