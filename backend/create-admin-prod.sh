#!/usr/bin/env bash
# Criação/recuperação controlada de administrador dentro do contêiner da API.
# A senha é lida sem eco e enviada SOMENTE pelo stdin; nunca em argumentos.
set -euo pipefail
umask 077
cd "$(dirname "$0")"

ENV_FILE="${NEXUS_ENV_FILE:-.env.production}"
if [[ ! -f "$ENV_FILE" || ! -r "$ENV_FILE" ]]; then
  echo "Arquivo privado de produção inexistente ou ilegível: $ENV_FILE" >&2
  exit 1
fi
if [[ ! -t 0 ]]; then
  echo "Este comando exige terminal interativo para digitar a senha com segurança." >&2
  exit 1
fi
command -v node >/dev/null || { echo "Node.js é obrigatório" >&2; exit 1; }
command -v docker >/dev/null || { echo "Docker Compose é obrigatório" >&2; exit 1; }
node --env-file="$ENV_FILE" production-preflight.mjs
docker compose --env-file "$ENV_FILE" -f compose.prod.yaml config --quiet

read -r -p "Nome do administrador: " username
if [[ ! "$username" =~ ^[a-zA-Z0-9_.-]{3,80}$ ]]; then
  echo "Nome de administrador inválido." >&2
  exit 1
fi
if [[ "${CONFIRM_ADMIN_PASSWORD_RESET:-}" == "SIM" ]]; then
  echo "Modo de redefinição: contas existentes serão desconectadas."
else
  echo "Modo de criação: uma conta existente não será modificada."
fi
read -r -s -p "Senha administrativa (não aparece na tela): " password
echo
trap 'unset password' EXIT
if [[ "${#password}" -lt 12 || "${#password}" -gt 1024 ]]; then
  echo "Senha inválida (mínimo 12, máximo 1024 caracteres)." >&2
  exit 1
fi

printf '%s' "$password" | docker compose --env-file "$ENV_FILE" -f compose.prod.yaml \
  exec -T -e "NEXUS_ADMIN_USERNAME=$username" -e NEXUS_ADMIN_PASSWORD_STDIN=1 \
  -e "CONFIRM_ADMIN_PASSWORD_RESET=${CONFIRM_ADMIN_PASSWORD_RESET:-}" \
  api node bootstrap-admin.mjs
unset password
echo "Operação concluída. Confira o login somente no painel HTTPS verdadeiro."
