#!/usr/bin/env bash
# backup.sh, restore.sh ve verify-backup.sh'in ortak ayarları (source ile yüklenir).
# Varsayılan: prod. Dev'de denemek için: COMPOSE_FILE=docker-compose.yml DB_USERNAME=postgres DB_NAME=navigastro UPLOADS_VOLUME=navigastro_uploads
cd "$(dirname "${BASH_SOURCE[0]}")"
export MSYS_NO_PATHCONV=1   # Windows Git Bash: konteyner içi yolları (/backup) dönüştürmesin

COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
ENV_FILE="${ENV_FILE:-.env.prod}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/navigastro}"
UPLOADS_VOLUME="${UPLOADS_VOLUME:-navigastro-prod_uploads}"

COMPOSE=(docker compose -f "$COMPOSE_FILE")
[ -f "$ENV_FILE" ] && COMPOSE+=(--env-file "$ENV_FILE")

if [ -z "${DB_USERNAME:-}" ]; then
  [ -f "$ENV_FILE" ] || { echo "HATA: $ENV_FILE yok (ya da DB_USERNAME verin)" >&2; exit 1; }
  DB_USERNAME="$(grep -E '^DB_USERNAME=' "$ENV_FILE" | cut -d= -f2)"
fi
if [ -z "${DB_NAME:-}" ]; then
  DB_NAME="$( { grep -E '^DB_NAME=' "$ENV_FILE" 2>/dev/null || true; } | cut -d= -f2)"
  DB_NAME="${DB_NAME:-navigastro}"
fi

# psql/pg_dump'ı veritabanı konteynerinde çalıştırır
dbexec() { "${COMPOSE[@]}" exec -T db "$@"; }

# Docker'a verilecek klasör yolu (Windows Git Bash'te C:/... biçimine çevrilir)
dockerpath() { if pwd -W >/dev/null 2>&1; then (cd "$1" && pwd -W); else (cd "$1" && pwd); fi; }
