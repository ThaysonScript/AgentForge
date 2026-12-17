# syntax=docker/dockerfile:1

# Imagem base única para todos os agentes.
# O papel (developer/reviewer/tester/devops) é definido por variáveis de ambiente
# e pelas permissões/políticas aplicadas pelo orquestrador no momento da criação.

FROM node:20-bookworm-slim

# Ferramentas básicas de desenvolvimento
RUN apt-get update && apt-get install -y --no-install-recommends \
        ca-certificates \
        curl \
        git \
        jq \
        procps \
        bash \
    && rm -rf /var/lib/apt/lists/*

# Opcional: instalar OpenCode CLI (desativado por padrão para build rápido/offline)
ARG INSTALL_OPENCODE=false
RUN if [ "$INSTALL_OPENCODE" = "true" ]; then \
        npm install -g opencode-ai; \
    fi

WORKDIR /app

# Runtime HTTP do agente (API compatível com o orquestrador)
COPY runtime/server.js /app/server.js
COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh

# Usuário não-root
RUN groupadd -r agent && useradd -g agent -u 1001 -m -d /home/agent agent \
    && mkdir -p /workspace /var/log/agentforge \
    && chown -R agent:agent /workspace /var/log/agentforge /app

USER agent

EXPOSE 4096

ENTRYPOINT ["/entrypoint.sh"]
