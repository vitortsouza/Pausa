const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000; // 30 days
const MAX_BODY_BYTES = 1024 * 1024; // 1 MB
const RATE_WINDOW_MS = 5 * 60 * 1000;
const AUTH_RATE_MAX = 10;
const BACKUP_RATE_MAX = 60;
const PBKDF2_ITERATIONS = 210000;
const rateBuckets = new Map();

function corsHeaders(request, env) {
  const origin = request.headers.get("Origin");
  const allowed = env.ALLOWED_ORIGIN;
  if (!origin || !allowed || origin !== allowed) return {};
  return {
    "Access-Control-Allow-Origin": allowed,
    "Access-Control-Allow-Methods": "GET, POST, PUT, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Backup-Updated-At",
    Vary: "Origin",
  };
}

function json(data, status, request, env) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...corsHeaders(request, env),
    },
  });
}

function error(message, status, request, env) {
  return json({ error: message }, status, request, env);
}

function rateLimit(key, max = AUTH_RATE_MAX) {
  const now = Date.now();
  if (rateBuckets.size > 1000) {
    for (const [k, b] of rateBuckets) {
      if (now - b.start > RATE_WINDOW_MS) rateBuckets.delete(k);
    }
  }
  const bucket = rateBuckets.get(key);
  if (!bucket || now - bucket.start > RATE_WINDOW_MS) {
    rateBuckets.set(key, { start: now, count: 1 });
    return true;
  }
  bucket.count += 1;
  return bucket.count <= max;
}

function validEmail(email) {
  return typeof email === "string" && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) && email.length <= 254;
}

function validPassword(password) {
  return typeof password === "string" && password.length >= 8 && password.length <= 128;
}

