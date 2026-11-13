#!/usr/bin/env bash
# Yedekten geri yükler.
#   ./restore.sh db-YYYY-MM-DD-HHMM.sql.gz [uploads-YYYY-MM-DD-HHMM.tar.gz] [--yes] [--db HEDEF_VERITABANI]
# Varsayılan hedef canlı veritabanıdır: mevcut veriyi SİLER, önce onay ister (--yes ile atlanır), backend/frontend durdurulur.
# --db ile başka bir veritabanına yüklenir (deneme için): canlı veriye ve servislere dokunulmaz.
set -euo pipefail
source "$(dirname "$0")/lib-db.sh"

DB_FILE=""; UPLOADS_FILE=""; YES=0; TARGET="$DB_NAME"
while [ $# -gt 0 ]; do
  case "$1" in
    --yes) YES=1 ;;
    --db) TARGET="${2:?--db için veritabanı adı gerekli}"; shift ;;
    *.sql.gz) DB_FILE="$1" ;;
    *.tar.gz) UPLOADS_FILE="$1" ;;
    *) echo "Bilinmeyen argüman: $1" >&2; exit 1 ;;
  esac
  shift
done
[ -n "$DB_FILE" ] || { echo "Kullanım: ./restore.sh db-....sql.gz [uploads-....tar.gz] [--yes] [--db HEDEF]" >&2; exit 1; }
[ -f "$DB_FILE" ] || { echo "HATA: $DB_FILE yok" >&2; exit 1; }
gzip -t "$DB_FILE"

LIVE=0; [ "$TARGET" = "$DB_NAME" ] && LIVE=1
if [ "$LIVE" = 1 ] && [ "$YES" != 1 ]; then
  echo "DİKKAT: '$TARGET' veritabanındaki TÜM veri silinip yedekle değiştirilecek."
  read -r -p "Devam etmek için 'evet' yazın: " answer
  [ "$answer" = "evet" ] || { echo "İptal edildi."; exit 1; }
fi

if [ "$LIVE" = 1 ]; then
  echo "==> backend/frontend durduruluyor"
  "${COMPOSE[@]}" stop backend frontend
  echo "==> veritabanı temizleniyor"
  dbexec psql -U "$DB_USERNAME" -v ON_ERROR_STOP=1 -q "$TARGET" -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
else
  echo "==> '$TARGET' veritabanı yeniden oluşturuluyor"
  dbexec psql -U "$DB_USERNAME" -v ON_ERROR_STOP=1 -q postgres -c "DROP DATABASE IF EXISTS \"$TARGET\";" -c "CREATE DATABASE \"$TARGET\";"
fi

echo "==> veri yükleniyor"
gzip -dc "$DB_FILE" | dbexec psql -U "$DB_USERNAME" -v ON_ERROR_STOP=1 -q "$TARGET" >/dev/null

if [ -n "$UPLOADS_FILE" ] && [ "$LIVE" = 1 ]; then
  [ -f "$UPLOADS_FILE" ] || { echo "HATA: $UPLOADS_FILE yok" >&2; exit 1; }
  echo "==> görseller geri yükleniyor"
  docker run --rm -v "$UPLOADS_VOLUME":/data -v "$(dockerpath "$(dirname "$UPLOADS_FILE")")":/backup alpine \
    sh -c "find /data -mindepth 1 -delete && tar xzf /backup/$(basename "$UPLOADS_FILE") -C /data"
fi

if [ "$LIVE" = 1 ]; then
  echo "==> servisler başlatılıyor"
  "${COMPOSE[@]}" up -d
fi
echo "==> Tamam: '$TARGET' yedekten yüklendi"
