#!/usr/bin/env bash
# Implantação controlada em servidor Linux. Não use em máquina de desenvolvimento.
# Sem confirmação, faz SOMENTE validações locais, sem iniciar contêineres.
set -euo pipefail
umask 077
cd "$(dirname "$0")"

ENV_FILE="${NEXUS_ENV_FILE:-.env.production}"
if [[ ! -f "$ENV_FILE" ]]; then
  echo "Arquivo privado não encontrado: $ENV_FILE" >&2
  exit 1
fi
if [[ ! -r "$ENV_FILE" ]]; then
  echo "Arquivo privado sem permissão de leitura" >&2
  exit 1
fi
command -v node >/dev/null || { echo "Node.js 22+ é obrigatório" >&2; exit 1; }
command -v docker >/dev/null || { echo "Docker Compose é obrigatório" >&2; exit 1; }

echo "Verificando configuração de produção (sem exibir senhas)..."
node --env-file="$ENV_FILE" production-preflight.mjs
docker compose --env-file "$ENV_FILE" -f compose.prod.yaml config --quiet

if [[ "${CONFIRM_NEXUS_DEPLOY:-}" != "SIM" ]]; then
  echo "Validações locais concluídas. Nenhum contêiner foi criado ou alterado."
  echo "Para publicar, confirme separadamente backups externos testados e implantação."
  echo "Exemplo: CONFIRM_EXTERNAL_BACKUP=SIM CONFIRM_NEXUS_DEPLOY=SIM bash deploy-prod.sh"
  exit 0
fi

if [[ "${CONFIRM_EXTERNAL_BACKUP:-}" != "SIM" ]]; then
  echo "Implantação interrompida: primeiro confirme um backup externo restaurável." >&2
  exit 1
fi

echo "Iniciando PostgreSQL interno (não publica porta do banco)..."
docker compose --env-file "$ENV_FILE" -f compose.prod.yaml up -d --wait db
# Migrations sempre são executadas com backup local validado antes de iniciar API.
echo "Aplicando migrações com backup obrigatório..."
CONFIRM_PRODUCTION_MIGRATION=SIM bash migrate-prod.sh "$ENV_FILE"

echo "Iniciando API e proxy HTTPS..."
docker compose --env-file "$ENV_FILE" -f compose.prod.yaml up -d --build api proxy
echo "Serviços iniciados. DNS, HTTPS e painel ainda precisam ser verificados externamente."
echo "Use: node verify-production.mjs https://SEU-DOMINIO-REAL"
echo "Configure administrador separadamente; este script não cria nem altera credenciais."
