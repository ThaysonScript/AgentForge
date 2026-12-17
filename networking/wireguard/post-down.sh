#!/bin/bash
# Executado ao derrubar a interface WireGuard

set -euo pipefail

INTERFACE="${1:-wg0}"

# Remover rota padrão via VPN
ip route del default dev "$INTERFACE" table main 2>/dev/null || true
ip -6 route del default dev "$INTERFACE" table main 2>/dev/null || true

# Bloquear todo tráfego de forward (kill switch)
# As regras nftables do egress-gateway farão o bloqueio efetivo

echo "WireGuard $INTERFACE down - kill switch activated"