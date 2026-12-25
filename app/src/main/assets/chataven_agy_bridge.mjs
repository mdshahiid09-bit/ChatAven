import http from 'node:http';
import crypto from 'node:crypto';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const PORT = Number(process.env.CHATAVEN_BRIDGE_PORT || 18797);
const HOST = '127.0.0.1';
const BEARER_TOKEN = process.env.CHATAVEN_BRIDGE_TOKEN || crypto.randomBytes(32).toString('hex');
const WORKSPACE_ROOT = path.resolve(process.env.CHATAVEN_WORKSPACE || process.cwd());
const AGY_BIN = process.env.CHATAVEN_AGY_BIN || 'agy';

const activeChats = new Map();
const activePtys = new Map();
let pendingAuthProc = null;

function maskSecrets(input) {
  if (!input) return '';
  return String(input)
    .replace(/\b(ghp|gho|ghu|ghs|github_pat)_[A-Za-z0-9_]{12,}\b/g, '$1_***MASKED***')
    .replace(/\b(AIza[0-9A-Za-z\-_]{20,})\b/g, 'AIza***MASKED***')
    .replace(/\b(ya29\.[0-9A-Za-z\-_]{16,})\b/g, 'ya29.***MASKED***')
    .replace(/(Bearer\s+)[A-Za-z0-9\-._~+/]+=*/gi, '$1***MASKED***')
    .replace(/(4\/0[A-Za-z0-9\-_]{16,})/g, '4/0***MASKED***');
}

function isAllowedPath(target) {
  const resolved = path.resolve(WORKSPACE_ROOT, target || '.');
  return resolved === WORKSPACE_ROOT || resolved.startsWith(WORKSPACE_ROOT + path.sep);
}

function isAuthorized(req) {
  const auth = req.headers['authorization'] || '';
  const urlObj = new URL(req.url || '/', `http://${HOST}:${PORT}`);
  const qToken = urlObj.searchParams.get('token') || '';
  const candidate = auth.startsWith('Bearer ') ? auth.slice(7).trim() : qToken.trim();
  if (!candidate || candidate.length !== BEARER_TOKEN.length) return false;
  return crypto.timingSafeEqual(Buffer.from(candidate), Buffer.from(BEARER_TOKEN));
}

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff'
  });
  res.end(body);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let data = '';
    req.on('data', chunk => {
      data += chunk;
      if (data.length > 2_000_000) {
        req.destroy();
        reject(new Error('Payload too large'));
      }
    });
    req.on('end', () => {
      try { resolve(data ? JSON.parse(data) : {}); }
      catch (e) { reject(new Error('Invalid JSON')); }
    });
    req.on('error', reject);
  });
}

