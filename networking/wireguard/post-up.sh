#!/bin/bash
# Executado após subir a interface WireGuard

set -euo pipefail

INTERFACE="${1:-wg0}"

# Garantir que o forwarding está ativo
sysctl -w net.ipv4.ip_forward=1
sysctl -w net.ipv6.conf.all.forwarding=1

# Configurar MTU otimizado para WireGuard
ip link set dev "$INTERFACE" mtu 1420

# Adicionar rota padrão via VPN (forçar todo tráfego)
# Nota: O container wireguard já faz isso, mas garantimos aqui
ip route replace default dev "$INTERFACE" table main 2>/dev/null || true

# IPv6
ip -6 route replace default dev "$INTERFACE" table main 2>/dev/null || true

echo "WireGuard $INTERFACE up - routes configured"