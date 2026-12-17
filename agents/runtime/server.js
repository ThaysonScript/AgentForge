'use strict';

/**
 * Agent runtime HTTP server.
 *
 * This is a lightweight runtime that mimics the contract expected by the
 * orchestrator. It can be extended to delegate execution to the real
 * OpenCode server/CLI when OPENCODE is installed and configured.
 *
 * Endpoints:
 *   GET  /health
 *   POST /api/v1/tasks/execute
 *   POST /api/v1/tasks/:taskId/cancel
 *   POST /api/v1/tasks/:taskId/resume
 */

const http = require('http');
const crypto = require('crypto');

const PORT = Number(process.env.AGENT_LISTEN_PORT || 4096);
const ROLE = process.env.AGENT_ROLE || 'CUSTOM';
const NAME = process.env.AGENT_NAME || 'agent';
const AGENT_ID = process.env.AGENT_ID || 'unknown';
const WORKSPACE = process.env.WORKSPACE_PATH || process.cwd();
const CALLBACK_BASE = process.env.ORCHESTRATOR_CALLBACK_URL || '';
const PERMISSIONS = safeParse(process.env.AGENT_PERMISSIONS || '{}');

const activeTasks = new Map();

function safeParse(value) {
  try {
    return JSON.parse(value);
  } catch {
    return {};
  }
}

function log(...args) {
  console.log(`[agent:${NAME}:${ROLE}]`, ...args);
}

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json',
    'Content-Length': Buffer.byteLength(body),
  });
  res.end(body);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let data = '';
    req.on('data', (chunk) => {
      data += chunk;
      if (data.length > 2 * 1024 * 1024) {
        reject(new Error('Payload too large'));
      }
    });
    req.on('end', () => resolve(data));
    req.on('error', reject);
  });
}

async function notifyOrchestrator(taskId, payload) {
  if (!CALLBACK_BASE) {
    log(`no callback URL configured; skipping callback for task ${taskId}`);
    return;
  }
  const url = `${CALLBACK_BASE.replace(/\/$/, '')}/${taskId}/complete`;
  try {
    const res = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) {
      log(`callback for task ${taskId} returned ${res.status}`);
    }
  } catch (err) {
    log(`callback failed for task ${taskId}: ${err.message}`);
  }
}

function processTask(taskId, taskType, input) {
  const cancelState = { cancelled: false };
  activeTasks.set(taskId, cancelState);

  const parsedInput = typeof input === 'string' ? safeParse(input) : (input || {});
  const delayMs = 800 + Math.floor(Math.random() * 700);

  setTimeout(async () => {
    try {
      if (cancelState.cancelled) {
        log(`task ${taskId} was cancelled before completion`);
        return;
      }

      const approvalRequired = parsedInput.requiresApproval === true;

      if (approvalRequired) {
        await notifyOrchestrator(taskId, {
          success: true,
          approvalRequired: true,
          approvalDetails: parsedInput.approvalDetails || 'External action requested',
        });
        log(`task ${taskId} requested approval`);
        return;
      }

      const result = {
        taskId,
        type: taskType,
        agent: { id: AGENT_ID, name: NAME, role: ROLE },
        workspace: WORKSPACE,
        executedAt: new Date().toISOString(),
        summary: `Task ${taskType} processed by ${ROLE} agent`,
        permissions: PERMISSIONS,
      };

      await notifyOrchestrator(taskId, {
        success: true,
        output: result,
      });
      log(`task ${taskId} completed`);
    } catch (err) {
      log(`task ${taskId} failed: ${err.message}`);
      await notifyOrchestrator(taskId, {
        success: false,
        output: { error: err.message },
      });
    } finally {
      activeTasks.delete(taskId);
    }
  }, delayMs);
}

const server = http.createServer(async (req, res) => {
  const { method, url } = req;

  if (method === 'GET' && (url === '/health' || url === '/api/v1/health')) {
    return sendJson(res, 200, {
      healthy: true,
      status: 'ok',
      agent: { id: AGENT_ID, name: NAME, role: ROLE },
      activeTasks: activeTasks.size,
    });
  }

  if (method === 'POST' && url === '/api/v1/tasks/execute') {
    try {
      const raw = await readBody(req);
      const payload = raw ? JSON.parse(raw) : {};
      const taskId = payload.taskId || crypto.randomUUID();
      const taskType = payload.type || 'CUSTOM';
      const input = payload.input;

      processTask(taskId, taskType, input);
      return sendJson(res, 202, { accepted: true, taskId });
    } catch (err) {
      return sendJson(res, 400, { accepted: false, error: err.message });
    }
  }

  const cancelMatch = url.match(/^\/api\/v1\/tasks\/([^/]+)\/cancel$/);
  if (method === 'POST' && cancelMatch) {
    const taskId = decodeURIComponent(cancelMatch[1]);
    const state = activeTasks.get(taskId);
    if (state) {
      state.cancelled = true;
      activeTasks.delete(taskId);
    }
    return sendJson(res, 200, { cancelled: true, taskId });
  }

  const resumeMatch = url.match(/^\/api\/v1\/tasks\/([^/]+)\/resume$/);
  if (method === 'POST' && resumeMatch) {
    const taskId = decodeURIComponent(resumeMatch[1]);
    log(`task ${taskId} resumed`);
    setTimeout(async () => {
      await notifyOrchestrator(taskId, {
        success: true,
        output: {
          taskId,
          resumed: true,
          approved: true,
          executedAt: new Date().toISOString(),
          summary: `Task ${taskId} resumed and completed after approval`,
        },
      });
      log(`task ${taskId} resumed and completed`);
    }, 500);
    return sendJson(res, 200, { resumed: true, taskId });
  }

  return sendJson(res, 404, { error: 'Not found' });
});

server.listen(PORT, '0.0.0.0', () => {
  log(`listening on 0.0.0.0:${PORT}, workspace=${WORKSPACE}`);
});
