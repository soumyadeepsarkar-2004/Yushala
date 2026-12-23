const assert = require("assert");

const BASE = "http://127.0.0.1:8787";

async function req(method, path, body, token) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined
  });
  const data = await res.json();
  return { status: res.status, data };
}

(async () => {
  const h = await req("GET", "/api/health");
  assert.strictEqual(h.status, 200);
  assert.strictEqual(h.data.status, "ok");

  const comm = await req("GET", "/api/community/items");
  assert.strictEqual(comm.status, 200);
  assert.ok(comm.data.items.length >= 4);

  const email = `riyaz_${Date.now()}@example.com`;
  const reg = await req("POST", "/api/auth/register", { email, password: "secret", displayName: "Tester" });
  assert.strictEqual(reg.status, 201);
  const token = reg.data.token;
  assert.ok(token);

  const bak = await req("POST", "/api/backup", {
    sessions: [{ id: "s1", name: "Morning Yaman", bpm: 112 }],
    customRagas: [{ id: "r1", name: "Custom Yaman" }],
    customLoops: [{ id: "l1", name: "Teentaal Fill" }],
    preferences: { a4Hz: 432 }
  }, token);
  assert.strictEqual(bak.status, 200);
  assert.strictEqual(bak.data.ok, true);

  const restore = await req("GET", "/api/backup/latest", null, token);
  assert.strictEqual(restore.status, 200);
  assert.strictEqual(restore.data.sessions.length, 1);
  assert.strictEqual(restore.data.preferences.a4Hz, 432);

  console.log("ALL YUSHALA BACKEND TESTS PASSED");
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
