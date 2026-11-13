#!/usr/bin/env bash
# DB + yüklenen görsel yedeği; cron ile günlük çalıştırın (bkz. SUNUCU.md).
# Kullanım: BACKUP_DIR=/var/backups/navigastro ./backup.sh
# Yedekler aynı sunucuda durur: BACKUP_DIR'i başka diske/makineye de kopyalayın.
set -euo pipefail
source "$(dirname "$0")/lib-db.sh"

KEEP_DAYS="${KEEP_DAYS:-14}"
mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y-%m-%d-%H%M)"
DB_FILE="$BACKUP_DIR/db-$STAMP.sql.gz"
UPLOADS_FILE="$BACKUP_DIR/uploads-$STAMP.tar.gz"

echo "==> Veritabanı yedekleniyor"
# --clean --if-exists: geri yüklenirken mevcut nesnelerin üzerine yazılır
dbexec pg_dump -U "$DB_USERNAME" --clean --if-exists --no-owner "$DB_NAME" | gzip > "$DB_FILE"
gzip -t "$DB_FILE"
[ "$(gzip -dc "$DB_FILE" | grep -c 'CREATE TABLE')" -gt 0 ] || { echo "HATA: yedekte tablo yok, silindi" >&2; rm -f "$DB_FILE"; exit 1; }

echo "==> Yüklenen görseller yedekleniyor"
docker run --rm -v "$UPLOADS_VOLUME":/data:ro -v "$(dockerpath "$BACKUP_DIR")":/backup alpine \
  tar czf "/backup/uploads-$STAMP.tar.gz" -C /data .
tar tzf "$UPLOADS_FILE" >/dev/null

echo "==> ${KEEP_DAYS} günden eski yedekler siliniyor"
find "$BACKUP_DIR" -maxdepth 1 -type f \( -name 'db-*.sql.gz' -o -name 'uploads-*.tar.gz' \) -mtime "+$KEEP_DAYS" -delete

echo "==> Tamam: $DB_FILE"
ls -lh "$DB_FILE" "$UPLOADS_FILE"
