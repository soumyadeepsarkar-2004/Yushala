/**
 * Yushala Cloud Backend — zero-dependency Node.js REST API.
 * Features:
 *  - Auth: /api/auth/register, /api/auth/login (scrypt hashed passwords + signed bearer tokens)
 *  - Sessions: GET/POST /api/sessions, DELETE /api/sessions/:id
 *  - Custom Ragas: GET/POST /api/ragas
 *  - Custom Loops: GET/POST /api/loops
 *  - Community Cloud Library: GET/POST /api/community/items
 *  - Backup & Restore: POST /api/backup, GET /api/backup/latest
 *  - Health: GET /api/health
 */
const http = require("http");
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const zlib = require("zlib");

const PORT = Number(process.env.PORT || 8787);
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, "data");
const DB_FILE = path.join(DATA_DIR, "yushala-db.json");
const TOKEN_SECRET = process.env.TOKEN_SECRET || crypto.createHash("sha256").update("yushala-local-secret-" + __dirname).digest("hex");
const SUPABASE_URL = (process.env.SUPABASE_URL || "").replace(/\/+$/, "");
const SUPABASE_SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || "";
const USE_SUPABASE = Boolean(SUPABASE_URL && SUPABASE_SERVICE_ROLE_KEY);
const UPSTASH_REDIS_REST_URL = (process.env.UPSTASH_REDIS_REST_URL || "").replace(/\/+$/, "");
const UPSTASH_REDIS_REST_TOKEN = process.env.UPSTASH_REDIS_REST_TOKEN || "";
const USE_REDIS = Boolean(UPSTASH_REDIS_REST_URL && UPSTASH_REDIS_REST_TOKEN);
const ADMIN_EMAILS = new Set(
  String(process.env.ADMIN_EMAILS || "")
    .split(",")
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean)
);
const ALLOWED_ORIGINS = new Set([
  "https://yushala.vercel.app",
  "https://soumyadeepsarkar-2004.github.io",
  "http://localhost:3000",
  "http://127.0.0.1:3000",
  ...String(process.env.CORS_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean)
]);
const SUPABASE_TIMEOUT_MS = Number(process.env.SUPABASE_TIMEOUT_MS || 8000);
const CIRCUIT_FAILURE_THRESHOLD = 5;
const CIRCUIT_COOLDOWN_MS = 30 * 1000;

function log(level, msg, fields = {}) {
  console.log(JSON.stringify({ ts: new Date().toISOString(), level, msg, ...fields }));
}

// Rolling latency ring buffer for p50/p95/p99
const latencySamples = [];
const MAX_LATENCY_SAMPLES = 512;
function recordLatency(ms) {
  latencySamples.push(ms);
  if (latencySamples.length > MAX_LATENCY_SAMPLES) latencySamples.shift();
}
function getLatencyStats() {
  if (latencySamples.length === 0) return { p50: 0, p95: 0, p99: 0, samples: 0 };
  const sorted = [...latencySamples].sort((a, b) => a - b);
  const pick = (p) => sorted[Math.min(sorted.length - 1, Math.floor(p * sorted.length))];
  return {
    p50: Number(pick(0.5).toFixed(1)),
    p95: Number(pick(0.95).toFixed(1)),
    p99: Number(pick(0.99).toFixed(1)),
    samples: sorted.length
  };
}

// In-memory TTL cache + optional Upstash Redis REST adapter
const memCache = new Map();
async function cacheGet(key) {
  const local = memCache.get(key);
  if (local && local.expiresAt > Date.now()) return local.value;
  if (local) memCache.delete(key);
  if (!USE_REDIS) return null;
  try {
    const res = await fetch(`${UPSTASH_REDIS_REST_URL}/get/${encodeURIComponent(key)}`, {
      headers: { Authorization: `Bearer ${UPSTASH_REDIS_REST_TOKEN}` }
    });
    if (!res.ok) return null;
    const json = await res.json();
    if (!json?.result) return null;
    const parsed = JSON.parse(json.result);
    memCache.set(key, { value: parsed, expiresAt: Date.now() + 15000 });
    return parsed;
  } catch {
    return null;
  }
}
async function cacheSet(key, value, ttlSec = 30) {
  memCache.set(key, { value, expiresAt: Date.now() + ttlSec * 1000 });
  if (!USE_REDIS) return;
  try {
    await fetch(`${UPSTASH_REDIS_REST_URL}/setex/${encodeURIComponent(key)}/${ttlSec}/${encodeURIComponent(JSON.stringify(value))}`, {
      method: "POST",
      headers: { Authorization: `Bearer ${UPSTASH_REDIS_REST_TOKEN}` }
    });
  } catch {
    // non-fatal
  }
}
async function cacheDel(key) {
  memCache.delete(key);
  if (!USE_REDIS) return;
  try {
    await fetch(`${UPSTASH_REDIS_REST_URL}/del/${encodeURIComponent(key)}`, {
      method: "POST",
      headers: { Authorization: `Bearer ${UPSTASH_REDIS_REST_TOKEN}` }
    });
  } catch {
    // non-fatal
  }
}

