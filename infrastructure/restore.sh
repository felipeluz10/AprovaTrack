#!/usr/bin/env bash
set -Eeuo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="${COMPOSE_FILE:-$ROOT_DIR/infrastructure/compose.yaml}"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"
if [[ -f "$ENV_FILE" ]]; then set -a; source "$ENV_FILE"; set +a; fi
: "${POSTGRES_DB:=aprovatrack}"; : "${POSTGRES_USER:=aprovatrack}"
BACKUP_FILE="${1:-}"
[[ -n "$BACKUP_FILE" && -f "$BACKUP_FILE" ]] || { echo "Uso: $0 <arquivo.dump>" >&2; exit 2; }
[[ -s "$BACKUP_FILE" ]] || { echo "Arquivo vazio." >&2; exit 2; }
command -v docker >/dev/null 2>&1 || { echo "docker não encontrado." >&2; exit 1; }
docker compose version >/dev/null 2>&1 || { echo "Docker Compose plugin não encontrado." >&2; exit 1; }
if [[ -f "$BACKUP_FILE.sha256" ]]; then (cd "$(dirname "$BACKUP_FILE")" && sha256sum --check "$(basename "$BACKUP_FILE").sha256") || { echo "Checksum inválido." >&2; exit 1; }; else echo "AVISO: checksum não encontrado." >&2; fi
RESTORE_INPUT="$BACKUP_FILE"
DECRYPTED=""
if [[ "$BACKUP_FILE" == *.age ]]; then
  command -v age >/dev/null 2>&1 || { echo "age não encontrado para descriptografar o backup." >&2; exit 1; }
  [[ -n "${AGE_IDENTITY_FILE:-}" && -f "$AGE_IDENTITY_FILE" ]] || { echo "Defina AGE_IDENTITY_FILE com a chave privada age." >&2; exit 1; }
  DECRYPTED="$(mktemp "${TMPDIR:-/tmp}/aprovatrack-restore.XXXXXX.dump")"
  chmod 600 "$DECRYPTED"
  trap 'rm -f "$DECRYPTED"' EXIT
  age -d -i "$AGE_IDENTITY_FILE" -o "$DECRYPTED" "$BACKUP_FILE" || { echo "Não foi possível descriptografar o backup." >&2; exit 1; }
  RESTORE_INPUT="$DECRYPTED"
fi
docker compose -f "$COMPOSE_FILE" exec -T postgres pg_restore --list < "$RESTORE_INPUT" >/dev/null || { echo "Backup PostgreSQL inválido." >&2; exit 1; }
echo "ATENÇÃO: a restauração substitui objetos do banco '$POSTGRES_DB'."
read -r -p "Para confirmar, digite RESTAURAR-$POSTGRES_DB: " CONFIRM
[[ "$CONFIRM" == "RESTAURAR-$POSTGRES_DB" ]] || { echo "Restauração cancelada."; exit 1; }
docker compose -f "$COMPOSE_FILE" exec -T postgres pg_restore --clean --if-exists --no-owner --no-acl -U "$POSTGRES_USER" -d "$POSTGRES_DB" < "$RESTORE_INPUT"
echo "Restauração concluída. Verifique a aplicação antes de voltar a utilizá-la."
