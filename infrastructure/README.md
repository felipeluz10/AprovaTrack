# Infrastructure

Infraestrutura de desenvolvimento local e automação.

## PostgreSQL 18

O serviço de banco está definido em `compose.yaml`.

Na raiz do repositório, copie as configurações de exemplo e inicie o serviço:

```bash
cp .env.example .env
docker compose -f infrastructure/compose.yaml up -d postgres
docker compose -f infrastructure/compose.yaml ps
docker compose -f infrastructure/compose.yaml logs -f postgres
```

Configuração padrão exclusivamente para desenvolvimento local:

- Database: `aprovatrack`
- Usuário: `aprovatrack`
- Senha: `aprovatrack_dev`
- Porta: `5432`

Os valores podem ser substituídos em `.env` por `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` e `POSTGRES_PORT`. O arquivo `.env` está ignorado pelo Git.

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

O workflow `.github/workflows/backend-ci.yml` executa build e testes do backend com Java 25 e PostgreSQL 18 em pushes e pull requests que alterem o backend ou o próprio workflow. Os testes de integração usam Testcontainers e não dependem de um serviço PostgreSQL compartilhado no runner.

## Backup e restauração

Backup manual, validado e com retenção padrão de 14 dias:

```bash
bash infrastructure/backup.sh
```

Restauração destrutiva com confirmação explícita:

```bash
bash infrastructure/restore.sh backups/aprovatrack-AAAAMMDDTHHMMSSZ.dump
```

Consulte [backup, exportação e restauração](../docs/operations/backup-and-restore.md) para agendamento diário, retenção, checksum e cuidados operacionais. Os arquivos locais em `backups/` são ignorados pelo Git.
