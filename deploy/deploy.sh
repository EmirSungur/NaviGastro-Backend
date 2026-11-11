#!/usr/bin/env bash
# Sunucuda çalışır: iki repoyu günceller, prod'u yeniden kurar ve açılışı doğrular.
#
#   cd /opt/navigastro/NaviGastro-Backend/deploy && ./deploy.sh
#
# Önkoşullar: backend ve frontend repoları yan yana klonlu, bu klasörde .env.prod dolu (bkz. SUNUCU.md).
# GitHub'dan da tetiklenebilir: .github/workflows/deploy-production.yml
set -euo pipefail

cd "$(dirname "$0")"
ENV_FILE="${ENV_FILE:-.env.prod}"
COMPOSE=(docker compose -f docker-compose.prod.yml --env-file "$ENV_FILE")
BACKEND_REPO="$(cd .. && pwd)"
FRONTEND_REPO="$(cd ../../NaviGastro-Frontend && pwd)"

if [ ! -f "$ENV_FILE" ]; then
  echo "HATA: $ENV_FILE yok. .env.prod.example'dan oluşturup doldurun." >&2
  exit 1
fi

echo "==> Kod güncelleniyor"
git -C "$BACKEND_REPO" pull --ff-only
git -C "$FRONTEND_REPO" pull --ff-only
echo "    backend : $(git -C "$BACKEND_REPO" rev-parse --short HEAD) ($(git -C "$BACKEND_REPO" branch --show-current))"
echo "    frontend: $(git -C "$FRONTEND_REPO" rev-parse --short HEAD) ($(git -C "$FRONTEND_REPO" branch --show-current))"

# Geri dönüş için bir önceki sürümün commit'lerini kaydet.
mkdir -p .deploy
{
  date -Is
  echo "backend=$(git -C "$BACKEND_REPO" rev-parse HEAD) frontend=$(git -C "$FRONTEND_REPO" rev-parse HEAD)"
} >> .deploy/history.log

echo "==> Derleniyor ve başlatılıyor"
"${COMPOSE[@]}" up -d --build

echo "==> Backend'in açılması bekleniyor"
PORT="$(grep -E '^BACKEND_PORT=' "$ENV_FILE" | cut -d= -f2 || true)"
PORT="${PORT:-8080}"
for i in $(seq 1 60); do
  if curl -fsS "http://127.0.0.1:${PORT}/api/config" >/dev/null 2>&1; then
    echo "    backend hazır (${i}. denemede)"
    ok=1
    break
  fi
  sleep 3
done
if [ "${ok:-0}" != "1" ]; then
  echo "HATA: backend 3 dakika içinde açılmadı. Son loglar:" >&2
  "${COMPOSE[@]}" logs --tail 60 backend >&2
  echo "Önceki sürüme dönmek için: .deploy/history.log'daki commit'lere git checkout yapıp ./deploy.sh çalıştırın." >&2
  exit 1
fi

echo "==> Eski imajlar temizleniyor"
docker image prune -f >/dev/null

echo "==> Tamam"
"${COMPOSE[@]}" ps
