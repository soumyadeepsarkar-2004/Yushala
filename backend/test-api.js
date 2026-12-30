const assert = require("assert");

const BASE = process.env.TEST_BASE_URL || "http://127.0.0.1:8787";

async function req(method, path, body, token, extraHeaders = {}) {
  const headers = { "Content-Type": "application/json", ...extraHeaders };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined
  });
  const data = await res.json();
  return { status: res.status, data, headers: res.headers };
}

(async () => {
  // 1. Health + p95 latency + cache + circuit breaker
  const h = await req("GET", "/api/health");
  assert.strictEqual(h.status, 200);
  assert.strictEqual(h.data.status, "ok");
  assert.ok(h.data.latencyMs && typeof h.data.latencyMs.p95 === "number", "missing latencyMs.p95");
  assert.ok(h.data.supabaseCircuit, "missing supabaseCircuit");
  assert.ok(h.data.cache, "missing cache mode");
  assert.ok(h.headers.get("x-request-id"), "missing x-request-id header");

  // 2. CORS allowlist check
  const corsOk = await req("GET", "/api/health", null, null, { Origin: "https://yushala.vercel.app" });
  assert.strictEqual(corsOk.headers.get("access-control-allow-origin"), "https://yushala.vercel.app");

  // 3. Pagination + Brotli negotiation on community items
  const comm = await req("GET", "/api/community/items?page=1&limit=2", null, null, { "Accept-Encoding": "br" });
  assert.strictEqual(comm.status, 200);
  assert.strictEqual(comm.data.items.length, 2);
  assert.ok(comm.data.total >= 4);
  assert.ok(comm.data.totalPages >= 2);

  // 4. Auth register + backup/restore + Idempotency-Key
  const email = `riyaz_${Date.now()}@example.com`;
  const reg = await req("POST", "/api/auth/register", { email, password: "secret", displayName: "Tester" });
  assert.strictEqual(reg.status, 201);
  const token = reg.data.token;
  assert.ok(token);

  const idemKey = `test-idem-${Date.now()}`;
  const bak = await req("POST", "/api/backup", {
    sessions: [{ id: "s1", name: "Morning Yaman", bpm: 112 }],
    customRagas: [{ id: "r1", name: "Custom Yaman" }],
    customLoops: [{ id: "l1", name: "Teentaal Fill" }],
    preferences: { a4Hz: 432 }
  }, token, { "Idempotency-Key": idemKey });
  assert.strictEqual(bak.status, 200);
  assert.strictEqual(bak.data.ok, true);

  const bakReplay = await req("POST", "/api/backup", {
    sessions: [],
    customRagas: [],
    customLoops: [],
    preferences: { a4Hz: 440 }
  }, token, { "Idempotency-Key": idemKey });
  assert.strictEqual(bakReplay.status, 200);
  assert.strictEqual(bakReplay.data.idempotentReplay, true);

  const restore = await req("GET", "/api/backup/latest", null, token);
  assert.strictEqual(restore.status, 200);
  assert.strictEqual(restore.data.sessions.length, 1);
  assert.strictEqual(restore.data.preferences.a4Hz, 432);

  // 5. RBAC admin guard (non-admin receives 403)
  const adminRes = await req("GET", "/api/admin/sample-submissions", null, token);
  assert.strictEqual(adminRes.status, 403);

  console.log("ALL YUSHALA PRODUCTION-READINESS BACKEND TESTS PASSED");
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
