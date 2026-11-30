#!/usr/bin/env bash
# Backup manual do PostgreSQL do Nexus Play, a partir do Compose de produção.
# Não remove backups antigos. Proteja os arquivos e mantenha cópias externas cifradas.
set -euo pipefail
umask 077

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${NEXUS_ENV_FILE:-$ROOT/.env.production}"
COMPOSE_FILE="$ROOT/compose.prod.yaml"
BACKUP_DIR="${NEXUS_BACKUP_DIR:-$ROOT/backups}"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "Arquivo de ambiente não encontrado: $ENV_FILE" >&2
  exit 1
fi

mkdir -p -- "$BACKUP_DIR"
chmod 700 -- "$BACKUP_DIR"
BACKUP_DIR="$(cd "$BACKUP_DIR" && pwd)"
TMP="$(mktemp "$BACKUP_DIR/.nexus-play-backup.XXXXXXXX")"
trap 'rm -f -- "$TMP"' EXIT

echo "Exportando banco PostgreSQL para backup local protegido..."
docker compose --env-file "$ENV_FILE" -f "$COMPOSE_FILE" exec -T db \
  pg_dump --username=nexus --dbname=nexus --format=custom --no-owner --no-acl > "$TMP"
if [[ ! -s "$TMP" ]]; then
  echo "Backup vazio, operação interrompida." >&2
  exit 1
fi
# O arquivo só ganha o nome definitivo após pg_restore validar o formato
# custom do PostgreSQL. O arquivo temporário é apagado em qualquer erro.
if ! docker run --rm -i postgres:16-alpine pg_restore --list < "$TMP" >/dev/null; then
  echo "Backup inválido: não foi possível ler o arquivo PostgreSQL." >&2
  exit 1
fi

NOW="$(date -u +%Y%m%dT%H%M%SZ)"
TARGET="$BACKUP_DIR/nexus-play-$NOW-$$.dump"
chmod 600 -- "$TMP"
mv -- "$TMP" "$TARGET"
trap - EXIT

echo "Backup concluído: $TARGET"
echo "Verifique periodicamente uma restauração em ambiente isolado."
