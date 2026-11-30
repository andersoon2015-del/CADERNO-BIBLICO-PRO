#!/usr/bin/env bash
# Aplicar migrações com backup prévio. Requer Linux, Docker Compose e Node 22+.
# Não hospeda o painel, não publica portas e não cria usuários automaticamente.
set -euo pipefail
cd "$(dirname "$0")"
ENV_FILE="\${1:-.env.production}"
if [[ ! -f "$ENV_FILE" ]]; then
  echo "Arquivo de ambiente não encontrado: $ENV_FILE" >&2
  exit 1
fi
if [[ "\${CONFIRM_PRODUCTION_MIGRATION:-}" != "SIM" ]]; then
  echo "Migração interrompida. Após preparar e verificar um backup externo," >&2
  echo "execute: CONFIRM_PRODUCTION_MIGRATION=SIM ./migrate-prod.sh $ENV_FILE" >&2
  exit 1
fi
command -v docker >/dev/null || { echo "Docker é obrigatório" >&2; exit 1; }
command -v node >/dev/null || { echo "Node.js 22+ é obrigatório" >&2; exit 1; }
node --env-file="$ENV_FILE" production-preflight.mjs
docker compose --env-file "$ENV_FILE" -f compose.prod.yaml config --quiet
docker compose --env-file "$ENV_FILE" -f compose.prod.yaml exec -T db pg_isready -U nexus -d nexus >/dev/null
umask 077
mkdir -p backups
chmod 700 backups
BACKUP="backups/nexus-before-migration-$(date -u +%Y%m%dT%H%M%SZ).dump"
if [[ -e "$BACKUP" ]]; then
  echo "Backup já existe: interrupção por segurança" >&2
  exit 1
fi
echo "Criando backup antes das alterações..."
if ! docker compose --env-file "$ENV_FILE" -f compose.prod.yaml exec -T db \
  pg_dump -U nexus -d nexus --format=custom --no-owner --no-acl > "$BACKUP"; then
  rm -f "$BACKUP"
  echo "Falha ao criar backup; banco não foi migrado" >&2
  exit 1
fi
if [[ ! -s "$BACKUP" ]] || ! docker compose --env-file "$ENV_FILE" -f compose.prod.yaml exec -T db \
  pg_restore --list < "$BACKUP" >/dev/null; then
  echo "Backup inválido: banco não foi migrado" >&2
  exit 1
fi
echo "Backup local verificado: $BACKUP"
echo "Guarde também uma cópia externa, criptografada e testada antes de uso comercial."
for migration in migrations/001_token_version.sql migrations/002_plans.sql \
  migrations/003_manual_payments.sql migrations/004_manual_renewals.sql; do
  echo "Aplicando migração: $migration"
  docker compose --env-file "$ENV_FILE" -f compose.prod.yaml exec -T db \
    psql -U nexus -d nexus -v ON_ERROR_STOP=1 < "$migration"
done
echo "Migrações concluídas. Confira /ready e o login em HTTPS."
