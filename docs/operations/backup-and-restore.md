# Backup, exportação e restauração do AprovaTrack

## Escopo

O backup/exportação P0 usa o formato custom nativo do PostgreSQL (pg_dump -Fc), preservando tabelas, dados, índices e objetos do banco. É uma exportação integral da instalação, não um arquivo portátil por usuário. PDFs e arquivos externos referenciados por URL não são copiados.

## Backup manual

Pré-requisitos: Docker Engine, plugin Docker Compose e serviço PostgreSQL em execução.

Na raiz do repositório:

    cp .env.example .env
    docker compose -f infrastructure/compose.yaml up -d postgres
    bash infrastructure/backup.sh

O script cria backups/aprovatrack-<UTC timestamp>.dump, valida com pg_restore --list, gera checksum SHA-256, restringe permissões, mantém 14 dias por padrão e registra execução em backups/backup.log.

Ajustes: BACKUP_DIR, BACKUP_LOG, RETENTION_DAYS, COMPOSE_FILE e ENV_FILE. O diretório deve ficar fora do Git e em disco protegido. Para cópia externa, configure age e rclone conforme a seção de proteção e cópia remota.

## Agendamento diário (Linux)

Configure o cron do usuário que pode executar Docker:

    15 2 * * * cd /caminho/absoluto/AprovaTrack && bash infrastructure/backup.sh

O log fica em backups/backup.log. Monitore a última linha de sucesso e alertas de falha do cron/host. Cron depende de o host estar ligado; em produção, prefira agendador monitorado e armazenamento remoto protegido.

## Restaurar

A restauração substitui objetos existentes no banco e é destrutiva. Faça primeiro um backup do estado atual e pare a aplicação para impedir gravações concorrentes.

    ./infrastructure/backup.sh
    bash infrastructure/restore.sh backups/aprovatrack-AAAAMMDDTHHMMSSZ.dump

O script verifica checksum quando disponível, valida o formato e exige digitação explícita de RESTAURAR-aprovatrack (ou o nome definido em POSTGRES_DB). Depois, reinicie a aplicação e valide login, biblioteca, concursos e planejamento.

## Proteção criptográfica e cópia remota

O script suporta criptografia no cliente com age e cópia para um destino configurado no rclone. Instale ambos no host e configure no .env (ou no ambiente do agendador):

    BACKUP_AGE_RECIPIENT=age1...
    BACKUP_REMOTE=remote:aprovatrack/backups

BACKUP_AGE_RECIPIENT é a chave pública age; o arquivo local publicado passa a ser .dump.age e o dump sem criptografia é removido após a criptografia. Se BACKUP_REMOTE estiver definido sem destinatário age, o script aborta para não enviar dados em claro. Configure previamente o remote do rclone com credenciais de menor privilégio. O arquivo criptografado e seu checksum SHA-256 são enviados separadamente.

Para restaurar, disponibilize a chave privada correspondente em arquivo protegido, defina AGE_IDENTITY_FILE=/caminho/seguro/identity.txt e execute bash infrastructure/restore.sh backups/arquivo.dump.age. Proteja a chave privada fora do repositório e mantenha cópia de recuperação independente. A criptografia do backup não substitui controle de acesso, retenção, monitoramento nem testes de restauração.

## Política operacional mínima

- Executar backup diário e antes de migrações/atualizações relevantes.
- Manter retenção local de 14 dias como padrão.
- Copiar backups para local independente, criptografado e com acesso restrito.
- Não versionar backups, checksums, logs ou .env.
- Testar restauração periodicamente em banco isolado; backup sem teste de restauração não comprova recuperabilidade.
- Não usar credenciais padrão de desenvolvimento em ambientes compartilhados ou de produção.