async function sha256Hex(value) {
  const bits = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(bits)).map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function hashPassword(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: new TextEncoder().encode(salt), iterations: PBKDF2_ITERATIONS, hash: "SHA-256" },
    key,
    256,
  );
  return Array.from(new Uint8Array(bits)).map((b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function byteLength(value) {
  return new TextEncoder().encode(value).length;
}

async function readJson(request) {
  const len = Number(request.headers.get("Content-Length") || 0);
  if (len > MAX_BODY_BYTES) throw new Error("Payload muito grande");
  const raw = await request.text();
  if (byteLength(raw) > MAX_BODY_BYTES) throw new Error("Payload muito grande");
  return JSON.parse(raw);
}

async function createSession(env, userId) {
  const token = crypto.randomUUID();
  const tokenHash = await sha256Hex(token);
  const now = Date.now();
  await env.DB.prepare("INSERT INTO sessions (token, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")
    .bind(tokenHash, userId, now, now + SESSION_TTL_MS).run();
  // Opportunistic cleanup of expired sessions.
  await env.DB.prepare("DELETE FROM sessions WHERE expires_at < ?").bind(now).run();
  return token;
}

export default {
  async fetch(request, env) {
    try {
      return await handle(request, env);
    } catch (e) {
      console.error("unhandled error", e && e.stack ? e.stack : e);
      return error("Erro interno", 500, request, env);
    }
  },

  async scheduled(event, env, ctx) {
    ctx.waitUntil(env.DB.prepare("DELETE FROM sessions WHERE expires_at < ?").bind(Date.now()).run());
  },
};

async function handle(request, env) {
  const url = new URL(request.url);

  if (request.method === "OPTIONS") {
    const origin = request.headers.get("Origin");
    if (origin && env.ALLOWED_ORIGIN && origin !== env.ALLOWED_ORIGIN) {
      return new Response(null, { status: 403 });
    }
    return new Response(null, { status: 204, headers: corsHeaders(request, env) });
  }

  if (request.method === "GET" && url.pathname === "/health") {
    return json({ ok: true, time: Date.now() }, 200, request, env);
  }

  const ip = request.headers.get("CF-Connecting-IP") || "unknown";

  // Auth endpoints
  if (request.method === "POST" && (url.pathname === "/register" || url.pathname === "/login")) {
    if (!rateLimit(`${ip}:${url.pathname}`)) {
      return error("Muitas tentativas. Tente mais tarde.", 429, request, env);
    }
    let body;
    try {
      body = await readJson(request);
    } catch {
      return error("JSON inválido", 400, request, env);
    }
    const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
    const password = body?.password;
    if (!validEmail(email) || !validPassword(password)) {
      return error("Email ou senha inválidos (senha mínimo 8 caracteres)", 400, request, env);
    }

    if (url.pathname === "/register") {
      const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
      if (existing) return error("Conta já existe", 409, request, env);
      const salt = crypto.randomUUID();
      const hash = await hashPassword(password, salt);
      const id = crypto.randomUUID();
      try {
        await env.DB.prepare("INSERT INTO users (id, email, password_hash, salt, created_at) VALUES (?, ?, ?, ?, ?)")
          .bind(id, email, hash, salt, Date.now()).run();
      } catch (e) {
        if (String(e && e.message).includes("UNIQUE")) return error("Conta já existe", 409, request, env);
        throw e;
      }
      const token = await createSession(env, id);
      return json({ token }, 200, request, env);
    }

    // login
    const user = await env.DB.prepare("SELECT id, password_hash, salt FROM users WHERE email = ?").bind(email).first();
    if (!user) {
      // Keep a similar cost for unknown accounts to reduce user enumeration by timing.
      await hashPassword(password, "dummy-salt");
      return error("Credenciais inválidas", 401, request, env);
    }
    const hash = await hashPassword(password, user.salt);
    if (!timingSafeEqual(hash, user.password_hash)) return error("Credenciais inválidas", 401, request, env);
    const token = await createSession(env, user.id);
    return json({ token }, 200, request, env);
  }

  // Authenticated routes
  const auth = request.headers.get("Authorization") || "";
  const rawToken = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  if (!rawToken) return error("Não autorizado", 401, request, env);

  const tokenHash = await sha256Hex(rawToken);
  const session = await env.DB.prepare("SELECT user_id, expires_at FROM sessions WHERE token = ?").bind(tokenHash).first();
  if (!session || session.expires_at < Date.now()) return error("Não autorizado", 401, request, env);
  const userId = session.user_id;
  if (!rateLimit(`backup:${userId}`, BACKUP_RATE_MAX)) {
    return error("Muitas requisições. Tente mais tarde.", 429, request, env);
  }

  if (request.method === "PUT" && url.pathname === "/backup") {
    let body;
    try {
      body = await request.text();
    } catch {
      return error("Falha ao ler corpo", 400, request, env);
    }
    if (byteLength(body) > MAX_BODY_BYTES) return error("Payload muito grande", 413, request, env);
    try { JSON.parse(body); } catch { return error("Backup inválido (JSON)", 400, request, env); }

    const clientUpdatedAt = Number(request.headers.get("X-Backup-Updated-At") || 0);
    const existing = await env.DB.prepare("SELECT updated_at FROM backups WHERE user_id = ?").bind(userId).first();
    if (existing && clientUpdatedAt > 0 && existing.updated_at > clientUpdatedAt) {
      return json({ error: "Nuvem mais recente", code: "conflict", updatedAt: existing.updated_at }, 409, request, env);
    }
    await env.DB.prepare(
      "INSERT INTO backups (user_id, payload_json, updated_at) VALUES (?, ?, ?) ON CONFLICT(user_id) DO UPDATE SET payload_json = excluded.payload_json, updated_at = excluded.updated_at",
    ).bind(userId, body, Date.now()).run();
    return json({ ok: true }, 200, request, env);
  }

  if (request.method === "GET" && url.pathname === "/backup/meta") {
    const row = await env.DB.prepare("SELECT updated_at FROM backups WHERE user_id = ?").bind(userId).first();
    return json({ updatedAt: row ? row.updated_at : null }, 200, request, env);
  }

  if (request.method === "GET" && url.pathname === "/backup") {
    const row = await env.DB.prepare("SELECT payload_json, updated_at FROM backups WHERE user_id = ?").bind(userId).first();
    if (!row) return error("Sem backup", 404, request, env);
    return new Response(row.payload_json, {
      headers: {
        "Content-Type": "application/json",
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff",
        "X-Backup-Updated-At": String(row.updated_at),
        ...corsHeaders(request, env),
      },
    });
  }

  if (request.method === "POST" && url.pathname === "/logout") {
    await env.DB.prepare("DELETE FROM sessions WHERE token = ?").bind(tokenHash).run();
    return json({ ok: true }, 200, request, env);
  }

  return error("Not found", 404, request, env);
}
