#!/usr/bin/env bash
# Veritabanı ve yüklenen görselleri yedekler. Sunucuda cron ile günlük çalıştırın (bkz. SUNUCU.md).
#
#   BACKUP_DIR=/var/backups/navigastro ./backup.sh
#
# Yedekler BACKUP_DIR altına yazılır, KEEP_DAYS günden eski olanlar silinir (yalnızca bu betiğin ürettiği dosyalar).
# Yedekler tek başına yeterli değil: aynı sunucuda durduğu için BACKUP_DIR'i başka bir diske/makineye de kopyalayın.
set -euo pipefail

cd "$(dirname "$0")"
ENV_FILE="${ENV_FILE:-.env.prod}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/navigastro}"
KEEP_DAYS="${KEEP_DAYS:-14}"
COMPOSE=(docker compose -f docker-compose.prod.yml --env-file "$ENV_FILE")

[ -f "$ENV_FILE" ] || { echo "HATA: $ENV_FILE yok" >&2; exit 1; }
DB_USERNAME="$(grep -E '^DB_USERNAME=' "$ENV_FILE" | cut -d= -f2)"
DB_NAME="$(grep -E '^DB_NAME=' "$ENV_FILE" | cut -d= -f2 || true)"
DB_NAME="${DB_NAME:-navigastro}"

mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y-%m-%d-%H%M)"

echo "==> Veritabanı yedekleniyor"
"${COMPOSE[@]}" exec -T db pg_dump -U "$DB_USERNAME" "$DB_NAME" | gzip > "$BACKUP_DIR/db-$STAMP.sql.gz"

echo "==> Yüklenen görseller yedekleniyor"
docker run --rm -v navigastro-prod_uploads:/data:ro -v "$BACKUP_DIR":/backup alpine \
  tar czf "/backup/uploads-$STAMP.tar.gz" -C /data .

echo "==> ${KEEP_DAYS} günden eski yedekler siliniyor"
find "$BACKUP_DIR" -maxdepth 1 -type f \( -name 'db-*.sql.gz' -o -name 'uploads-*.tar.gz' \) -mtime "+$KEEP_DAYS" -delete

echo "==> Tamam: $BACKUP_DIR"
ls -lh "$BACKUP_DIR" | tail -4
