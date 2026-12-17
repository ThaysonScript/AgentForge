#!/bin/bash
# Para a stack AgentForge e remove os containers de agentes gerenciados.
set -euo pipefail

cd "$(dirname "$0")/.."

if ! docker compose version >/dev/null 2>&1; then
  echo "ERRO: plugin 'docker compose' não encontrado."
  exit 1
fi

echo "==> Removendo containers de agentes gerenciados..."
docker ps -a --filter "label=agentforge.managed=true" -q | xargs -r docker rm -f || true

echo "==> Parando a stack..."
docker compose down