// Sliding-window rate limiter (per IP + bucket)
const rateBuckets = new Map();
function checkRateLimit(ip, bucket, limit, windowMs = 60 * 1000) {
  if (process.env.RATE_LIMIT_ENABLED === "0") return { allowed: true, retryAfter: 0 };
  const now = Date.now();
  const key = `${bucket}:${ip}`;
  const arr = (rateBuckets.get(key) || []).filter((t) => now - t < windowMs);
  if (arr.length >= limit) {
    const retryAfter = Math.max(1, Math.ceil((windowMs - (now - arr[0])) / 1000));
    return { allowed: false, retryAfter };
  }
  arr.push(now);
  rateBuckets.set(key, arr);
  if (rateBuckets.size > 5000) {
    for (const [k, v] of rateBuckets) {
      if (v.length === 0 || now - v[v.length - 1] > windowMs) rateBuckets.delete(k);
    }
  }
  return { allowed: true, retryAfter: 0 };
}

// Idempotency-Key deduplication cache (5 min TTL)
const idempotencyCache = new Map();
const IDEMPOTENCY_TTL_MS = 5 * 60 * 1000;
function getIdempotent(key) {
  if (!key) return null;
  const entry = idempotencyCache.get(key);
  if (!entry) return null;
  if (Date.now() > entry.expiresAt) {
    idempotencyCache.delete(key);
    return null;
  }
  return entry;
}
function setIdempotent(key, status, body) {
  if (!key) return;
  idempotencyCache.set(key, { status, body, expiresAt: Date.now() + IDEMPOTENCY_TTL_MS });
  if (idempotencyCache.size > 1000) {
    const now = Date.now();
    for (const [k, v] of idempotencyCache) {
      if (now > v.expiresAt) idempotencyCache.delete(k);
    }
  }
}

// Supabase circuit breaker
let sbFailures = 0;
let sbCircuitOpenedAt = 0;
function sbCircuitState() {
  if (sbFailures < CIRCUIT_FAILURE_THRESHOLD) return "closed";
  if (Date.now() - sbCircuitOpenedAt >= CIRCUIT_COOLDOWN_MS) return "half_open";
  return "open";
}

async function sbFetch(tablePath, options = {}) {
  if (!USE_SUPABASE) return null;
  const state = sbCircuitState();
  if (state === "open") {
    throw new Error("Supabase circuit breaker open — retrying shortly");
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), SUPABASE_TIMEOUT_MS);
  try {
    const res = await fetch(`${SUPABASE_URL}/rest/v1/${tablePath}`, {
      ...options,
      signal: controller.signal,
      headers: {
        apikey: SUPABASE_SERVICE_ROLE_KEY,
        Authorization: `Bearer ${SUPABASE_SERVICE_ROLE_KEY}`,
        "Content-Type": "application/json",
        Prefer: options.prefer || "return=representation",
        ...(options.headers || {})
      }
    });
    if (!res.ok) {
      const text = await res.text().catch(() => "");
      throw new Error(`Supabase ${tablePath} HTTP ${res.status}: ${text}`);
    }
    sbFailures = 0;
    sbCircuitOpenedAt = 0;
    const text = await res.text();
    return text ? JSON.parse(text) : null;
  } catch (err) {
    sbFailures += 1;
    if (sbFailures >= CIRCUIT_FAILURE_THRESHOLD && sbCircuitOpenedAt === 0) {
      sbCircuitOpenedAt = Date.now();
      log("warn", "supabase_circuit_open", { failures: sbFailures, err: err.message });
    }
    throw err;
  } finally {
    clearTimeout(timer);
  }
}

async function sbUpsert(table, row, onConflict) {
  if (!USE_SUPABASE) return;
  const q = onConflict ? `${table}?on_conflict=${encodeURIComponent(onConflict)}` : table;
  await sbFetch(q, {
    method: "POST",
    prefer: "resolution=merge-duplicates,return=minimal",
    body: JSON.stringify(row)
  });
}

async function sbDelete(table, filterQuery) {
  if (!USE_SUPABASE) return;
  await sbFetch(`${table}?${filterQuery}`, {
    method: "DELETE",
    prefer: "return=minimal"
  });
}

