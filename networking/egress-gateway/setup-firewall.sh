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

# ==================== LIMPAR REGRAS EXISTENTES ====================
log "Limpando regras nftables existentes..."
nft flush ruleset 2>/dev/null || true

# ==================== TABELAS E CADEIAS BASE ====================
log "Criando tabelas nftables..."

# Tabela IPv4
nft add table ip filter
nft add chain ip filter INPUT { type filter hook input priority 0 \; policy drop \; }
nft add chain ip filter FORWARD { type filter hook forward priority 0 \; policy drop \; }
nft add chain ip filter OUTPUT { type filter hook output priority 0 \; policy accept \; }
nft add chain ip filter EGRESS_AGENTS { type filter hook forward priority 10 \; policy drop \; }

# Tabela IPv6
nft add table ip6 filter
nft add chain ip6 filter INPUT { type filter hook input priority 0 \; policy drop \; }
nft add chain ip6 filter FORWARD { type filter hook forward priority 0 \; policy drop \; }
nft add chain ip6 filter OUTPUT { type filter hook output priority 0 \; policy accept \; }
nft add chain ip6 filter EGRESS_AGENTS { type filter hook forward priority 10 \; policy drop \; }

# ==================== REGRAS INPUT (ACESSO AO GATEWAY) ====================
log "Configurando regras INPUT..."

# Loopback
nft add rule ip filter INPUT iifname "lo" accept
nft add rule ip6 filter INPUT iifname "lo" accept

# Estabelecido/Relacionado
nft add rule ip filter INPUT ct state established,related accept
nft add rule ip6 filter INPUT ct state established,related accept

# ICMP (ping)
nft add rule ip filter INPUT ip protocol icmp accept
nft add rule ip6 filter INPUT ip6 nexthdr icmpv6 accept

# DNS (se gateway for resolver)
nft add rule ip filter INPUT udp dport 53 accept
nft add rule ip6 filter INPUT udp dport 53 accept

# SSH (apenas da rede orchestrator_net - ajustar conforme necessário)
# nft add rule ip filter INPUT tcp dport 22 ip saddr 172.18.0.0/16 accept

# ==================== REGRAS FORWARD (TRÁFEGO DOS AGENTES) ====================
log "Configurando regras FORWARD para agentes..."

# Tráfego estabelecido/relacionado
nft add rule ip filter FORWARD ct state established,related accept
nft add rule ip6 filter FORWARD ct state established,related accept

# Bloquear CIDRs privados/locais (IPv4)
IFS=',' read -ra CIDRS <<< "$BLOCKED_CIDRS"
for cidr in "${CIDRS[@]}"; do
    cidr=$(echo "$cidr" | xargs)
    if [[ "$cidr" == *":"* ]]; then
        # IPv6
        nft add rule ip6 filter EGRESS_AGENTS ip6 daddr "$cidr" drop
        log "  Bloqueado IPv6: $cidr"
    else
        # IPv4
        nft add rule ip filter EGRESS_AGENTS ip daddr "$cidr" drop
        log "  Bloqueado IPv4: $cidr"
    fi
done

# Permitir apenas destinos autorizados (resolvidos para IPs)
if [ -n "$ALLOWED_DESTINATIONS" ]; then
    log "Resolvendo e permitindo destinos autorizados..."
    IFS=',' read -ra DESTS <<< "$ALLOWED_DESTINATIONS"
    for dest in "${DESTS[@]}"; do
        dest=$(echo "$dest" | xargs)
        # Resolver A e AAAA
        ips=$(dig +short A "$dest" 2>/dev/null || true)
        ipv6s=$(dig +short AAAA "$dest" 2>/dev/null || true)

        for ip in $ips; do
            nft add rule ip filter EGRESS_AGENTS ip daddr "$ip" accept
            log "  Permitido IPv4: $dest -> $ip"
        done
        for ipv6 in $ipv6s; do
            nft add rule ip6 filter EGRESS_AGENTS ip6 daddr "$ipv6" accept
            log "  Permitido IPv6: $dest -> $ipv6"
        done
    done
fi

# Permitir tráfego da subnet dos agentes para interface WireGuard
nft add rule ip filter FORWARD iifname "eth*" oifname "$WG_INTERFACE" ip saddr "$AGENTS_SUBNET" jump EGRESS_AGENTS
nft add rule ip6 filter FORWARD iifname "eth*" oifname "$WG_INTERFACE" ip6 saddr "$AGENTS_SUBNET" jump EGRESS_AGENTS

# NAT (MASQUERADE) para saída via WireGuard
nft add table ip nat
nft add chain ip nat POSTROUTING { type nat hook postrouting priority 100 \; policy accept \; }
nft add rule ip nat POSTROUTING oifname "$WG_INTERFACE" ip saddr "$AGENTS_SUBNET" masquerade

nft add table ip6 nat
nft add chain ip6 nat POSTROUTING { type nat hook postrouting priority 100 \; policy accept \; }
nft add rule ip6 nat POSTROUTING oifname "$WG_INTERFACE" ip6 saddr "$AGENTS_SUBNET" masquerade

# ==================== KILL SWITCH ====================
log "Configurando Kill Switch (bloquear se VPN cair)..."

# Regra que bloqueia todo forward se interface VPN não existir
# Isso é aplicado dinamicamente pelo entrypoint.sh monitor

# ==================== LOGGING ====================
nft add rule ip filter FORWARD ip saddr "$AGENTS_SUBNET" log prefix "AGENT_FORWARD: " group 0
nft add rule ip6 filter FORWARD ip6 saddr "$AGENTS_SUBNET" log prefix "AGENT_FORWARD6: " group 0

# ==================== SALVAR REGRAS ====================
log "Salvando regras nftables..."
mkdir -p /etc/nftables
nft list ruleset > /etc/nftables/ruleset.nft

log "Firewall configurado com sucesso!"