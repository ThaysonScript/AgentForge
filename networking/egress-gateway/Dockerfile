FROM alpine:3.20

RUN apk add --no-cache \
    wireguard-tools \
    iptables \
    nftables \
    iproute2 \
    bash \
    curl \
    bind-tools \
    openrc

# Copiar scripts de configuração
COPY entrypoint.sh /entrypoint.sh
COPY setup-firewall.sh /setup-firewall.sh
COPY setup-routes.sh /setup-routes.sh
COPY healthcheck.sh /healthcheck.sh

RUN chmod +x /entrypoint.sh /setup-firewall.sh /setup-routes.sh /healthcheck.sh

# Criar diretórios necessários
RUN mkdir -p /etc/wireguard /etc/firewall /var/log/agentforge

ENTRYPOINT ["/entrypoint.sh"]
HEALTHCHECK --interval=30s --timeout=10s --start-period=10s --retries=3 CMD /healthcheck.sh