let lastSupabasePingAt = null;
let lastSupabasePingStatus = USE_SUPABASE ? "pending" : "disabled";
const SUPABASE_PING_INTERVAL_MS = 5 * 60 * 1000;

async function pingSupabase(force = false) {
  if (!USE_SUPABASE) return "disabled";
  const now = Date.now();
  if (!force && lastSupabasePingAt && now - Date.parse(lastSupabasePingAt) < SUPABASE_PING_INTERVAL_MS) {
    return lastSupabasePingStatus;
  }
  try {
    await sbFetch("yushala_community_items?select=id&limit=1", { method: "GET" });
    lastSupabasePingAt = new Date(now).toISOString();
    lastSupabasePingStatus = "ok";
    return "ok";
  } catch (err) {
    lastSupabasePingAt = new Date(now).toISOString();
    lastSupabasePingStatus = "error";
    console.error("Supabase keep-alive ping failed:", err.message);
    return "error";
  }
}

async function hydrateFromSupabase() {
  if (!USE_SUPABASE) return;
  try {
    const users = await sbFetch("yushala_users?select=email,display_name,password_salt,password_hash,created_at");
    if (Array.isArray(users)) {
      for (const u of users) {
        db.users[u.email] = {
          email: u.email,
          displayName: u.display_name,
          salt: u.password_salt,
          hash: u.password_hash,
          createdAt: u.created_at
        };
      }
    }
    const community = await sbFetch("yushala_community_items?select=id,author,name,item_type,payload,published_at&order=published_at.desc&limit=200");
    if (Array.isArray(community) && community.length > 0) {
      db.community = community.map((c) => ({
        ...(c.payload || {}),
        id: c.id,
        author: c.author,
        name: c.name,
        type: c.item_type,
        publishedAt: c.published_at
      }));
    }
    saveDb(db);
    console.log(`Hydrated from Supabase (${Object.keys(db.users).length} users, ${db.community.length} community items)`);
  } catch (err) {
    console.error("Supabase hydrate warning (continuing with local cache):", err.message);
  }
}

if (!fs.existsSync(DATA_DIR)) {
  fs.mkdirSync(DATA_DIR, { recursive: true });
}

const DEFAULT_COMMUNITY = [
  {
    id: "comm_teentaal_vilambit_classic",
    type: "session",
    name: "Concert Teentaal Vilambit (48 BPM)",
    author: "Yushala Community",
    pitch: "C_SHARP_3",
    ragaId: "yaman",
    taalId: "teentaal",
    bpm: 48,
    tempoFamily: "VILAMBIT",
    a4Hz: 440,
    fineTuneCents: 0
  },
  {
    id: "comm_bhairav_dawn",
    type: "session",
    name: "Dawn Bhairav Riyaz (84 BPM)",
    author: "Yushala Community",
    pitch: "C3",
    ragaId: "bhairav",
    taalId: "ektaal",
    bpm: 84,
    tempoFamily: "MADHYA_VILAMBIT",
    a4Hz: 440,
    fineTuneCents: 0
  },
  {
    id: "comm_darbari_midnight",
    type: "session",
    name: "Midnight Darbari Alap (60 BPM)",
    author: "Yushala Community",
    pitch: "D3",
    ragaId: "darbari",
    taalId: "tilwada",
    bpm: 60,
    tempoFamily: "VILAMBIT",
    a4Hz: 432,
    fineTuneCents: 0
  },
  {
    id: "comm_malkauns_jhap",
    type: "session",
    name: "Malkauns Jhaptaal Groove (108 BPM)",
    author: "Yushala Community",
    pitch: "D_SHARP_3",
    ragaId: "malkauns",
    taalId: "jhaptaal",
    bpm: 108,
    tempoFamily: "MADHYA",
    a4Hz: 440,
    fineTuneCents: 0
  }
];

