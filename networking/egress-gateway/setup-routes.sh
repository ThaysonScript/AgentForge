#!/bin/bash
set -euo pipefail

# ==================== CONFIGURAÇÃO ====================
WG_INTERFACE="${WG_INTERFACE:-wg0}"
AGENTS_SUBNET="${AGENTS_SUBNET:-172.20.0.0/16}"

LOG_FILE="/var/log/agentforge/egress-gateway.log"

log() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $*" | tee -a "$LOG_FILE"
}

# ==================== ROTAS ====================
log "Configurando rotas..."

# Rota padrão via WireGuard (já configurada pelo WireGuard container)
# Verificar se existe
if ip route show | grep -q "default.*$WG_INTERFACE"; then
    log "Rota padrão via $WG_INTERFACE já existe"
else
    log "AVISO: Rota padrão via $WG_INTERFACE não encontrada"
fi

# Garantir que a subnet dos agentes sabe alcançar o gateway
# (o Docker já faz isso via bridge network)

# Adicionar rota blackhole para CIDRs bloqueados como defesa em profundidade
IFS=',' read -ra CIDRS <<< "${BLOCKED_CIDRS:-10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,169.254.0.0/16,127.0.0.0/8}"
for cidr in "${CIDRS[@]}"; do
    cidr=$(echo "$cidr" | xargs)
    if [[ "$cidr" != *":"* ]]; then
        ip route add blackhole "$cidr" 2>/dev/null || true
    else
        ip -6 route add blackhole "$cidr" 2>/dev/null || true
    fi
done

log "Rotas configuradas"