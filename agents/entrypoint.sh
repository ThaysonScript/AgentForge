#!/bin/bash
set -euo pipefail

export AGENT_ROLE="${AGENT_ROLE:-CUSTOM}"
export AGENT_NAME="${AGENT_NAME:-agent}"
export AGENT_ID="${AGENT_ID:-unknown}"
export AGENT_LISTEN_PORT="${AGENT_LISTEN_PORT:-4096}"

echo "[agent] starting name=${AGENT_NAME} role=${AGENT_ROLE} id=${AGENT_ID}"
echo "[agent] workspace=$(pwd) user=$(id -un)"

exec node /app/server.js