const DEFAULT_SAMPLE_PACKS = [
  {
    id: "core-naad-tabla-tanpura-v1",
    name: "Core Tabla, Tanpura & Manjeera",
    instrument: "tabla, tanpura, manjeera",
    bundled: true,
    format: "wav",
    sizeBytes: 2390000,
    contributor: "Oormi Creations and Contributors (naad)",
    creditUrl: "https://github.com/oormicreations/naad",
    license: "MIT",
    notes: "Bundled inside the Android APK. 29 mono 44.1 kHz acoustic recordings."
  },
  {
    id: "core-harmonium-reeds-v1",
    name: "Indian Harmonium Anchor Reeds (G2–F4)",
    instrument: "harmonium",
    bundled: true,
    format: "wav",
    sizeBytes: 635300,
    contributor: "rtalwar26 / Vadims Maksimovs (harmonium-companion)",
    creditUrl: "https://github.com/ledlaux/harmonium-companion",
    license: "ISC / MIT",
    notes: "Bundled inside the Android APK. 6 real anchor reeds spaced within +/-2.5 semitones."
  },
  {
    id: "tanpura-swarmandal-cc0-v1",
    name: "Swar Sangam Tanpura & Swarmandal (C#3 / G#2 / A#2)",
    instrument: "tanpura, swarmandal",
    bundled: false,
    format: "ogg",
    sizeBytes: 267391,
    contributor: "luckylittleraven (Freesound)",
    creditUrl: "https://freesound.org/people/luckylittleraven/",
    license: "CC0-1.0",
    notes: "On-demand Ogg Vorbis pack (5 samples: C#3, G#2, A#2 Tanpura plucks + 2 Swarmandal strums).",
    downloadUrl: "https://github.com/soumyadeepsarkar-2004/Yushala/releases/download/pack-tanpura-swarmandal-cc0-v1/tanpura-swarmandal-cc0-v1.zip",
    sha256: "35762f9698d4d90b348c95534d2ed79f8ba1fd73ecc144a550603e8a0040eeb0"
  }
];

function loadDb() {
  try {
    if (fs.existsSync(DB_FILE)) {
      const parsed = JSON.parse(fs.readFileSync(DB_FILE, "utf8"));
      if (!Array.isArray(parsed.sampleSubmissions)) parsed.sampleSubmissions = [];
      return parsed;
    }
  } catch (err) {
    console.error("Failed reading DB, resetting:", err.message);
  }
  return {
    users: {},
    sessions: {},
    ragas: {},
    loops: {},
    backups: {},
    community: DEFAULT_COMMUNITY,
    sampleSubmissions: []
  };
}

function saveDb(db) {
  const tmp = DB_FILE + ".tmp";
  fs.writeFileSync(tmp, JSON.stringify(db, null, 2), "utf8");
  fs.renameSync(tmp, DB_FILE);
}

let db = loadDb();

function hashPassword(password, salt) {
  return crypto.scryptSync(password, salt, 64).toString("hex");
}

function signToken(email) {
  const payload = Buffer.from(JSON.stringify({ email, iat: Date.now() })).toString("base64url");
  const sig = crypto.createHmac("sha256", TOKEN_SECRET).update(payload).digest("base64url");
  return `${payload}.${sig}`;
}

async function verifyToken(authHeader) {
  if (!authHeader || !authHeader.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7).trim();
  const parts = token.split(".");
  if (parts.length === 2) {
    const [payload, sig] = parts;
    const expected = crypto.createHmac("sha256", TOKEN_SECRET).update(payload).digest("base64url");
    if (sig.length === expected.length && crypto.timingSafeEqual(Buffer.from(sig), Buffer.from(expected))) {
      try {
        const parsed = JSON.parse(Buffer.from(payload, "base64url").toString("utf8"));
        if (parsed.email && db.users[parsed.email]) return parsed.email;
      } catch {
        // fall through
      }
    }
  }
  // Fallback: verify Supabase Auth JWT (3-part token) against /auth/v1/user
  if (parts.length === 3 && USE_SUPABASE) {
    try {
      const resp = await fetch(`${SUPABASE_URL}/auth/v1/user`, {
        headers: {
          apikey: SUPABASE_SERVICE_ROLE_KEY,
          Authorization: `Bearer ${token}`
        }
      });
      if (resp.ok) {
        const user = await resp.json();
        const email = String(user.email || "").trim().toLowerCase();
        if (email) {
          if (!db.users[email]) {
            const displayName = user.user_metadata?.display_name || email.split("@")[0] || "Musician";
            db.users[email] = { email, displayName, salt: "supabase-auth", hash: "external", createdAt: new Date().toISOString() };
            saveDb(db);
            await sbUpsert("yushala_users", {
              email,
              display_name: displayName,
              password_salt: "supabase-auth",
              password_hash: "external",
              created_at: db.users[email].createdAt
            }, "email").catch(() => {});
          }
          return email;
        }
      }
    } catch {
      return null;
    }
  }
  return null;
}

function parseCookie(cookieHeader, name) {
  if (!cookieHeader) return null;
  const parts = String(cookieHeader).split(";");
  for (const part of parts) {
    const [k, ...rest] = part.trim().split("=");
    if (k === name) return decodeURIComponent(rest.join("="));
  }
  return null;
}

function getAuthHeader(req) {
  if (req.headers.authorization) return req.headers.authorization;
  const cookieToken = parseCookie(req.headers.cookie, "yushala_token");
  return cookieToken ? `Bearer ${cookieToken}` : null;
}

