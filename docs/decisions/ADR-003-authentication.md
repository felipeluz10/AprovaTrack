# ADR-003 — Autenticação e bootstrap inicial

- **Status:** Aceita para o MVP.
- **Data:** 2026-12-13.

## Decisão

1. Spring Security com autenticação por e-mail e senha.
2. Sessão HTTP server-side; cookie HttpOnly, SameSite=Lax e Secure configurável por ambiente.
3. CSRF habilitado com token mantido na sessão. O cliente consulta GET /api/auth/csrf e envia o token no header X-CSRF-TOKEN em operações mutáveis.
4. Senhas com PasswordEncoder adaptativo do Spring Security (DelegatingPasswordEncoder; BCrypt para novas senhas).
5. A primeira conta é criada uma única vez por endpoint de bootstrap protegido por BOOTSTRAP_TOKEN, segredo fornecido somente pelo ambiente.
6. Lock transacional no banco serializa o bootstrap e índice único case-insensitive protege o e-mail.
7. Identidade é resolvida a partir da sessão autenticada. Controllers não aceitam userId/ownerId para decidir propriedade.
8. Cadastro público, recuperação de senha, MFA e papéis avançados ficam fora do primeiro corte.

## Consequências e operação

- Sem BOOTSTRAP_TOKEN, a criação inicial fica desabilitada.
- Configure segredo forte e temporário para criar a primeira conta; remova-o depois do bootstrap.
- Em produção, HTTPS e SESSION_COOKIE_SECURE=true são obrigatórios.
- A sessão fica no container da aplicação no MVP. Avaliar Spring Session JDBC/Redis apenas se houver necessidade de múltiplas instâncias.
- Antes de expor publicamente, adicionar limitação de tentativas, monitoramento, recuperação de conta e revisão de segurança.

## Referências

- [Spring Security — Password Storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)
- [Spring Boot — Spring Security](https://docs.spring.io/spring-boot/4.0/reference/web/spring-security.html)
