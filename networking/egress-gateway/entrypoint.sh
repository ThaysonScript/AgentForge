#!/bin/bash
set -euo pipefail

# ==================== CONFIGURAÇÃO ====================
WG_INTERFACE="${WG_INTERFACE:-wg0}"
ALLOWED_DESTINATIONS="${ALLOWED_DESTINATIONS:-}"
BLOCKED_CIDRS="${BLOCKED_CIDRS:-10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,169.254.0.0/16,127.0.0.0/8,::1/128,fe80::/10,fc00::/7}"
AGENTS_SUBNET="${AGENTS_SUBNET:-172.20.0.0/16}"

LOG_FILE="/var/log/agentforge/egress-gateway.log"

log() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $*" | tee -a "$LOG_FILE"
}

# ==================== INICIALIZAÇÃO ====================
log "Iniciando Egress Gateway..."

# Habilitar IP forwarding
sysctl -w net.ipv4.ip_forward=1
sysctl -w net.ipv6.conf.all.forwarding=1

# Aguardar interface WireGuard estar disponível
log "Aguardando interface $WG_INTERFACE..."
for i in {1..30}; do
    if ip link show "$WG_INTERFACE" >/dev/null 2>&1; then
        log "Interface $WG_INTERFACE encontrada"
        break
    fi
    sleep 1
done

if ! ip link show "$WG_INTERFACE" >/dev/null 2>&1; then
    log "ERRO: Interface $WG_INTERFACE não encontrada após 30s"
    exit 1
fi

# Configurar firewall
/setup-firewall.sh

# Configurar rotas
/setup-routes.sh

# Iniciar monitoramento de saúde
log "Egress Gateway pronto. Iniciando monitoramento..."
while true; do
    # Verificar se VPN está ativa
    if ! ip link show "$WG_INTERFACE" >/dev/null 2>&1; then
        log "ALERTA: Interface VPN $WG_INTERFACE caiu! Bloqueando todo tráfego..."
        nft add rule ip filter FORWARD iifname "eth*" oifname "$WG_INTERFACE" drop 2>/dev/null || true
    fi

    # Verificar conectividade com destinos permitidos
    if [ -n "$ALLOWED_DESTINATIONS" ]; then
        IFS=',' read -ra DESTS <<< "$ALLOWED_DESTINATIONS"
        for dest in "${DESTS[@]}"; do
            dest=$(echo "$dest" | xargs)
            if ! timeout 5 curl -sf "https://$dest" >/dev/null 2>&1; then
                log "AVISO: Destino permitido $dest inacessível"
            fi
        done
    fi

    sleep 30
done