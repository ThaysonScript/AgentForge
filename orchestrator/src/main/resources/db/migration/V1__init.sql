-- ==================== AGENTFORGE INITIAL SCHEMA ====================

-- Users
CREATE TABLE users (
    id              UUID PRIMARY KEY,
    username        VARCHAR(50)  NOT NULL,
    email           VARCHAR(100) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(100),
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at   TIMESTAMPTZ,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE user_roles (
    user_id UUID         NOT NULL,
    role    VARCHAR(255) NOT NULL,
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- Projects
CREATE TABLE projects (
    id                  UUID PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    description         TEXT,
    git_url             VARCHAR(500),
    git_branch          VARCHAR(100) DEFAULT 'main',
    git_credentials_id  UUID,
    workspace_path      VARCHAR(512),
    owner_id            UUID         NOT NULL,
    default_agent_role  VARCHAR(50),
    settings_json       TEXT,
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_accessed_at    TIMESTAMPTZ
);

CREATE INDEX idx_project_owner ON projects (owner_id);
CREATE INDEX idx_project_git_url ON projects (git_url);

-- Agents
CREATE TABLE agents (
    id              UUID PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'STOPPED',
    project_id      UUID,
    container_id    VARCHAR(64),
    container_name  VARCHAR(128),
    docker_image    VARCHAR(255),
    workspace_path  VARCHAR(512),
    resources_json  TEXT,
    permissions_json TEXT,
    opencode_port   INTEGER,
    last_heartbeat  TIMESTAMPTZ,
    error_message   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    started_at      TIMESTAMPTZ,
    stopped_at      TIMESTAMPTZ
);

CREATE INDEX idx_agent_role ON agents (role);
CREATE INDEX idx_agent_status ON agents (status);
CREATE INDEX idx_agent_project ON agents (project_id);

CREATE TABLE agent_environment (
    agent_id  UUID         NOT NULL,
    env_key   VARCHAR(255) NOT NULL,
    env_value VARCHAR(1024),
    CONSTRAINT fk_agent_env_agent FOREIGN KEY (agent_id) REFERENCES agents (id) ON DELETE CASCADE
);

-- Tasks
CREATE TABLE tasks (
    id              UUID PRIMARY KEY,
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    type            VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    agent_id        UUID,
    project_id      UUID,
    assigned_by     UUID,
    parent_task_id  UUID,
    input_json      TEXT,
    output_json     TEXT,
    metadata_json   TEXT,
    priority        INTEGER      NOT NULL DEFAULT 0,
    retry_count     INTEGER      NOT NULL DEFAULT 0,
    max_retries     INTEGER      NOT NULL DEFAULT 3,
    error_message   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ
);

CREATE INDEX idx_task_agent ON tasks (agent_id);
CREATE INDEX idx_task_project ON tasks (project_id);
CREATE INDEX idx_task_status ON tasks (status);
CREATE INDEX idx_task_type ON tasks (type);
CREATE INDEX idx_task_created ON tasks (created_at);

-- Audit logs
CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY,
    user_id         UUID,
    agent_id        UUID,
    session_id      VARCHAR(100),
    action          VARCHAR(30)  NOT NULL,
    resource_type   VARCHAR(50),
    resource_id     VARCHAR(100),
    resource_name   VARCHAR(200),
    before_json     TEXT,
    after_json      TEXT,
    metadata_json   TEXT,
    ip_address      VARCHAR(45),
    user_agent      VARCHAR(500),
    success         BOOLEAN      NOT NULL DEFAULT TRUE,
    error_message   TEXT,
    timestamp       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_user ON audit_logs (user_id);
CREATE INDEX idx_audit_agent ON audit_logs (agent_id);
CREATE INDEX idx_audit_action ON audit_logs (action);
CREATE INDEX idx_audit_resource ON audit_logs (resource_type, resource_id);
CREATE INDEX idx_audit_timestamp ON audit_logs (timestamp);
