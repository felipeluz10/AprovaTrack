# AprovaTrack — Frontend

Aplicação web em Vue 3 + TypeScript + Vite. O frontend consome a API REST Spring Boot; autenticação, autorização e regras de negócio permanecem no backend.

## Requisitos
- Node.js 22 ou superior.
- npm.
- Backend Spring Boot e PostgreSQL em execução para fluxos integrados.

## Configuração
Copie `.env.example` para `.env.local` se precisar alterar a URL da API. No desenvolvimento, o Vite encaminha `/api` e `/actuator` para `http://localhost:8080`. Para outro ambiente, configure proxy reverso e cookies de sessão seguros na mesma origem.

## Desenvolvimento
```bash
npm install
npm run dev
```

## Verificação
```bash
npm test
npm run build
```

Os testes unitários e de componentes usam Vitest e Vue Test Utils. O build executa verificação de tipos com `vue-tsc` antes de gerar os arquivos de produção.

## Autenticação e autorização
A autenticação usa sessão HTTP, cookies enviados com `credentials: include` e token CSRF obtido em `/api/auth/csrf`. O primeiro acesso permite criar a conta inicial por `/api/auth/bootstrap/status` e `/api/auth/bootstrap`. O estado autenticado é restaurado por `/api/auth/me` após recarregar a aplicação. Respostas 401 encerram o estado autenticado e redirecionam para login; respostas 403 são tratadas como acesso proibido e direcionam à tela correspondente.

## Jornadas disponíveis
O frontend inclui painel, biblioteca, materiais, metas, concursos e editais, planejamento, execução de atividades e sessões, revisões e flashcards. A disponibilidade efetiva de cada operação depende dos endpoints e permissões do backend.
