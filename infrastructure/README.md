# Infrastructure

Infraestrutura de desenvolvimento local e automação.

## PostgreSQL 18

O serviço de banco está definido em `compose.yaml`.

Na raiz do repositório:

```bash
docker compose -f infrastructure/compose.yaml up -d postgres
docker compose -f infrastructure/compose.yaml ps
docker compose -f infrastructure/compose.yaml logs -f postgres
```

Configuração padrão exclusivamente para desenvolvimento local:

- Database: `aprovatrack`
- Usuário: `aprovatrack`
- Senha: `aprovatrack_dev`
- Porta: `5432`

Os valores podem ser substituídos por variáveis de ambiente: `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` e `POSTGRES_PORT`.

Não reutilize as credenciais padrão em ambientes compartilhados ou de produção. Não versione arquivos `.env` nem segredos.

Para parar o serviço sem apagar os dados:

```bash
docker compose -f infrastructure/compose.yaml down
```

Para apagar também o volume local (operação destrutiva):

```bash
docker compose -f infrastructure/compose.yaml down -v
```

## CI

O workflow `.github/workflows/backend-ci.yml` executa build e testes do backend com Java 25 e PostgreSQL 18 em pushes e pull requests que alterem o backend ou o próprio workflow.
