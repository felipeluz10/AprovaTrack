#!/usr/bin/env bash
set -Eeuo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="${COMPOSE_FILE:-$ROOT_DIR/infrastructure/compose.yaml}"
BACKUP_DIR="${BACKUP_DIR:-$ROOT_DIR/backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"
LOG_FILE="${BACKUP_LOG:-$BACKUP_DIR/backup.log}"
if [[ -f "$ENV_FILE" ]]; then set -a; source "$ENV_FILE"; set +a; fi
: "${POSTGRES_DB:=aprovatrack}"
: "${POSTGRES_USER:=aprovatrack}"
mkdir -p "$BACKUP_DIR"; chmod 700 "$BACKUP_DIR"; umask 077
log() { printf '[%s] %s\n' "$(date -u +'%Y-%m-%dT%H:%M:%SZ')" "$*" | tee -a "$LOG_FILE"; }
fail() { log "ERRO: $*"; exit 1; }
command -v docker >/dev/null 2>&1 || fail "docker não encontrado."
docker compose version >/dev/null 2>&1 || fail "Docker Compose plugin não encontrado."
docker compose -f "$COMPOSE_FILE" ps --status running postgres >/dev/null || fail "serviço postgres não está em execução."
STAMP="$(date -u +'%Y%m%dT%H%M%SZ')"; FINAL="$BACKUP_DIR/aprovatrack-$STAMP.dump"; TMP="$FINAL.tmp"
trap 'rm -f "$TMP"' EXIT
log "Iniciando backup do banco $POSTGRES_DB."
docker compose -f "$COMPOSE_FILE" exec -T postgres pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom --no-owner --no-acl > "$TMP"
[[ -s "$TMP" ]] || fail "arquivo de backup vazio."
docker compose -f "$COMPOSE_FILE" exec -T postgres pg_restore --list < "$TMP" >/dev/null || fail "validação pg_restore --list falhou."
mv "$TMP" "$FINAL"; sha256sum "$FINAL" > "$FINAL.sha256"; chmod 600 "$FINAL" "$FINAL.sha256"
find "$BACKUP_DIR" -maxdepth 1 -type f -name 'aprovatrack-*.dump*' -mtime "+$RETENTION_DAYS" -delete
log "Backup concluído e validado: $FINAL"