function sendJson(res, status, obj, req = null, extraHeaders = {}) {
  const raw = Buffer.from(JSON.stringify(obj), "utf8");
  const origin = req?.headers?.origin;
  const headers = {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, Idempotency-Key, X-Request-Id",
    "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
    "Access-Control-Expose-Headers": "X-Request-Id, Retry-After",
    "X-Content-Type-Options": "nosniff",
    "Vary": "Origin, Accept-Encoding",
    ...extraHeaders
  };
  if (origin && ALLOWED_ORIGINS.has(origin)) {
    headers["Access-Control-Allow-Origin"] = origin;
    headers["Access-Control-Allow-Credentials"] = "true";
  } else if (!origin) {
    headers["Access-Control-Allow-Origin"] = "https://yushala.vercel.app";
  }
  const acceptEnc = String(req?.headers?.["accept-encoding"] || "");
  if (raw.length > 1024 && /\bbr\b/i.test(acceptEnc)) {
    zlib.brotliCompress(raw, (err, compressed) => {
      if (err) {
        res.writeHead(status, headers);
        return res.end(raw);
      }
      headers["Content-Encoding"] = "br";
      res.writeHead(status, headers);
      res.end(compressed);
    });
    return;
  }
  if (raw.length > 1024 && /\bgzip\b/i.test(acceptEnc)) {
    zlib.gzip(raw, (err, compressed) => {
      if (err) {
        res.writeHead(status, headers);
        return res.end(raw);
      }
      headers["Content-Encoding"] = "gzip";
      res.writeHead(status, headers);
      res.end(compressed);
    });
    return;
  }
  res.writeHead(status, headers);
  res.end(raw);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    req.on("data", (chunk) => {
      raw += chunk;
      if (raw.length > 5 * 1024 * 1024) {
        reject(new Error("Payload too large"));
        req.destroy();
      }
    });
    req.on("end", () => {
      if (!raw) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error("Invalid JSON"));
      }
    });
    req.on("error", reject);
  });
}

