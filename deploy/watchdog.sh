#!/usr/bin/env bash
# Sunucu nöbetçisi: backend/site yanıt vermiyor, disk doluyor ya da yedek eskimiş mi diye bakar; sorunda bildirim yollar.
# cron ile 5 dakikada bir çalıştırın (bkz. install-cron.sh). Bildirim için ALERT_WEBHOOK_URL gerekir:
#   ntfy (telefona anında bildirim, ücretsiz):  ALERT_WEBHOOK_URL=https://ntfy.sh/navigastro-gizli-bir-ad   (ntfy uygulamasında aynı adı dinleyin)
#   Slack/Discord uyumlu webhook de olur: ALERT_FORMAT=json
# Aynı sorun için saatte bir hatırlatılır; düzelince "düzeldi" bildirimi gelir. Çıktı: sorun yoksa sessiz.
set -uo pipefail
cd "$(dirname "$0")"

BACKEND_URL="${BACKEND_URL:-http://127.0.0.1:${BACKEND_PORT:-8080}/api/config}"
FRONTEND_URL_CHECK="${FRONTEND_URL_CHECK:-http://127.0.0.1:${FRONTEND_PORT:-3000}/}"
DISK_PATH="${DISK_PATH:-/}"
DISK_MAX_PERCENT="${DISK_MAX_PERCENT:-85}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/navigastro}"
BACKUP_MAX_HOURS="${BACKUP_MAX_HOURS:-30}"
STATE_FILE="${STATE_FILE:-/var/tmp/navigastro-watchdog.state}"
REMIND_SECONDS="${REMIND_SECONDS:-3600}"
HOST_NAME="${HOST_NAME:-$(hostname)}"

problems=()

curl -fsS -m 10 -o /dev/null "$BACKEND_URL" 2>/dev/null || problems+=("Backend yanıt vermiyor ($BACKEND_URL)")
curl -fsS -m 10 -o /dev/null "$FRONTEND_URL_CHECK" 2>/dev/null || problems+=("Site (frontend) yanıt vermiyor ($FRONTEND_URL_CHECK)")

used="$(df -P "$DISK_PATH" | awk 'NR==2 {gsub("%","",$5); print $5}')"
if [ -n "$used" ] && [ "$used" -ge "$DISK_MAX_PERCENT" ]; then
  problems+=("Disk %$used dolu ($DISK_PATH, sınır %$DISK_MAX_PERCENT)")
fi

if [ -d "$BACKUP_DIR" ]; then
  latest="$(find "$BACKUP_DIR" -maxdepth 1 -type f -name 'db-*.sql.gz' -printf '%T@\n' 2>/dev/null | sort -n | tail -1)"
  now="$(date +%s)"
  if [ -z "$latest" ]; then
    problems+=("Hiç veritabanı yedeği yok ($BACKUP_DIR)")
  elif [ $(( now - ${latest%.*} )) -gt $(( BACKUP_MAX_HOURS * 3600 )) ]; then
    problems+=("Son yedek $(( (now - ${latest%.*}) / 3600 )) saat önce alınmış (sınır $BACKUP_MAX_HOURS saat)")
  fi
fi

notify() {
  local text="$1"
  echo "$(date '+%F %T') $text"
  [ -n "${ALERT_WEBHOOK_URL:-}" ] || return 0
  if [ "${ALERT_FORMAT:-text}" = "json" ]; then
    local escaped="${text//\\/\\\\}"; escaped="${escaped//\"/\\\"}"; escaped="${escaped//$'\n'/\\n}"
    curl -fsS -m 15 -H 'Content-Type: application/json' -d "{\"text\":\"$escaped\",\"content\":\"$escaped\"}" "$ALERT_WEBHOOK_URL" >/dev/null || echo "bildirim gönderilemedi" >&2
  else
    curl -fsS -m 15 -H "Title: NaviGastro: $HOST_NAME" -d "$text" "$ALERT_WEBHOOK_URL" >/dev/null || echo "bildirim gönderilemedi" >&2
  fi
}

# Durum dosyası: "<özet>|<son bildirim zamanı>" (özet boşsa sağlıklı)
prev_summary=""; prev_time=0
[ -f "$STATE_FILE" ] && IFS='|' read -r prev_summary prev_time < "$STATE_FILE"
now="$(date +%s)"

if [ "${#problems[@]}" -gt 0 ]; then
  summary="$(printf '%s; ' "${problems[@]}")"
  if [ "$summary" != "$prev_summary" ] || [ $(( now - ${prev_time:-0} )) -ge "$REMIND_SECONDS" ]; then
    notify "SORUN: $summary"
    echo "$summary|$now" > "$STATE_FILE"
  fi
else
  if [ -n "$prev_summary" ]; then
    notify "Düzeldi: önceki sorunlar giderildi."
  fi
  echo "|$now" > "$STATE_FILE"
fi
