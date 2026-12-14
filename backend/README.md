# Backend — AprovaTrack

API REST em Java 25 e Spring Boot 4.2.0, organizada como monólito modular.

## Executar
Na raiz do repositório, configure as variáveis de ambiente conforme `.env.example`, inicie o PostgreSQL com `docker compose -f infrastructure/compose.yaml up -d` e execute `./mvnw -f backend/pom.xml spring-boot:run`.

## Saúde e observabilidade
O endpoint público `GET /actuator/health` informa o estado da aplicação e suas dependências. Os endpoints Actuator expostos são limitados a `health` e `info`.

## Testes
Execute `./mvnw -f backend/pom.xml verify`. Os testes de integração usam PostgreSQL 18 via Testcontainers.

## Identidade
A autenticação usa sessão HTTP, proteção CSRF e senha armazenada com PasswordEncoder. O primeiro usuário é criado pelo endpoint de bootstrap protegido por token.

## Biblioteca
- Categorias e disciplinas com CRUD, arquivamento e associação N:N.
- Conteúdos de aprendizagem reutilizáveis, independentes de disciplina e edital.
- Conteúdos podem se associar a várias disciplinas e ter múltiplos pais/filhos, sem ciclos.
- Associações e hierarquia preservam o conteúdo; arquivar é diferente de excluir.
