#!/bin/bash
# Sobe toda a plataforma AgentForge (API, dashboard, postgres, redis) e constrói a imagem dos agentes.
set -euo pipefail

cd "$(dirname "$0")/.."

if ! docker compose version >/dev/null 2>&1; then
  echo "ERRO: plugin 'docker compose' não encontrado."
  echo "Instale o Docker Compose v2: https://docs.docker.com/compose/install/"
  exit 1
fi

echo "==> Construindo imagem dos agentes (agentforge/agent:latest)..."
docker build -t agentforge/agent:latest ./agents

echo "==> Construindo e subindo a stack..."
docker compose up -d --build postgres redis orchestrator-api dashboard

echo "==> Aguardando a API ficar saudável..."
for i in $(seq 1 60); do
  if curl -sf -m 2 http://localhost:8080/actuator/health >/dev/null 2>&1; then
    echo "API pronta!"
    break
  fi
  sleep 2
done

echo
echo "AgentForge está no ar:"
echo "  Dashboard : http://localhost:4200"
echo "  API       : http://localhost:8080"
echo "  Health    : http://localhost:8080/actuator/health"
echo
echo "Credenciais padrão: admin / admin123"
echo "Para ativar VPN/firewall (opcional): docker compose --profile vpn up -d"
