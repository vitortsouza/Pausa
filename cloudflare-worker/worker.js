const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000; // 30 days
const MAX_BODY_BYTES = 1024 * 1024; // 1 MB
const RATE_WINDOW_MS = 5 * 60 * 1000;
const RATE_MAX = 10;
const rateBuckets = new Map();

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, PUT, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
  };
}

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json", ...corsHeaders() },
  });
}

function text(msg, status = 200) {
  return new Response(msg, { status, headers: corsHeaders() });
}

function rateLimit(key) {
  const now = Date.now();
  const bucket = rateBuckets.get(key);
  if (!bucket || now - bucket.start > RATE_WINDOW_MS) {
    rateBuckets.set(key, { start: now, count: 1 });
    return true;
  }
  bucket.count += 1;
  if (bucket.count > RATE_MAX) return false;
  return true;
}

function validEmail(email) {
  return typeof email === "string" && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) && email.length <= 254;
}

function validPassword(password) {
  return typeof password === "string" && password.length >= 8 && password.length <= 128;
}

async function hashPassword(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: new TextEncoder().encode(salt), iterations: 100000, hash: "SHA-256" },
    key,
    256,
  );
  return Array.from(new Uint8Array(bits)).map((b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

async function readJson(request) {
  const len = Number(request.headers.get("Content-Length") || 0);
  if (len > MAX_BODY_BYTES) throw new Error("Payload muito grande");
  const raw = await request.text();
  if (raw.length > MAX_BODY_BYTES) throw new Error("Payload muito grande");
  return JSON.parse(raw);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }

    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, time: Date.now() });
    }

    // Auth endpoints
    if (request.method === "POST" && (url.pathname === "/register" || url.pathname === "/login")) {
      const ip = request.headers.get("CF-Connecting-IP") || "unknown";
      if (!rateLimit(`${ip}:${url.pathname}`)) {
        return text("Muitas tentativas. Tente mais tarde.", 429);
      }
      let body;
      try {
        body = await readJson(request);
      } catch {
        return text("JSON inválido", 400);
      }
      const email = body?.email;
      const password = body?.password;
      if (!validEmail(email) || !validPassword(password)) {
        return text("Email ou senha inválidos (senha mínimo 8 caracteres)", 400);
      }

      if (url.pathname === "/register") {
        const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
        if (existing) return text("Conta já existe", 409);
        const salt = crypto.randomUUID();
        const hash = await hashPassword(password, salt);
        const id = crypto.randomUUID();
        await env.DB.prepare("INSERT INTO users (id, email, password_hash, salt, created_at) VALUES (?, ?, ?, ?, ?)")
          .bind(id, email, hash, salt, Date.now()).run();
        const token = crypto.randomUUID();
        const now = Date.now();
        await env.DB.prepare("INSERT INTO sessions (token, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")
          .bind(token, id, now, now + SESSION_TTL_MS).run();
        return json({ token });
      }

      // login
      const user = await env.DB.prepare("SELECT id, password_hash, salt FROM users WHERE email = ?").bind(email).first();
      if (!user) return text("Credenciais inválidas", 401);
      const hash = await hashPassword(password, user.salt);
      if (!timingSafeEqual(hash, user.password_hash)) return text("Credenciais inválidas", 401);
      const token = crypto.randomUUID();
      const now = Date.now();
      await env.DB.prepare("INSERT INTO sessions (token, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")
        .bind(token, user.id, now, now + SESSION_TTL_MS).run();
      return json({ token });
    }

    // Authenticated routes
    const auth = request.headers.get("Authorization") || "";
    const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
    if (!token) return text("Não autorizado", 401);

    const session = await env.DB.prepare("SELECT user_id, expires_at FROM sessions WHERE token = ?").bind(token).first();
    if (!session || session.expires_at < Date.now()) return text("Não autorizado", 401);
    const userId = session.user_id;

    if (request.method === "PUT" && url.pathname === "/backup") {
      let body;
      try {
        body = await request.text();
      } catch {
        return text("Falha ao ler corpo", 400);
      }
      if (body.length > MAX_BODY_BYTES) return text("Payload muito grande", 413);
      try { JSON.parse(body); } catch { return text("Backup inválido (JSON)", 400); }
      await env.DB.prepare(
        "INSERT INTO backups (user_id, payload_json, updated_at) VALUES (?, ?, ?) ON CONFLICT(user_id) DO UPDATE SET payload_json = excluded.payload_json, updated_at = excluded.updated_at"
      ).bind(userId, body, Date.now()).run();
      return text("OK");
    }

    if (request.method === "GET" && url.pathname === "/backup") {
      const row = await env.DB.prepare("SELECT payload_json FROM backups WHERE user_id = ?").bind(userId).first();
      if (!row) return text("Sem backup", 404);
      return new Response(row.payload_json, { headers: { "Content-Type": "application/json", ...corsHeaders() } });
    }

    if (request.method === "POST" && url.pathname === "/logout") {
      await env.DB.prepare("DELETE FROM sessions WHERE token = ?").bind(token).run();
      return text("OK");
    }

    return text("Not found", 404);
  },
};