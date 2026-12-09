export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "POST" && url.pathname === "/register") {
      const { email, password } = await request.json();
      if (!email || !password) return new Response("Email e senha obrigatórios", { status: 400 });
      const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
      if (existing) return new Response("Conta já existe", { status: 409 });

      const salt = crypto.randomUUID();
      const hash = await hashPassword(password, salt);
      const id = crypto.randomUUID();
      await env.DB.prepare("INSERT INTO users (id, email, password_hash, salt, created_at) VALUES (?, ?, ?, ?, ?)")
        .bind(id, email, hash, salt, Date.now())
        .run();
      return Response.json({ token: id });
    }

    if (request.method === "POST" && url.pathname === "/login") {
      const { email, password } = await request.json();
      const user = await env.DB.prepare("SELECT id, password_hash, salt FROM users WHERE email = ?").bind(email).first();
      if (!user) return new Response("Credenciais inválidas", { status: 401 });
      const hash = await hashPassword(password, user.salt);
      if (hash !== user.password_hash) return new Response("Credenciais inválidas", { status: 401 });
      return Response.json({ token: user.id });
    }

    const userId = request.headers.get("Authorization")?.replace("Bearer ", "");
    if (!userId) return new Response("Não autorizado", { status: 401 });

    if (request.method === "PUT" && url.pathname === "/backup") {
      const body = await request.text();
      await env.DB.prepare(
        "INSERT INTO backups (user_id, payload_json, updated_at) VALUES (?, ?, ?) ON CONFLICT(user_id) DO UPDATE SET payload_json = excluded.payload_json, updated_at = excluded.updated_at"
      ).bind(userId, body, Date.now()).run();
      return new Response("OK");
    }

    if (request.method === "GET" && url.pathname === "/backup") {
      const row = await env.DB.prepare("SELECT payload_json FROM backups WHERE user_id = ?").bind(userId).first();
      if (!row) return new Response("Sem backup", { status: 404 });
      return new Response(row.payload_json, { headers: { "Content-Type": "application/json" } });
    }

    return new Response("Not found", { status: 404 });
  },
};

async function hashPassword(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: new TextEncoder().encode(salt), iterations: 100000, hash: "SHA-256" },
    key,
    256
  );
  return Array.from(new Uint8Array(bits)).map((b) => b.toString(16).padStart(2, "0")).join("");
}
