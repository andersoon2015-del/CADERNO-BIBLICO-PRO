#!/usr/bin/env bash
set -euo pipefail

# Salva em ./backups no computador; não envia dados para o GitHub.
DEST="${1:-./backups}"
mkdir -p "$DEST"
chmod 700 "$DEST"
FILE="$DEST/nexus-play-$(date -u +%Y%m%dT%H%M%SZ).dump"
TEMP="$FILE.partial"
cleanup() { rm -f "$TEMP"; }
trap cleanup EXIT

if ! docker compose -f compose.staging.yml ps --status running --services | grep -qx postgres; then
  echo "PostgreSQL local não está executando." >&2
  exit 1
fi

docker compose -f compose.staging.yml exec -T postgres \
  pg_dump -U nexus -d nexus_play --format=custom --no-owner --no-acl > "$TEMP"

if [[ ! -s "$TEMP" ]]; then
  echo "Backup vazio: operação cancelada." >&2
  exit 1
fi

mv "$TEMP" "$FILE"
chmod 600 "$FILE"
echo "Backup salvo em: $FILE"
echo "Guarde cópia criptografada em um local separado e teste a restauração."
