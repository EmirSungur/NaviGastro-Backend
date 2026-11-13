#!/usr/bin/env bash
# Yedeğin gerçekten geri yüklenebildiğini kanıtlar: en yeni yedeği geçici bir veritabanına yükler, tablo satır sayılarını
# canlı veritabanıyla karşılaştırır, geçici veritabanını siler. Canlı veriye dokunmaz. Haftalık cron'a koymanız önerilir.
#   BACKUP_DIR=/var/backups/navigastro ./verify-backup.sh
set -euo pipefail
source "$(dirname "$0")/lib-db.sh"

SCRATCH="${DB_NAME}_verify"
LATEST="$(ls -t "$BACKUP_DIR"/db-*.sql.gz 2>/dev/null | head -1 || true)"
[ -n "$LATEST" ] || { echo "HATA: $BACKUP_DIR içinde yedek yok" >&2; exit 1; }
echo "==> Doğrulanan yedek: $LATEST"

./restore.sh "$LATEST" --db "$SCRATCH" --yes

counts() {
  local db="$1" tables
  tables="$(dbexec psql -U "$DB_USERNAME" -At "$db" -c "select tablename from pg_tables where schemaname='public' order by 1")"
  for t in $tables; do echo "$t $(dbexec psql -U "$DB_USERNAME" -At "$db" -c "select count(*) from \"$t\"")"; done
}

echo "==> Tablo satır sayıları karşılaştırılıyor"
LIVE_COUNTS="$(counts "$DB_NAME")"
BACKUP_COUNTS="$(counts "$SCRATCH")"
dbexec psql -U "$DB_USERNAME" -q postgres -c "DROP DATABASE IF EXISTS \"$SCRATCH\";"

[ -n "$BACKUP_COUNTS" ] || { echo "HATA: yedekten hiç tablo yüklenemedi" >&2; exit 1; }
if [ "$LIVE_COUNTS" = "$BACKUP_COUNTS" ]; then
  echo "TAMAM: yedek geri yüklendi, $(echo "$BACKUP_COUNTS" | wc -l) tablonun tüm satır sayıları canlı veriyle aynı."
else
  echo "UYARI: yedek yüklendi ama bazı sayılar canlıdan farklı (yedekten sonra yazılan veri olabilir):"
  diff <(echo "$LIVE_COUNTS") <(echo "$BACKUP_COUNTS") || true
fi