const server = http.createServer(async (req, res) => {
  const reqStart = process.hrtime.bigint();
  const reqId = String(req.headers["x-request-id"] || crypto.randomUUID());
  res.setHeader("X-Request-Id", reqId);
  res.on("finish", () => {
    const ms = Number(process.hrtime.bigint() - reqStart) / 1e6;
    recordLatency(ms);
    if (req.method !== "OPTIONS") {
      log("info", "http_request", { reqId, method: req.method, path: (req.url || "").split("?")[0], status: res.statusCode, ms: Number(ms.toFixed(1)) });
    }
  });

  if (req.method === "OPTIONS") {
    return sendJson(res, 204, {}, req);
  }
  const url = new URL(req.url, `http://localhost:${PORT}`);
  const pathname = url.pathname;
  const clientIp = String(req.headers["x-forwarded-for"] || req.socket.remoteAddress || "unknown").split(",")[0].trim();

  // Rate limit by route bucket
  const isAuth = pathname.startsWith("/api/auth/");
  const isSub = pathname === "/api/sample-submissions";
  const rl = checkRateLimit(clientIp, isAuth ? "auth" : isSub ? "sub" : "gen", isAuth ? 15 : isSub ? 8 : 120);
  if (!rl.allowed) {
    return sendJson(res, 429, { error: "Too many requests. Please slow down." }, req, { "Retry-After": String(rl.retryAfter) });
  }

  try {
    if (req.method === "GET" && pathname === "/api/health") {
      const forceDbPing = url.searchParams.get("db") === "1";
      const supabasePing = await pingSupabase(forceDbPing);
      return sendJson(res, 200, {
        status: "ok",
        service: "yushala-cloud-backend",
        storage: USE_SUPABASE ? "supabase" : "json",
        cache: USE_REDIS ? "upstash-redis" : "memory",
        supabasePing,
        supabaseCircuit: sbCircuitState(),
        lastSupabasePingAt,
        latencyMs: getLatencyStats(),
        uptimeSec: Math.round(process.uptime()),
        users: Object.keys(db.users).length,
        communityItems: db.community.length
      }, req);
    }

    if (req.method === "POST" && pathname === "/api/auth/register") {
      const body = await readBody(req);
      const email = String(body.email || "").trim().toLowerCase();
      const password = String(body.password || "");
      const displayName = String(body.displayName || email.split("@")[0] || "Musician");
      if (!email || !email.includes("@") || password.length < 4) {
        return sendJson(res, 400, { error: "Provide a valid email and password (4+ chars)." }, req);
      }
      if (db.users[email]) {
        return sendJson(res, 409, { error: "Account already exists." }, req);
      }
      const salt = crypto.randomBytes(16).toString("hex");
      const hash = hashPassword(password, salt);
      const createdAt = new Date().toISOString();
      db.users[email] = { email, displayName, salt, hash, createdAt };
      db.sessions[email] = [];
      db.ragas[email] = [];
      db.loops[email] = [];
      saveDb(db);
      await sbUpsert("yushala_users", {
        email,
        display_name: displayName,
        password_salt: salt,
        password_hash: hash,
        created_at: createdAt
      }, "email").catch((e) => log("error", "supabase_user_upsert", { err: e.message }));
      const token = signToken(email);
      const secureCookie = `yushala_token=${encodeURIComponent(token)}; HttpOnly; SameSite=Lax; Path=/; Max-Age=2592000${process.env.NODE_ENV === "production" ? "; Secure" : ""}`;
      return sendJson(res, 201, { token, email, displayName }, req, { "Set-Cookie": secureCookie });
    }

    if (req.method === "POST" && pathname === "/api/auth/login") {
      const body = await readBody(req);
      const email = String(body.email || "").trim().toLowerCase();
      const password = String(body.password || "");
      const user = db.users[email];
      if (!user || hashPassword(password, user.salt) !== user.hash) {
        return sendJson(res, 401, { error: "Invalid email or password." }, req);
      }
      const token = signToken(email);
      const secureCookie = `yushala_token=${encodeURIComponent(token)}; HttpOnly; SameSite=Lax; Path=/; Max-Age=2592000${process.env.NODE_ENV === "production" ? "; Secure" : ""}`;
      return sendJson(res, 200, { token, email, displayName: user.displayName }, req, { "Set-Cookie": secureCookie });
    }

    if (req.method === "GET" && pathname === "/api/community/items") {
      const page = Math.max(1, Number(url.searchParams.get("page") || 1) || 1);
      const rawLimit = Number(url.searchParams.get("limit") || 0);
      const cached = await cacheGet("community:items");
      const allItems = Array.isArray(cached) ? cached : db.community;
      if (!cached) await cacheSet("community:items", allItems, 30);
      const limit = rawLimit > 0 ? Math.min(200, Math.max(1, rawLimit)) : allItems.length || 1;
      const start = (page - 1) * limit;
      const items = allItems.slice(start, start + limit);
      return sendJson(res, 200, { items, page, limit, total: allItems.length, totalPages: Math.max(1, Math.ceil(allItems.length / limit)) }, req);
    }

    if (req.method === "GET" && pathname === "/api/packs") {
      const cached = await cacheGet("packs:list");
      const packs = Array.isArray(cached) ? cached : DEFAULT_SAMPLE_PACKS;
      if (!cached) await cacheSet("packs:list", packs, 60);
      return sendJson(res, 200, { packs }, req);
    }

    if (req.method === "POST" && pathname === "/api/sample-submissions") {
      const idemKey = String(req.headers["idempotency-key"] || "").trim();
      const prev = getIdempotent(idemKey ? `sub:${idemKey}` : "");
      if (prev) return sendJson(res, prev.status, { ...prev.body, idempotentReplay: true }, req);
      const body = await readBody(req);
      const contributorName = String(body.contributorName || "").trim().slice(0, 120);
      const contributorLink = String(body.contributorLink || "").trim().slice(0, 300);
      const contactEmail = String(body.contactEmail || "").trim().slice(0, 180);
      const instrument = String(body.instrument || "").trim().toLowerCase();
      const pitchLabel = String(body.pitchLabel || "").trim().slice(0, 60);
      const recordingUrl = String(body.recordingUrl || "").trim().slice(0, 500);
      const license = String(body.license || "CC-BY-4.0").trim().slice(0, 40);
      const notes = String(body.notes || "").trim().slice(0, 1000);

      const allowedInstruments = new Set(["tanpura", "tabla", "harmonium", "swarmandal", "manjeera", "other"]);
      if (!contributorName) {
        return sendJson(res, 400, { error: "Contributor name is required." }, req);
      }
      if (!allowedInstruments.has(instrument)) {
        return sendJson(res, 400, { error: "Choose a valid instrument." }, req);
      }
      if (!/^https?:\/\/\S+/i.test(recordingUrl)) {
        return sendJson(res, 400, { error: "Provide an https:// link to your recording folder or file (Drive, GitHub, Dropbox, or Archive.org)." }, req);
      }

      const submission = {
        id: `sub_${crypto.randomUUID()}`,
        contributorName,
        contributorLink,
        contactEmail,
        instrument,
        pitchLabel,
        recordingUrl,
        license,
        notes,
        status: "pending_review",
        submittedAt: new Date().toISOString()
      };
      db.sampleSubmissions = Array.isArray(db.sampleSubmissions) ? db.sampleSubmissions : [];
      db.sampleSubmissions.unshift(submission);
      if (db.sampleSubmissions.length > 500) db.sampleSubmissions.length = 500;
      saveDb(db);
      await sbUpsert("yushala_sample_submissions", {
        id: submission.id,
        contributor_name: submission.contributorName,
        contributor_link: submission.contributorLink,
        contact_email: submission.contactEmail,
        instrument: submission.instrument,
        pitch_label: submission.pitchLabel,
        recording_url: submission.recordingUrl,
        license: submission.license,
        notes: submission.notes,
        status: submission.status,
        submitted_at: submission.submittedAt
      }, "id").catch((e) => log("error", "supabase_submission_upsert", { err: e.message }));
      const respBody = { ok: true, id: submission.id, status: submission.status };
      setIdempotent(idemKey ? `sub:${idemKey}` : "", 201, respBody);
      return sendJson(res, 201, respBody, req);
    }

    // Authenticated routes (Bearer header OR HttpOnly cookie)
    const userEmail = await verifyToken(getAuthHeader(req));
    if (!userEmail) {
      return sendJson(res, 401, { error: "Authentication required. Sign in first." }, req);
    }

    if (req.method === "GET" && pathname === "/api/admin/sample-submissions") {
      if (!ADMIN_EMAILS.has(userEmail.toLowerCase())) {
        return sendJson(res, 403, { error: "Admin role required." }, req);
      }
      return sendJson(res, 200, { submissions: db.sampleSubmissions || [] }, req);
    }

    if (req.method === "GET" && pathname === "/api/sessions") {
      return sendJson(res, 200, { sessions: db.sessions[userEmail] || [] }, req);
    }

    if (req.method === "POST" && pathname === "/api/sessions") {
      const body = await readBody(req);
      const id = body.id || `sess_${crypto.randomUUID()}`;
      const list = (db.sessions[userEmail] || []).filter((s) => s.id !== id);
      const saved = { ...body, id, updatedAt: new Date().toISOString() };
      list.push(saved);
      db.sessions[userEmail] = list;
      saveDb(db);
      await sbUpsert("yushala_sessions", {
        id,
        user_email: userEmail,
        name: String(saved.name || "Untitled Session"),
        pitch: String(saved.pitch || "C_SHARP_3"),
        raga_id: String(saved.ragaId || "yaman"),
        taal_id: String(saved.taalId || "teentaal"),
        bpm: Number(saved.bpm || 112),
        tempo_family: String(saved.tempoFamily || "MADHYA"),
        a4_hz: Number(saved.a4Hz || 440.0),
        fine_tune_cents: Number(saved.fineTuneCents || 0),
        updated_at: saved.updatedAt
      }, "id").catch((e) => log("error", "supabase_session_upsert", { err: e.message }));
      return sendJson(res, 200, { session: saved }, req);
    }

    if (req.method === "DELETE" && pathname.startsWith("/api/sessions/")) {
      const id = decodeURIComponent(pathname.slice("/api/sessions/".length));
      db.sessions[userEmail] = (db.sessions[userEmail] || []).filter((s) => s.id !== id);
      saveDb(db);
      await sbDelete("yushala_sessions", `id=eq.${encodeURIComponent(id)}&user_email=eq.${encodeURIComponent(userEmail)}`)
        .catch((e) => log("error", "supabase_session_delete", { err: e.message }));
      return sendJson(res, 200, { deleted: id }, req);
    }

    if (req.method === "GET" && pathname === "/api/ragas") {
      return sendJson(res, 200, { ragas: db.ragas[userEmail] || [] }, req);
    }

    if (req.method === "POST" && pathname === "/api/ragas") {
      const body = await readBody(req);
      const id = body.id || `raga_${crypto.randomUUID()}`;
      const list = (db.ragas[userEmail] || []).filter((r) => r.id !== id);
      const saved = { ...body, id, isCustom: true, updatedAt: new Date().toISOString() };
      list.push(saved);
      db.ragas[userEmail] = list;
      saveDb(db);
      await sbUpsert("yushala_custom_ragas", {
        id,
        user_email: userEmail,
        name: String(saved.name || "Custom Raga"),
        payload: saved,
        updated_at: saved.updatedAt
      }, "id").catch((e) => log("error", "supabase_raga_upsert", { err: e.message }));
      return sendJson(res, 200, { raga: saved }, req);
    }

    if (req.method === "GET" && pathname === "/api/loops") {
      return sendJson(res, 200, { loops: db.loops[userEmail] || [] }, req);
    }

    if (req.method === "POST" && pathname === "/api/loops") {
      const body = await readBody(req);
      const id = body.id || `loop_${crypto.randomUUID()}`;
      const list = (db.loops[userEmail] || []).filter((l) => l.id !== id);
      const saved = { ...body, id, updatedAt: new Date().toISOString() };
      list.push(saved);
      db.loops[userEmail] = list;
      saveDb(db);
      await sbUpsert("yushala_custom_loops", {
        id,
        user_email: userEmail,
        name: String(saved.name || "Custom Loop"),
        instrument: String(saved.instrument || "TABLA"),
        events: saved.events || [],
        updated_at: saved.updatedAt
      }, "id").catch((e) => log("error", "supabase_loop_upsert", { err: e.message }));
      return sendJson(res, 200, { loop: saved }, req);
    }

    if (req.method === "POST" && pathname === "/api/community/items") {
      const idemKey = String(req.headers["idempotency-key"] || "").trim();
      const prev = getIdempotent(idemKey ? `comm:${userEmail}:${idemKey}` : "");
      if (prev) return sendJson(res, prev.status, { ...prev.body, idempotentReplay: true }, req);
      const body = await readBody(req);
      const item = {
        ...body,
        id: body.id || `comm_${crypto.randomUUID()}`,
        author: db.users[userEmail].displayName,
        publishedAt: new Date().toISOString()
      };
      db.community.unshift(item);
      if (db.community.length > 200) db.community.length = 200;
      saveDb(db);
      await cacheDel("community:items");
      await sbUpsert("yushala_community_items", {
        id: item.id,
        author: item.author,
        name: String(item.name || "Shared Item"),
        item_type: String(item.type || "session"),
        payload: item,
        published_at: item.publishedAt
      }, "id").catch((e) => log("error", "supabase_community_upsert", { err: e.message }));
      const respBody = { item };
      setIdempotent(idemKey ? `comm:${userEmail}:${idemKey}` : "", 201, respBody);
      return sendJson(res, 201, respBody, req);
    }

    if (req.method === "POST" && pathname === "/api/backup") {
      const idemKey = String(req.headers["idempotency-key"] || "").trim();
      const prev = getIdempotent(idemKey ? `bak:${userEmail}:${idemKey}` : "");
      if (prev) return sendJson(res, prev.status, { ...prev.body, idempotentReplay: true }, req);
      const body = await readBody(req);
      const snapshot = {
        savedAt: new Date().toISOString(),
        sessions: body.sessions || [],
        customRagas: body.customRagas || [],
        customLoops: body.customLoops || [],
        preferences: body.preferences || {}
      };
      db.backups[userEmail] = snapshot;
      db.sessions[userEmail] = snapshot.sessions;
      db.ragas[userEmail] = snapshot.customRagas;
      db.loops[userEmail] = snapshot.customLoops;
      saveDb(db);
      await sbUpsert("yushala_backups", {
        user_email: userEmail,
        snapshot,
        saved_at: snapshot.savedAt
      }, "user_email").catch((e) => log("error", "supabase_backup_upsert", { err: e.message }));
      const respBody = { ok: true, savedAt: snapshot.savedAt };
      setIdempotent(idemKey ? `bak:${userEmail}:${idemKey}` : "", 200, respBody);
      return sendJson(res, 200, respBody, req);
    }

    if (req.method === "GET" && pathname === "/api/backup/latest") {
      let snapshot = db.backups[userEmail];
      if (!snapshot && USE_SUPABASE) {
        try {
          const rows = await sbFetch(`yushala_backups?user_email=eq.${encodeURIComponent(userEmail)}&select=snapshot&limit=1`);
          if (Array.isArray(rows) && rows[0]?.snapshot) {
            snapshot = rows[0].snapshot;
            db.backups[userEmail] = snapshot;
            saveDb(db);
          }
        } catch (e) {
          log("error", "supabase_backup_read", { err: e.message });
        }
      }
      if (!snapshot) return sendJson(res, 404, { error: "No cloud backup found yet." }, req);
      return sendJson(res, 200, snapshot, req);
    }

    return sendJson(res, 404, { error: `Unknown endpoint: ${req.method} ${pathname}` }, req);
  } catch (err) {
    return sendJson(res, 400, { error: err.message || "Bad request" }, req);
  }
});

server.listen(PORT, "0.0.0.0", async () => {
  console.log(`Yushala Cloud Backend listening on http://0.0.0.0:${PORT} (storage: ${USE_SUPABASE ? "supabase" : "json"})`);
  await hydrateFromSupabase();
});
