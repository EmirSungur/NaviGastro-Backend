#!/usr/bin/env bash
# Sunucuda bir kez çalıştırın: gece yedeği, haftalık yedek doğrulaması ve 5 dakikalık nöbetçiyi crontab'a ekler.
# Tekrar çalıştırmak güvenlidir (eski NaviGastro satırlarını silip yeniden yazar). Başka cron satırlarına dokunmaz.
#
# Kullanım:  ./install-cron.sh                # kurar
#            ./install-cron.sh --show         # yazacağı satırları gösterir, kurmaz
#            ./install-cron.sh --remove       # NaviGastro satırlarını kaldırır
# Ayarlar (isteğe bağlı, ortamdan): BACKUP_DIR, KEEP_DAYS, ALERT_WEBHOOK_URL (nöbetçi bildirimi için)
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/navigastro}"
KEEP_DAYS="${KEEP_DAYS:-14}"
MARK="# navigastro-managed"
LOG="/var/log/navigastro-cron.log"

ALERT=""
[ -n "${ALERT_WEBHOOK_URL:-}" ] && ALERT="ALERT_WEBHOOK_URL='${ALERT_WEBHOOK_URL}' "

lines=$(cat <<EOF
30 3 * * *  BACKUP_DIR=$BACKUP_DIR KEEP_DAYS=$KEEP_DAYS $DIR/backup.sh >> $LOG 2>&1 $MARK
0 4 * * 0   BACKUP_DIR=$BACKUP_DIR $DIR/verify-backup.sh >> $LOG 2>&1 $MARK
*/5 * * * * ${ALERT}BACKUP_DIR=$BACKUP_DIR $DIR/watchdog.sh >> $LOG 2>&1 $MARK
EOF
)

if [ "${1:-}" = "--show" ]; then echo "$lines"; exit 0; fi

current="$(crontab -l 2>/dev/null | grep -v "$MARK" || true)"
if [ "${1:-}" = "--remove" ]; then
  printf '%s\n' "$current" | crontab -
  echo "NaviGastro cron satırları kaldırıldı."
  exit 0
fi

mkdir -p "$BACKUP_DIR" 2>/dev/null || echo "UYARI: $BACKUP_DIR açılamadı; önce: sudo mkdir -p $BACKUP_DIR && sudo chown \$USER $BACKUP_DIR" >&2
chmod +x "$DIR"/backup.sh "$DIR"/verify-backup.sh "$DIR"/watchdog.sh
{ [ -n "$current" ] && printf '%s\n' "$current"; printf '%s\n' "$lines"; } | crontab -
echo "Kuruldu. Zamanlamalar:"
echo "$lines"
[ -z "${ALERT_WEBHOOK_URL:-}" ] && echo "NOT: ALERT_WEBHOOK_URL verilmedi; sorunlar yalnızca $LOG dosyasına yazılır (bildirim gelmez)."
echo "Yedekler en fazla $KEEP_DAYS gün tutulur."
