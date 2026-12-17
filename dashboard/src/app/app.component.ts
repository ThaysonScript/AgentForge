import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
  <!-- LOGIN -->
  <div class="login-wrap" *ngIf="!token">
    <div class="login-card">
      <h1>AgentForge</h1>
      <p>Orquestrador de agentes isolados</p>

      <div class="field">
        <label>Usuário</label>
        <input [(ngModel)]="loginForm.username" placeholder="admin" (keyup.enter)="login()" />
      </div>
      <div class="field">
        <label>Senha</label>
        <input type="password" [(ngModel)]="loginForm.password" placeholder="••••••••" (keyup.enter)="login()" />
      </div>

      <div class="error" *ngIf="loginError">{{ loginError }}</div>

      <button class="primary" style="width:100%" [disabled]="loggingIn" (click)="login()">
        {{ loggingIn ? 'Entrando...' : 'Entrar' }}
      </button>
      <p class="small muted" style="margin-top:16px;margin-bottom:0">
        Padrão de teste: <span class="mono">admin / admin123</span>
      </p>
    </div>
  </div>

  <!-- APP -->
  <div class="app-shell" *ngIf="token">
    <div class="topbar">
      <h1>⚡ AgentForge</h1>
      <div class="user">
        <span *ngIf="user">{{ user.username }} · {{ user.roles?.join(', ') }}</span>
        <button (click)="logout()">Sair</button>
      </div>
    </div>

    <div class="error" *ngIf="error">{{ error }}</div>
    <div class="success" *ngIf="message">{{ message }}</div>

    <div class="tabs">
      <button [class.active]="tab === 'agents'" (click)="setTab('agents')">Agentes</button>
      <button [class.active]="tab === 'tasks'" (click)="setTab('tasks')">Tarefas</button>
      <button [class.active]="tab === 'projects'" (click)="setTab('projects')">Projetos</button>
    </div>

    <!-- ================= AGENTS ================= -->
    <div class="grid" *ngIf="tab === 'agents'">
      <div class="card">
        <h2>Agentes ({{ agents.length }})</h2>
        <table>
          <thead>
            <tr>
              <th>Nome</th><th>Papel</th><th>Status</th><th>Container</th><th>Ações</th>
            </tr>
          </thead>
          <tbody>
            <tr *ngFor="let a of agents">
              <td>
                <div>{{ a.name }}</div>
                <div class="mono muted small">{{ a.id }}</div>
              </td>
              <td>{{ a.role }}</td>
              <td><span class="badge" [ngClass]="a.status">{{ a.status }}</span></td>
              <td class="mono small muted">{{ a.containerName || '—' }}</td>
              <td>
                <div class="row-actions">
                  <button (click)="startAgent(a.id)" *ngIf="a.status !== 'RUNNING'">Iniciar</button>
                  <button (click)="stopAgent(a.id)" *ngIf="a.status === 'RUNNING'">Parar</button>
                  <button class="danger" (click)="deleteAgent(a.id)">Excluir</button>
                </div>
                <div class="small error" *ngIf="a.errorMessage" style="margin-top:4px">{{ a.errorMessage }}</div>
              </td>
            </tr>
            <tr *ngIf="agents.length === 0">
              <td colspan="5" class="muted">Nenhum agente criado.</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="card">
        <h2>Novo agente</h2>
        <div class="field">
          <label>Projeto</label>
          <select [(ngModel)]="agentForm.projectId">
            <option value="">Selecione...</option>
            <option *ngFor="let p of projects" [value]="p.id">{{ p.name }}</option>
          </select>
        </div>
        <div class="field">
          <label>Nome</label>
          <input [(ngModel)]="agentForm.name" placeholder="dev-1" />
        </div>
        <div class="field">
          <label>Papel</label>
          <select [(ngModel)]="agentForm.role">
            <option value="DEVELOPER">DEVELOPER</option>
            <option value="REVIEWER">REVIEWER</option>
            <option value="TESTER">TESTER</option>
            <option value="DEVOPS">DEVOPS</option>
            <option value="CUSTOM">CUSTOM</option>
          </select>
        </div>
        <button class="primary" style="width:100%" (click)="createAgent()">Criar agente</button>
      </div>
    </div>

    <!-- ================= TASKS ================= -->
    <div class="grid" *ngIf="tab === 'tasks'">
      <div class="card">
        <h2>Tarefas ({{ tasks.length }})</h2>
        <table>
          <thead>
            <tr><th>Título</th><th>Tipo</th><th>Status</th><th>Agente</th><th>Ações</th></tr>
          </thead>
          <tbody>
            <tr *ngFor="let t of tasks">
              <td>
                <div>{{ t.title }}</div>
                <div class="mono muted small">{{ t.id }}</div>
              </td>
              <td>{{ t.type }}</td>
              <td><span class="badge" [ngClass]="t.status">{{ t.status }}</span></td>
              <td class="mono small muted">{{ t.agentId ? t.agentId.substring(0,8) : '—' }}</td>
              <td>
                <div class="row-actions">
                  <button class="primary" *ngIf="t.status === 'WAITING_APPROVAL'" (click)="approveTask(t.id)">Aprovar</button>
                  <button class="danger" *ngIf="t.status === 'WAITING_APPROVAL'" (click)="rejectTask(t.id)">Rejeitar</button>
                  <button *ngIf="!isTerminal(t.status)" (click)="cancelTask(t.id)">Cancelar</button>
                </div>
                <div class="small error" *ngIf="t.errorMessage" style="margin-top:4px">{{ t.errorMessage }}</div>
              </td>
            </tr>
            <tr *ngIf="tasks.length === 0">
              <td colspan="5" class="muted">Nenhuma tarefa.</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="card">
        <h2>Nova tarefa</h2>
        <div class="field">
          <label>Projeto</label>
          <select [(ngModel)]="taskForm.projectId">
            <option value="">Selecione...</option>
            <option *ngFor="let p of projects" [value]="p.id">{{ p.name }}</option>
          </select>
        </div>
        <div class="field">
          <label>Título</label>
          <input [(ngModel)]="taskForm.title" placeholder="Implementar endpoint X" />
        </div>
        <div class="field">
          <label>Descrição</label>
          <textarea rows="2" [(ngModel)]="taskForm.description"></textarea>
        </div>
        <div class="field">
          <label>Tipo</label>
          <select [(ngModel)]="taskForm.type">
            <option value="CODE_GENERATION">CODE_GENERATION</option>
            <option value="CODE_REVIEW">CODE_REVIEW</option>
            <option value="BUG_FIX">BUG_FIX</option>
            <option value="TEST_GENERATION">TEST_GENERATION</option>
            <option value="TEST_EXECUTION">TEST_EXECUTION</option>
            <option value="DEPLOYMENT">DEPLOYMENT</option>
            <option value="CUSTOM">CUSTOM</option>
          </select>
        </div>
        <div class="field">
          <label style="display:flex;gap:8px;align-items:center;color:var(--text)">
            <input type="checkbox" style="width:auto" [(ngModel)]="taskForm.requiresApproval" />
            Exigir aprovação antes de concluir
          </label>
        </div>
        <button class="primary" style="width:100%" (click)="createTask()">Criar tarefa</button>
      </div>
    </div>

    <!-- ================= PROJECTS ================= -->
    <div class="grid" *ngIf="tab === 'projects'">
      <div class="card">
        <h2>Projetos ({{ projects.length }})</h2>
        <table>
          <thead>
            <tr><th>Nome</th><th>Git</th><th>Papel padrão</th><th>ID</th></tr>
          </thead>
          <tbody>
            <tr *ngFor="let p of projects">
              <td>{{ p.name }}</td>
              <td class="mono small muted">{{ p.gitUrl || '—' }}</td>
              <td>{{ p.defaultAgentRole || '—' }}</td>
              <td class="mono small muted">{{ p.id }}</td>
            </tr>
            <tr *ngIf="projects.length === 0">
              <td colspan="4" class="muted">Nenhum projeto.</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="card">
        <h2>Novo projeto</h2>
        <div class="field">
          <label>Nome</label>
          <input [(ngModel)]="projectForm.name" placeholder="meu-projeto" />
        </div>
        <div class="field">
          <label>Descrição</label>
          <input [(ngModel)]="projectForm.description" />
        </div>
        <div class="field">
          <label>Git URL (opcional)</label>
          <input [(ngModel)]="projectForm.gitUrl" placeholder="https://github.com/..." />
        </div>
        <div class="field">
          <label>Papel padrão</label>
          <select [(ngModel)]="projectForm.defaultAgentRole">
            <option value="DEVELOPER">DEVELOPER</option>
            <option value="REVIEWER">REVIEWER</option>
            <option value="TESTER">TESTER</option>
            <option value="DEVOPS">DEVOPS</option>
          </select>
        </div>
        <button class="primary" style="width:100%" (click)="createProject()">Criar projeto</button>
      </div>
    </div>
  </div>
  `
})
export class AppComponent implements OnInit, OnDestroy {
  token: string | null = null;
  user: any = null;
  loggingIn = false;
  loginError = '';

  error = '';
  message = '';
  tab: 'agents' | 'tasks' | 'projects' = 'agents';

  projects: any[] = [];
  agents: any[] = [];
  tasks: any[] = [];

  loginForm = { username: 'admin', password: 'admin123' };
  agentForm = { name: '', role: 'DEVELOPER', projectId: '' };
  taskForm = { title: '', description: '', type: 'CODE_GENERATION', projectId: '', requiresApproval: false };
  projectForm = { name: '', description: '', gitUrl: '', defaultAgentRole: 'DEVELOPER' };

  private timer: any;

  constructor(private cdr: ChangeDetectorRef) {}

  ngOnInit(): void {
    const savedToken = localStorage.getItem('af_token');
    const savedUser = localStorage.getItem('af_user');
    if (savedToken) {
      this.token = savedToken;
      this.user = savedUser ? JSON.parse(savedUser) : null;
      this.loadAll();
      this.startAutoRefresh();
    }
  }

  ngOnDestroy(): void {
    if (this.timer) clearInterval(this.timer);
  }

  startAutoRefresh(): void {
    if (this.timer) clearInterval(this.timer);
    this.timer = setInterval(() => {
      if (this.token) this.loadAll(true);
    }, 5000);
  }

  setTab(tab: 'agents' | 'tasks' | 'projects'): void {
    this.tab = tab;
    this.loadAll(true);
  }

  async login(): Promise<void> {
    this.loginError = '';
    this.loggingIn = true;
    try {
      const res = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(this.loginForm),
      });
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data?.message || data?.error || 'Falha no login');
      }
      this.token = data.accessToken;
      this.user = data.user;
      localStorage.setItem('af_token', this.token as string);
      localStorage.setItem('af_user', JSON.stringify(this.user));
      await this.loadAll();
      this.startAutoRefresh();
    } catch (e: any) {
      this.loginError = e.message || 'Erro de conexão';
    } finally {
      this.loggingIn = false;
      this.cdr.detectChanges();
    }
  }

  logout(): void {
    this.token = null;
    this.user = null;
    localStorage.removeItem('af_token');
    localStorage.removeItem('af_user');
    if (this.timer) clearInterval(this.timer);
  }

  async api(path: string, options: any = {}): Promise<any> {
    const headers: any = { 'Content-Type': 'application/json', ...(options.headers || {}) };
    if (this.token) headers['Authorization'] = 'Bearer ' + this.token;
    const res = await fetch('/api' + path, { ...options, headers });
    if (res.status === 401) {
      this.logout();
      throw new Error('Sessão expirada');
    }
    if (res.status === 204) return null;
    const text = await res.text();
    let data: any = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }
    if (!res.ok) {
      throw new Error(data?.message || data?.error || ('HTTP ' + res.status));
    }
    return data;
  }

  async loadAll(silent = false): Promise<void> {
    if (!silent) { this.error = ''; }
    try {
      const [projects, agents, tasks] = await Promise.all([
        this.api('/projects?size=100'),
        this.api('/agents?size=100'),
        this.api('/tasks?size=100'),
      ]);
      this.projects = projects?.content || [];
      this.agents = agents?.content || [];
      this.tasks = tasks?.content || [];
      if (!silent) this.cdr.detectChanges();
    } catch (e: any) {
      if (!silent) this.error = e.message;
    }
  }

  private notify(msg: string): void {
    this.message = msg;
    this.error = '';
    setTimeout(() => { if (this.message === msg) this.message = ''; }, 3000);
    this.cdr.detectChanges();
  }

  private fail(e: any): void {
    this.error = e.message || 'Erro';
    this.message = '';
    this.cdr.detectChanges();
  }

  async createProject(): Promise<void> {
    try {
      await this.api('/projects', {
        method: 'POST',
        body: JSON.stringify(this.projectForm),
      });
      this.projectForm = { name: '', description: '', gitUrl: '', defaultAgentRole: 'DEVELOPER' };
      this.notify('Projeto criado');
      await this.loadAll(true);
    } catch (e: any) { this.fail(e); }
  }

  async createAgent(): Promise<void> {
    if (!this.agentForm.projectId || !this.agentForm.name) {
      this.fail(new Error('Informe nome e projeto'));
      return;
    }
    try {
      await this.api('/agents', {
        method: 'POST',
        body: JSON.stringify(this.agentForm),
      });
      this.agentForm = { name: '', role: 'DEVELOPER', projectId: this.agentForm.projectId };
      this.notify('Agente criado — o container está sendo preparado');
      await this.loadAll(true);
    } catch (e: any) { this.fail(e); }
  }

  async startAgent(id: string): Promise<void> {
    try { await this.api('/agents/' + id + '/start', { method: 'POST' }); this.notify('Agente iniciando'); await this.loadAll(true); }
    catch (e: any) { this.fail(e); }
  }

  async stopAgent(id: string): Promise<void> {
    try { await this.api('/agents/' + id + '/stop', { method: 'POST' }); this.notify('Agente parando'); await this.loadAll(true); }
    catch (e: any) { this.fail(e); }
  }

  async deleteAgent(id: string): Promise<void> {
    if (!confirm('Excluir este agente e seu container?')) return;
    try { await this.api('/agents/' + id, { method: 'DELETE' }); this.notify('Agente removido'); await this.loadAll(true); }
    catch (e: any) { this.fail(e); }
  }

  async createTask(): Promise<void> {
    if (!this.taskForm.projectId || !this.taskForm.title) {
      this.fail(new Error('Informe título e projeto'));
      return;
    }
    try {
      const payload: any = {
        title: this.taskForm.title,
        description: this.taskForm.description,
        type: this.taskForm.type,
        projectId: this.taskForm.projectId,
        input: this.taskForm.requiresApproval ? { requiresApproval: true, approvalDetails: 'Ação sensível requer aprovação' } : {},
      };
      await this.api('/tasks', { method: 'POST', body: JSON.stringify(payload) });
      this.taskForm = { title: '', description: '', type: 'CODE_GENERATION', projectId: this.taskForm.projectId, requiresApproval: false };
      this.notify('Tarefa criada');
      await this.loadAll(true);
    } catch (e: any) { this.fail(e); }
  }

  async cancelTask(id: string): Promise<void> {
    try { await this.api('/tasks/' + id + '/cancel', { method: 'POST' }); this.notify('Tarefa cancelada'); await this.loadAll(true); }
    catch (e: any) { this.fail(e); }
  }

  async approveTask(id: string): Promise<void> {
    try { await this.api('/tasks/' + id + '/approve', { method: 'POST' }); this.notify('Tarefa aprovada'); await this.loadAll(true); }
    catch (e: any) { this.fail(e); }
  }

  async rejectTask(id: string): Promise<void> {
    try { await this.api('/tasks/' + id + '/reject?reason=' + encodeURIComponent('Rejeitada pelo operador'), { method: 'POST' }); this.notify('Tarefa rejeitada'); await this.loadAll(true); }
    catch (e: any) { this.fail(e); }
  }

  isTerminal(status: string): boolean {
    return ['COMPLETED', 'FAILED', 'CANCELLED', 'TIMED_OUT'].includes(status);
  }
}
