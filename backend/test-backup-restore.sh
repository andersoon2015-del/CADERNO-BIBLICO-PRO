#!/usr/bin/env bash
# Teste de restauração isolado: cria PostgreSQL descartável SEM portas ou rede.
# Não se conecta ao banco de produção e não altera o arquivo .dump fornecido.
set -euo pipefail
umask 077

if [[ "$#" -ne 1 || ! -f "$1" || ! -s "$1" ]]; then
  echo "Uso: bash test-backup-restore.sh /caminho/backup.dump" >&2
  exit 2
fi
command -v docker >/dev/null || { echo "Docker é obrigatório" >&2; exit 2; }
BACKUP="$(realpath -- "$1")"
if [[ ! -r "$BACKUP" ]]; then
  echo "Backup sem permissão de leitura" >&2
  exit 2
fi

CONTAINER_ID=""
cleanup() {
  if [[ -n "$CONTAINER_ID" ]]; then
    docker rm --force --volumes "$CONTAINER_ID" >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

echo "Verificando a restauração em PostgreSQL temporário, sem rede e sem portas..."
# Dados de teste residem somente em memória (tmpfs) e são eliminados ao fim.
# Trust é limitado ao container sem rede e sem portas publicadas.
CONTAINER_ID="$(docker run --detach --rm --network none \
  --tmpfs /var/lib/postgresql/data:rw,size=1g \
  --mount "type=bind,source=$BACKUP,target=/restore/input.dump,readonly" \
  --env POSTGRES_HOST_AUTH_METHOD=trust postgres:16-alpine)"

READY=0
for _ in $(seq 1 35); do
  if docker exec "$CONTAINER_ID" pg_isready -U postgres -d postgres >/dev/null 2>&1; then
    READY=1
    break
  fi
  sleep 1
done
if [[ "$READY" -ne 1 ]]; then
  echo "PostgreSQL temporário não iniciou corretamente" >&2
  exit 1
fi

docker exec "$CONTAINER_ID" createdb -U postgres nexus_restore_check
docker exec "$CONTAINER_ID" pg_restore \
  -U postgres -d nexus_restore_check \
  --no-owner --no-acl --exit-on-error /restore/input.dump

TABLE_COUNT="$(docker exec "$CONTAINER_ID" psql -U postgres -d nexus_restore_check \
  -Atqc "SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'")"
if [[ ! "$TABLE_COUNT" =~ ^[0-9]+$ || "$TABLE_COUNT" -eq 0 ]]; then
  echo "Restauração sem tabelas de aplicação: falha" >&2
  exit 1
fi
echo "Teste de restauração aprovado: $TABLE_COUNT tabelas restauradas em ambiente descartável."
echo "Isto não substitui monitoramento, retenção, testes periódicos e backups externos criptografados."
