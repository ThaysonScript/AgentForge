#!/bin/bash
set -euo pipefail

WG_INTERFACE="${WG_INTERFACE:-wg0}"
ALLOWED_DESTINATIONS="${ALLOWED_DESTINATIONS:-}"

# Verificar interface VPN
if ! ip link show "$WG_INTERFACE" >/dev/null 2>&1; then
    echo "VPN interface $WG_INTERFACE down"
    exit 1
fi

# Verificar se interface está UP
if ! ip link show "$WG_INTERFACE" | grep -q "UP"; then
    echo "VPN interface $WG_INTERFACE not UP"
    exit 1
fi

# Verificar conectividade básica (pelo menos um destino permitido)
if [ -n "$ALLOWED_DESTINATIONS" ]; then
    IFS=',' read -ra DESTS <<< "$ALLOWED_DESTINATIONS"
    first_dest=$(echo "${DESTS[0]}" | xargs)
    if ! timeout 5 curl -sf "https://$first_dest" >/dev/null 2>&1; then
        # Tentar ping como fallback
        if ! timeout 5 ping -c 1 -W 2 "$first_dest" >/dev/null 2>&1; then
            echo "Cannot reach allowed destination: $first_dest"
            exit 1
        fi
    fi
fi

# Verificar se nftables está ativo
if ! nft list ruleset >/dev/null 2>&1; then
    echo "nftables not working"
    exit 1
fi

exit 0