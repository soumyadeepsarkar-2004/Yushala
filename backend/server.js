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

const PORT = Number(process.env.PORT || 8787);
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, "data");
const DB_FILE = path.join(DATA_DIR, "yushala-db.json");
const TOKEN_SECRET = process.env.TOKEN_SECRET || crypto.createHash("sha256").update("yushala-local-secret-" + __dirname).digest("hex");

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

function loadDb() {
  try {
    if (fs.existsSync(DB_FILE)) {
      return JSON.parse(fs.readFileSync(DB_FILE, "utf8"));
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
    community: DEFAULT_COMMUNITY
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

function verifyToken(authHeader) {
  if (!authHeader || !authHeader.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 2) return null;
  const [payload, sig] = parts;
  const expected = crypto.createHmac("sha256", TOKEN_SECRET).update(payload).digest("base64url");
  if (!crypto.timingSafeEqual(Buffer.from(sig), Buffer.from(expected))) return null;
  try {
    const parsed = JSON.parse(Buffer.from(payload, "base64url").toString("utf8"));
    return parsed.email && db.users[parsed.email] ? parsed.email : null;
  } catch {
    return null;
  }
}

function sendJson(res, status, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS"
  });
  res.end(body);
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
  if (req.method === "OPTIONS") {
    return sendJson(res, 204, {});
  }
  const url = new URL(req.url, `http://localhost:${PORT}`);
  const pathname = url.pathname;

  try {
    if (req.method === "GET" && pathname === "/api/health") {
      return sendJson(res, 200, {
        status: "ok",
        service: "yushala-cloud-backend",
        version: "1.0.0",
        users: Object.keys(db.users).length,
        communityItems: db.community.length
      });
    }

    if (req.method === "POST" && pathname === "/api/auth/register") {
      const body = await readBody(req);
      const email = String(body.email || "").trim().toLowerCase();
      const password = String(body.password || "");
      const displayName = String(body.displayName || email.split("@")[0] || "Musician");
      if (!email || !email.includes("@") || password.length < 4) {
        return sendJson(res, 400, { error: "Provide a valid email and password (4+ chars)." });
      }
      if (db.users[email]) {
        return sendJson(res, 409, { error: "Account already exists." });
      }
      const salt = crypto.randomBytes(16).toString("hex");
      db.users[email] = { email, displayName, salt, hash: hashPassword(password, salt), createdAt: new Date().toISOString() };
      db.sessions[email] = [];
      db.ragas[email] = [];
      db.loops[email] = [];
      saveDb(db);
      return sendJson(res, 201, { token: signToken(email), email, displayName });
    }

    if (req.method === "POST" && pathname === "/api/auth/login") {
      const body = await readBody(req);
      const email = String(body.email || "").trim().toLowerCase();
      const password = String(body.password || "");
      const user = db.users[email];
      if (!user || hashPassword(password, user.salt) !== user.hash) {
        return sendJson(res, 401, { error: "Invalid email or password." });
      }
      return sendJson(res, 200, { token: signToken(email), email, displayName: user.displayName });
    }

    if (req.method === "GET" && pathname === "/api/community/items") {
      return sendJson(res, 200, { items: db.community });
    }

    // Authenticated routes
    const userEmail = verifyToken(req.headers.authorization);
    if (!userEmail) {
      return sendJson(res, 401, { error: "Authentication required. Sign in first." });
    }

    if (req.method === "GET" && pathname === "/api/sessions") {
      return sendJson(res, 200, { sessions: db.sessions[userEmail] || [] });
    }

    if (req.method === "POST" && pathname === "/api/sessions") {
      const body = await readBody(req);
      const id = body.id || `sess_${crypto.randomUUID()}`;
      const list = (db.sessions[userEmail] || []).filter((s) => s.id !== id);
      const saved = { ...body, id, updatedAt: new Date().toISOString() };
      list.push(saved);
      db.sessions[userEmail] = list;
      saveDb(db);
      return sendJson(res, 200, { session: saved });
    }

    if (req.method === "DELETE" && pathname.startsWith("/api/sessions/")) {
      const id = decodeURIComponent(pathname.slice("/api/sessions/".length));
      db.sessions[userEmail] = (db.sessions[userEmail] || []).filter((s) => s.id !== id);
      saveDb(db);
      return sendJson(res, 200, { deleted: id });
    }

    if (req.method === "GET" && pathname === "/api/ragas") {
      return sendJson(res, 200, { ragas: db.ragas[userEmail] || [] });
    }

    if (req.method === "POST" && pathname === "/api/ragas") {
      const body = await readBody(req);
      const id = body.id || `raga_${crypto.randomUUID()}`;
      const list = (db.ragas[userEmail] || []).filter((r) => r.id !== id);
      const saved = { ...body, id, isCustom: true, updatedAt: new Date().toISOString() };
      list.push(saved);
      db.ragas[userEmail] = list;
      saveDb(db);
      return sendJson(res, 200, { raga: saved });
    }

    if (req.method === "GET" && pathname === "/api/loops") {
      return sendJson(res, 200, { loops: db.loops[userEmail] || [] });
    }

    if (req.method === "POST" && pathname === "/api/loops") {
      const body = await readBody(req);
      const id = body.id || `loop_${crypto.randomUUID()}`;
      const list = (db.loops[userEmail] || []).filter((l) => l.id !== id);
      const saved = { ...body, id, updatedAt: new Date().toISOString() };
      list.push(saved);
      db.loops[userEmail] = list;
      saveDb(db);
      return sendJson(res, 200, { loop: saved });
    }

    if (req.method === "POST" && pathname === "/api/community/items") {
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
      return sendJson(res, 201, { item });
    }

    if (req.method === "POST" && pathname === "/api/backup") {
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
      return sendJson(res, 200, { ok: true, savedAt: snapshot.savedAt });
    }

    if (req.method === "GET" && pathname === "/api/backup/latest") {
      const snapshot = db.backups[userEmail];
      if (!snapshot) return sendJson(res, 404, { error: "No cloud backup found yet." });
      return sendJson(res, 200, snapshot);
    }

    return sendJson(res, 404, { error: `Unknown endpoint: ${req.method} ${pathname}` });
  } catch (err) {
    return sendJson(res, 400, { error: err.message || "Bad request" });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`Yushala Cloud Backend listening on http://0.0.0.0:${PORT}`);
});
