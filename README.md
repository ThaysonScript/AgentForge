# AgentForge

Infraestrutura extensível para criar, isolar, proteger e orquestrar agentes de IA especializados.

Cada agente roda em um container isolado, com permissões próprias (RBAC + políticas), workspace dedicado e acesso à rede controlado. O orquestrador é um backend **Spring Boot (Java 21)** e o painel é uma SPA **Angular**, com persistência em PostgreSQL, cache/filas em Redis e roteamento de saída opcional via WireGuard + nftables.

## Arquitetura

```
                     ┌──────────────────────────────┐
                     │   Dashboard (Angular)  :4200 │
                     └──────────────┬───────────────┘
                                    │ /api (proxy nginx)
                     ┌──────────────▼───────────────┐
                     │  Orquestrador API (Spring)   │
                     │  RBAC · JWT · tarefas · audit│
                     └───┬──────────┬───────────┬───┘
                         │          │           │
                  ┌──────▼───┐ ┌────▼────┐ ┌────▼──────────────┐
                  │PostgreSQL│ │  Redis  │ │ Docker daemon     │
                  └──────────┘ └─────────┘ └────┬──────────────┘
                                                │ cria containers
                                   ┌────────────▼──────────────┐
                                   │  Rede agents_net (internal)│
                                   │  ┌────────┐ ┌────────┐     │
                                   │  │dev-1   │ │reviewer│ ... │
                                   │  └────────┘ └────────┘     │
                                   └────────────┬──────────────┘
                                                │ (perfil vpn)
                                   ┌────────────▼──────────────┐
                                   │ Egress Gateway + nftables │
                                   │ WireGuard · allowlist     │
                                   └────────────┬──────────────┘
                                                │
                                          Internet autorizada
```

### Camadas

| Camada | Componente | Descrição |
|---|---|---|
| 1 | **Dashboard Angular** | Painel para projetos, agentes, tarefas e aprovações |
| 2 | **Orquestrador (Spring Boot)** | API REST, JWT, RBAC, políticas, scheduler, auditoria |
| 3 | **Docker** | Containers de agentes isolados, limites de CPU/RAM, mounts |
| 4 | **Rede** | `orchestrator_net`, `agents_net` (internal), `egress_net`, nftables + WireGuard |
| 5 | **Internet/APIs** | Acesso via allowlist no Egress Gateway (perfil `vpn`) |

## O que está implementado

- **Backend Spring Boot 3.2 / Java 21**, Maven, Flyway (schema), JPA/Hibernate.
- **Autenticação JWT** (access + refresh) e autorização por roles (`ADMIN`, `OPERATOR`).
- **Modelo de permissões por papel** (`DEVELOPER`, `REVIEWER`, `TESTER`, `DEVOPS`, `CUSTOM`) em `AgentPermissions`.
- **Criação dinâmica de containers** via Docker (docker-java): imagem única `agentforge/agent`, variáveis de ambiente, labels, rede `agents_net`.
- **Aplicação de política no filesystem**: workspace montado `rw` ou `ro` conforme `filesystem.write`; `no-new-privileges`; limite de CPU/memória.
- **Scheduler de tarefas**: tarefas pendentes são atribuídas ao agente com papel compatível (fallback para qualquer agente `RUNNING`), com retry e timeout.
- **Fluxo de aprovação**: tarefa pode ir para `WAITING_APPROVAL`, ser aprovada/rejeitada e retomada.
- **Callback do agente** para o orquestrador (conclusão/erro/pedido de aprovação).
- **Auditoria** de ações (`audit_logs`) + endpoints de consulta.
- **Dashboard Angular** com login, projetos, agentes (start/stop/delete), tarefas (criar/aprovar/rejeitar/cancelar).
- **Runtime de agente** (`agents/runtime/server.js`): servidor HTTP leve compatível com o contrato do orquestrador (pode ser estendido para o OpenCode real).
- **Rede/segurança**: `agents_net` é `internal: true`; fanout opcional de VPN + firewall nftables em `networking/`.

## Como subir

Pré-requisitos: Docker + plugin `docker compose` v2.

```bash
cp .env.example .env    # ajuste HOST_WORKSPACES_DIR se necessário
chmod +x scripts/*.sh
./scripts/start.sh
```

Acesse:

- Dashboard: http://localhost:4200
- API: http://localhost:8080
- Health: http://localhost:8080/actuator/health

Credenciais padrão (criadas no primeiro boot): **admin / admin123** (altere via `ADMIN_PASSWORD`).

Para parar:

```bash
./scripts/stop.sh
```

## Uso rápido via API

```bash
# Login
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .accessToken)

# Projeto
PROJECT_ID=$(curl -s -X POST http://localhost:8080/api/projects \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"meu-projeto","defaultAgentRole":"DEVELOPER"}' | jq -r .id)

# Agente (container é criado automaticamente)
AGENT_ID=$(curl -s -X POST http://localhost:8080/api/agents \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"name\":\"dev-1\",\"role\":\"DEVELOPER\",\"projectId\":\"$PROJECT_ID\"}" | jq -r .id)

# Tarefa
curl -s -X POST http://localhost:8080/api/tasks \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"title\":\"Implementar X\",\"type\":\"CODE_GENERATION\",\"projectId\":\"$PROJECT_ID\"}"
```

