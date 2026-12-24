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
const SUPABASE_URL = (process.env.SUPABASE_URL || "").replace(/\/+$/, "");
const SUPABASE_SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || "";
const USE_SUPABASE = Boolean(SUPABASE_URL && SUPABASE_SERVICE_ROLE_KEY);

async function sbFetch(tablePath, options = {}) {
  if (!USE_SUPABASE) return null;
  const res = await fetch(`${SUPABASE_URL}/rest/v1/${tablePath}`, {
    ...options,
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
  const text = await res.text();
  return text ? JSON.parse(text) : null;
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
      const forceDbPing = url.searchParams.get("db") === "1";
      const supabasePing = await pingSupabase(forceDbPing);
      return sendJson(res, 200, {
        status: "ok",
        service: "yushala-cloud-backend",
        storage: USE_SUPABASE ? "supabase" : "json",
        supabasePing,
        lastSupabasePingAt,
        uptimeSec: Math.round(process.uptime()),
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
      }, "email").catch((e) => console.error("Supabase user upsert:", e.message));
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

    if (req.method === "GET" && pathname === "/api/packs") {
      return sendJson(res, 200, { packs: DEFAULT_SAMPLE_PACKS });
    }

    if (req.method === "POST" && pathname === "/api/sample-submissions") {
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
        return sendJson(res, 400, { error: "Contributor name is required." });
      }
      if (!allowedInstruments.has(instrument)) {
        return sendJson(res, 400, { error: "Choose a valid instrument." });
      }
      if (!/^https?:\/\/\S+/i.test(recordingUrl)) {
        return sendJson(res, 400, { error: "Provide an https:// link to your recording folder or file (Drive, GitHub, Dropbox, or Archive.org)." });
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
      }, "id").catch((e) => console.error("Supabase submission upsert (apply latest schema if table missing):", e.message));
      return sendJson(res, 201, { ok: true, id: submission.id, status: submission.status });
    }

    // Authenticated routes
    const userEmail = await verifyToken(req.headers.authorization);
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
      }, "id").catch((e) => console.error("Supabase session upsert:", e.message));
      return sendJson(res, 200, { session: saved });
    }

    if (req.method === "DELETE" && pathname.startsWith("/api/sessions/")) {
      const id = decodeURIComponent(pathname.slice("/api/sessions/".length));
      db.sessions[userEmail] = (db.sessions[userEmail] || []).filter((s) => s.id !== id);
      saveDb(db);
      await sbDelete("yushala_sessions", `id=eq.${encodeURIComponent(id)}&user_email=eq.${encodeURIComponent(userEmail)}`)
        .catch((e) => console.error("Supabase session delete:", e.message));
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
      await sbUpsert("yushala_custom_ragas", {
        id,
        user_email: userEmail,
        name: String(saved.name || "Custom Raga"),
        payload: saved,
        updated_at: saved.updatedAt
      }, "id").catch((e) => console.error("Supabase raga upsert:", e.message));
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
      await sbUpsert("yushala_custom_loops", {
        id,
        user_email: userEmail,
        name: String(saved.name || "Custom Loop"),
        instrument: String(saved.instrument || "TABLA"),
        events: saved.events || [],
        updated_at: saved.updatedAt
      }, "id").catch((e) => console.error("Supabase loop upsert:", e.message));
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
      await sbUpsert("yushala_community_items", {
        id: item.id,
        author: item.author,
        name: String(item.name || "Shared Item"),
        item_type: String(item.type || "session"),
        payload: item,
        published_at: item.publishedAt
      }, "id").catch((e) => console.error("Supabase community upsert:", e.message));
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
      await sbUpsert("yushala_backups", {
        user_email: userEmail,
        snapshot,
        saved_at: snapshot.savedAt
      }, "user_email").catch((e) => console.error("Supabase backup upsert:", e.message));
      return sendJson(res, 200, { ok: true, savedAt: snapshot.savedAt });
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
          console.error("Supabase backup read:", e.message);
        }
      }
      if (!snapshot) return sendJson(res, 404, { error: "No cloud backup found yet." });
      return sendJson(res, 200, snapshot);
    }

    return sendJson(res, 404, { error: `Unknown endpoint: ${req.method} ${pathname}` });
  } catch (err) {
    return sendJson(res, 400, { error: err.message || "Bad request" });
  }
});

server.listen(PORT, "0.0.0.0", async () => {
  console.log(`Yushala Cloud Backend listening on http://0.0.0.0:${PORT} (storage: ${USE_SUPABASE ? "supabase" : "json"})`);
  await hydrateFromSupabase();
});