// Minimal RFC-6455 WebSocket Frame Encoder/Decoder
function encodeWsFrame(text) {
  const payload = Buffer.from(text, 'utf8');
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.from([0x81, len]);
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x81; header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x81; header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

function wsSend(socket, obj) {
  if (!socket.destroyed) {
    socket.write(encodeWsFrame(JSON.stringify(obj)));
  }
}

function decodeWsFrames(buffer, onMessage) {
  let offset = 0;
  while (offset + 2 <= buffer.length) {
    const opcode = buffer[offset] & 0x0f;
    const masked = (buffer[offset + 1] & 0x80) !== 0;
    let payloadLen = buffer[offset + 1] & 0x7f;
    let pos = offset + 2;
    if (payloadLen === 126) {
      if (pos + 2 > buffer.length) break;
      payloadLen = buffer.readUInt16BE(pos);
      pos += 2;
    } else if (payloadLen === 127) {
      if (pos + 8 > buffer.length) break;
      payloadLen = Number(buffer.readBigUInt64BE(pos));
      pos += 8;
    }
    const maskLen = masked ? 4 : 0;
    if (pos + maskLen + payloadLen > buffer.length) break;
    const mask = masked ? buffer.subarray(pos, pos + 4) : null;
    pos += maskLen;
    const payload = Buffer.alloc(payloadLen);
    for (let i = 0; i < payloadLen; i++) {
      payload[i] = masked ? (buffer[pos + i] ^ mask[i % 4]) : buffer[pos + i];
    }
    offset = pos + payloadLen;
    if (opcode === 0x8) return { remaining: Buffer.alloc(0), closed: true };
    if (opcode === 0x1) onMessage(payload.toString('utf8'));
  }
  return { remaining: buffer.subarray(offset), closed: false };
}

const server = http.createServer(async (req, res) => {
  try {
    if (!isAuthorized(req)) {
      return sendJson(res, 401, { ok: false, error: 'Unauthorized' });
    }
    const urlObj = new URL(req.url || '/', `http://${HOST}:${PORT}`);

    if (req.method === 'GET' && urlObj.pathname === '/v1/ping') {
      return sendJson(res, 200, {
        ok: true,
        service: 'chataven-bridge',
        workspace: WORKSPACE_ROOT,
        pid: process.pid
      });
    }

    if (req.method === 'POST' && urlObj.pathname === '/v1/auth/start') {
      if (pendingAuthProc) {
        try { pendingAuthProc.kill('SIGTERM'); } catch {}
        pendingAuthProc = null;
      }
      const proc = spawn(AGY_BIN, ['auth', 'login', '--no-browser'], {
        cwd: WORKSPACE_ROOT,
        env: { ...process.env, NO_COLOR: '1' }
      });
      pendingAuthProc = proc;
      let output = '';
      const authUrl = await new Promise((resolve) => {
        const timer = setTimeout(() => resolve(''), 6000);
        const onData = (chunk) => {
          output += chunk.toString('utf8');
          const match = output.match(/https:\/\/accounts\.google\.com\/[^\s"']+/);
          if (match) {
            clearTimeout(timer);
            resolve(match[0]);
          }
        };
        proc.stdout.on('data', onData);
        proc.stderr.on('data', onData);
        proc.on('error', () => { clearTimeout(timer); resolve(''); });
      });
      return sendJson(res, 200, {
        ok: Boolean(authUrl),
        authUrl,
        message: authUrl ? 'Open URL in browser and copy the Authorize code.' : 'Could not obtain OAuth URL from agy CLI.'
      });
    }

    if (req.method === 'POST' && urlObj.pathname === '/v1/auth/verify') {
      const body = await readBody(req);
      const code = String(body.code || '').trim();
      if (!code) return sendJson(res, 400, { ok: false, error: 'Authorize code is required.' });
      if (!pendingAuthProc || pendingAuthProc.killed) {
        return sendJson(res, 409, { ok: false, error: 'No active login session. Tap Continue with Google first.' });
      }
      const proc = pendingAuthProc;
      const result = await new Promise((resolve) => {
        let log = '';
        const timer = setTimeout(() => resolve({ ok: false, error: 'Verification timed out.' }), 20000);
        const onChunk = (c) => { log += c.toString('utf8'); };
        proc.stdout.on('data', onChunk);
        proc.stderr.on('data', onChunk);
        proc.on('close', (exitCode) => {
          clearTimeout(timer);
          pendingAuthProc = null;
          resolve({
            ok: exitCode === 0,
            output: maskSecrets(log).trim(),
            error: exitCode === 0 ? null : 'Authorize code verification failed.'
          });
        });
        proc.stdin.write(code + '\n');
      });
      return sendJson(res, result.ok ? 200 : 400, result);
    }

    if (req.method === 'GET' && urlObj.pathname === '/v1/models') {
      const proc = spawn(AGY_BIN, ['models', '--json'], { cwd: WORKSPACE_ROOT });
      let out = '';
      const ok = await new Promise((resolve) => {
        const t = setTimeout(() => { try { proc.kill(); } catch {}; resolve(false); }, 8000);
        proc.stdout.on('data', c => { out += c.toString('utf8'); });
        proc.on('close', code => { clearTimeout(t); resolve(code === 0); });
        proc.on('error', () => { clearTimeout(t); resolve(false); });
      });
      if (!ok) return sendJson(res, 503, { ok: false, models: [], error: 'agy CLI models unavailable.' });
      try {
        const parsed = JSON.parse(out);
        return sendJson(res, 200, { ok: true, models: Array.isArray(parsed) ? parsed : (parsed.models || []) });
      } catch {
        return sendJson(res, 200, { ok: true, models: [] });
      }
    }

    if (req.method === 'GET' && urlObj.pathname === '/v1/usage') {
      const proc = spawn(AGY_BIN, ['usage', '--json'], { cwd: WORKSPACE_ROOT });
      let out = '';
      const ok = await new Promise((resolve) => {
        const t = setTimeout(() => { try { proc.kill(); } catch {}; resolve(false); }, 8000);
        proc.stdout.on('data', c => { out += c.toString('utf8'); });
        proc.on('close', code => { clearTimeout(t); resolve(code === 0); });
        proc.on('error', () => { clearTimeout(t); resolve(false); });
      });
      if (!ok) return sendJson(res, 503, { ok: false, error: 'Usage metrics unavailable.' });
      try { return sendJson(res, 200, { ok: true, usage: JSON.parse(out) }); }
      catch { return sendJson(res, 200, { ok: true, usage: null }); }
    }

    return sendJson(res, 404, { ok: false, error: 'Route not found' });
  } catch (err) {
    return sendJson(res, 500, { ok: false, error: maskSecrets(err?.message || 'Bridge error') });
  }
});

// Multiplexed WebSocket Upgrade (Chat + Native PTY Terminal)
server.on('upgrade', (req, socket) => {
  if (!isAuthorized(req)) {
    socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n');
    socket.destroy();
    return;
  }
  const key = req.headers['sec-websocket-key'];
  if (!key) { socket.destroy(); return; }
  const accept = crypto
    .createHash('sha1')
    .update(key + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11')
    .digest('base64');

  socket.write(
    'HTTP/1.1 101 Switching Protocols\r\n' +
    'Upgrade: websocket\r\n' +
    'Connection: Upgrade\r\n' +
    `Sec-WebSocket-Accept: ${accept}\r\n\r\n`
  );

  let rxBuf = Buffer.alloc(0);
  socket.on('data', (chunk) => {
    rxBuf = Buffer.concat([rxBuf, chunk]);
    const res = decodeWsFrames(rxBuf, (raw) => handleWsMessage(socket, raw));
    rxBuf = res.remaining;
    if (res.closed) socket.destroy();
  });

  socket.on('close', () => {
    for (const [id, proc] of activePtys.entries()) {
      try { proc.kill('SIGTERM'); } catch {}
      activePtys.delete(id);
    }
  });
});

function handleWsMessage(socket, raw) {
  let msg;
  try { msg = JSON.parse(raw); } catch { return; }
  const type = msg.type;

  if (type === 'ping') {
    wsSend(socket, { type: 'pong', ts: Date.now() });
    return;
  }

  if (type === 'chat_start') {
    const turnId = String(msg.turnId || crypto.randomUUID());
    const prompt = String(msg.prompt || '').trim();
    const model = String(msg.model || '').trim();
    const effort = String(msg.effort || 'high').toLowerCase();
    const cwdRel = String(msg.workspacePath || '.');
    if (!isAllowedPath(cwdRel)) {
      wsSend(socket, { type: 'chat_error', turnId, error: 'Workspace path outside allowlist.' });
      return;
    }
    const args = ['run', '--stream', '--effort', effort];
    if (model) args.push('--model', model);
    args.push(prompt);
    const proc = spawn(AGY_BIN, args, {
      cwd: path.resolve(WORKSPACE_ROOT, cwdRel),
      env: { ...process.env, NO_COLOR: '1' }
    });
    activeChats.set(turnId, proc);
    proc.stdout.on('data', (c) => {
      wsSend(socket, { type: 'chat_token', turnId, text: maskSecrets(c.toString('utf8')) });
    });
    proc.stderr.on('data', (c) => {
      wsSend(socket, { type: 'chat_trace', turnId, text: maskSecrets(c.toString('utf8')) });
    });
    proc.on('close', (code, signal) => {
      activeChats.delete(turnId);
      wsSend(socket, {
        type: 'chat_done',
        turnId,
        stopped: signal === 'SIGTERM' || signal === 'SIGINT',
        exitCode: code ?? 0
      });
    });
    proc.on('error', (err) => {
      activeChats.delete(turnId);
      wsSend(socket, { type: 'chat_error', turnId, error: maskSecrets(err.message) });
    });
    return;
  }

  if (type === 'chat_stop') {
    const turnId = String(msg.turnId || '');
    const proc = activeChats.get(turnId);
    if (proc) {
      try { proc.kill('SIGTERM'); } catch {}
      activeChats.delete(turnId);
    }
    wsSend(socket, { type: 'chat_done', turnId, stopped: true, exitCode: 130 });
    return;
  }

  if (type === 'pty_start') {
    const sessionId = String(msg.sessionId || 'main');
    if (activePtys.has(sessionId)) {
      try { activePtys.get(sessionId).kill('SIGTERM'); } catch {}
    }
    const shell = fs.existsSync('/bin/bash') ? '/bin/bash' : '/bin/sh';
    const proc = spawn(shell, ['-i'], {
      cwd: WORKSPACE_ROOT,
      env: { ...process.env, TERM: 'xterm-256color' }
    });
    activePtys.set(sessionId, proc);
    proc.stdout.on('data', (c) => {
      wsSend(socket, { type: 'pty_output', sessionId, data: maskSecrets(c.toString('utf8')) });
    });
    proc.stderr.on('data', (c) => {
      wsSend(socket, { type: 'pty_output', sessionId, data: maskSecrets(c.toString('utf8')) });
    });
    proc.on('close', (code) => {
      activePtys.delete(sessionId);
      wsSend(socket, { type: 'pty_exit', sessionId, exitCode: code ?? 0 });
    });
    return;
  }

  if (type === 'pty_input') {
    const sessionId = String(msg.sessionId || 'main');
    const proc = activePtys.get(sessionId);
    if (proc && proc.stdin && !proc.killed) {
      proc.stdin.write(String(msg.data || ''));
    }
    return;
  }
}

server.listen(PORT, HOST, () => {
  process.stdout.write(`CHATAVEN_BRIDGE_READY ${HOST}:${PORT}\n`);
});