### Principais endpoints

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/auth/login` | Login (JWT) |
| POST | `/api/auth/refresh` | Renovar token |
| GET/POST | `/api/projects` | Listar/criar projetos |
| GET/POST | `/api/agents` | Listar/criar agentes |
| GET/PUT/DELETE | `/api/agents/{id}` | Detalhar/editar/excluir |
| POST | `/api/agents/{id}/start` | Iniciar agente |
| POST | `/api/agents/{id}/stop` | Parar agente |
| POST | `/api/agents/{id}/restart` | Reiniciar agente |
| GET/POST | `/api/tasks` | Listar/criar tarefas |
| POST | `/api/tasks/{id}/cancel` | Cancelar tarefa |
| POST | `/api/tasks/{id}/approve` | Aprovar tarefa |
| POST | `/api/tasks/{id}/reject?reason=...` | Rejeitar tarefa |
| GET | `/api/audit` | Consultar auditoria (ADMIN) |
| POST | `/api/callbacks/tasks/{taskId}/complete` | Callback dos agentes (interno) |

## Permissões (RBAC + políticas)

Modelo em `orchestrator/.../model/AgentPermissions.java`:

| Permissão | DEVELOPER | REVIEWER | TESTER | DEVOPS |
|---|---|---|---|---|
| Ler código | Sim | Sim | Sim | Sim |
| Editar código | Sim | Não (workspace `ro`) | Não (`ro`) | Sim |
| Executar terminal | Sim | Não | Sim (comandos) | Sim |
| Git push | Aprovação | Não | Não | Aprovação |
| Rede externa | Restrita | Restrita | Restrita | Restrita |
| Docker do host | Não | Não | Não | Não |

As políticas são traduzidas em configuração real: por exemplo, `filesystem.write=false` monta o workspace como `read-only` no container.

## Isolamento de rede

Redes criadas pelo Compose:

- `orchestrator_net` — API, dashboard, Postgres, Redis.
- `agents_net` — **internal: true**; apenas agentes e a API (para callbacks). Sem saída para internet.
- `egress_net` — usada pelo perfil `vpn`.

Todo agente é criado exclusivamente em `agents_net`. Para liberar internet a um agente, usa-se o Egress Gateway (perfil `vpn`) com allowlist e bloqueio de faixas privadas.

### Perfil VPN / Egress Gateway (opcional)

Requer `/dev/net/tun` e um `wg0.conf` válido em `networking/wireguard/`. Use `networking/wireguard/wg0.conf.template` como base (nunca commite chaves privadas).

```bash
docker compose --profile vpn up -d
```

O Egress Gateway aplica `nftables` (`networking/egress-gateway/setup-firewall.sh`): bloqueia CIDRs privados/locais, permite apenas destinos em `ALLOWED_DESTINATIONS` e implementa kill switch caso a interface VPN caia.

## Estrutura do repositório

```
AgentForge/
├── docker-compose.yaml
├── .env.example
├── orchestrator/            # Backend Spring Boot (Java 21)
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/java/com/agentforge/orchestrator/
│       ├── config/          # Security, Docker, DataInitializer
│       ├── controller/      # Auth, Projects, Agents, Tasks, Audit, Callbacks
│       ├── service/         # AgentService, DockerAgentService, TaskService, AuditService
│       ├── security/        # JWT, filtro, SecurityUtils
│       ├── entity/          # User, Project, Agent, Task, AuditLog
│       ├── model/           # Enums e AgentPermissions
│       ├── repository/      # Spring Data JPA
│       └── client/          # OpenCodeClient (HTTP para agentes)
├── dashboard/               # Frontend Angular 17 (SPA + nginx proxy)
├── agents/                  # Imagem única dos agentes + runtime HTTP
├── networking/              # Egress gateway (nftables) + WireGuard
├── scripts/                 # start.sh / stop.sh
└── storage/                 # workspaces/ e logs/
```

## Notas de segurança e próximos passos

- O container do orquestrador monta o socket do Docker do host (necessário para criar containers). Em produção, use um **docker-socket-proxy** com allowlist de operações e/ou Docker Rootless.
- A `agents_net` é `internal`, então os agentes não têm saída direta; integre o Egress Gateway para tráfego externo autorizado.
- O runtime atual do agente (`agents/runtime/server.js`) é um **stub funcional** que valida todo o ciclo de orquestração. Para execução real, habilite `INSTALL_OPENCODE=true` no build da imagem e conecte o runtime ao OpenCode Server/CLI.
- Para agentes que executam código potencialmente hostil, adicione uma VM dedicada como segunda camada de isolamento.
- Troque `JWT_SECRET`, `ADMIN_PASSWORD` e senhas do Postgres/Redis antes de expor o ambiente.
