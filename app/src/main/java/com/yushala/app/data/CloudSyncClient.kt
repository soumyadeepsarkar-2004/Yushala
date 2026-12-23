package com.yushala.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class CloudAuthResult(val token: String, val email: String, val displayName: String)

data class CloudCommunityItem(
    val id: String,
    val name: String,
    val author: String,
    val pitch: PitchName,
    val ragaId: String,
    val taalId: String,
    val bpm: Int,
    val tempoFamily: TempoFamily,
    val a4Hz: Double
)

data class CloudBackupSnapshot(
    val savedAt: String,
    val sessions: List<SessionPreset>,
    val customRagas: List<RagaDef>,
    val customLoops: List<CustomLoop>
)

/**
 * Pure Kotlin HTTP REST client for the Yushala Cloud Backend (C:\projects\Yushala\backend).
 * Default base URL is http://10.0.2.2:8787 (Android emulator loopback to host machine).
 */
class CloudSyncClient(
    @Volatile var baseUrl: String = "https://yushala-cloud-backend.onrender.com",
    @Volatile var supabaseUrl: String = "https://benamlnwgceimqtrioqx.supabase.co",
    @Volatile var supabaseAnonKey: String = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJlbmFtbG53Z2NlaW1xdHJpb3F4Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTgwMjczMDQsImV4cCI6MjExMzYwMzMwNH0.jAwwkyymTH8YY-FfUmD3aJmd3WkO5wVe1bNSuaPV_Lg"
) {
    @Volatile
    var token: String? = null

    @Volatile
    var authProvider: String = "yushala"

    fun supabaseSignUp(email: String, password: String, displayName: String): Result<CloudAuthResult> = runCatching {
        check(supabaseAnonKey.isNotBlank()) { "Supabase anon key is not configured in this build yet." }
        val payload = JSONObject().apply {
            put("email", email)
            put("password", password)
            put("data", JSONObject().apply { put("display_name", displayName) })
        }
        val json = JSONObject(supabaseRequest("POST", "/auth/v1/signup", payload.toString()))
        val userObj = json.optJSONObject("user") ?: JSONObject()
        val accessToken = json.optString("access_token", "")
        val res = CloudAuthResult(
            token = accessToken,
            email = userObj.optString("email", email),
            displayName = userObj.optJSONObject("user_metadata")?.optString("display_name", displayName) ?: displayName
        )
        if (accessToken.isNotBlank()) token = accessToken
        authProvider = "supabase"
        res
    }

    fun supabaseSignIn(email: String, password: String): Result<CloudAuthResult> = runCatching {
        check(supabaseAnonKey.isNotBlank()) { "Supabase anon key is not configured in this build yet." }
        val payload = JSONObject().apply {
            put("email", email)
            put("password", password)
        }
        val json = JSONObject(supabaseRequest("POST", "/auth/v1/token?grant_type=password", payload.toString()))
        val userObj = json.optJSONObject("user") ?: JSONObject()
        val accessToken = json.getString("access_token")
        val res = CloudAuthResult(
            token = accessToken,
            email = userObj.optString("email", email),
            displayName = userObj.optJSONObject("user_metadata")?.optString("display_name") ?: email.substringBefore("@")
        )
        token = accessToken
        authProvider = "supabase"
        res
    }

    fun supabaseResetPassword(email: String): Result<String> = runCatching {
        check(supabaseAnonKey.isNotBlank()) { "Supabase anon key is not configured in this build yet." }
        val payload = JSONObject().apply { put("email", email) }
        supabaseRequest("POST", "/auth/v1/recover", payload.toString())
        "Password reset link sent to $email"
    }

    private fun supabaseRequest(method: String, path: String, jsonBody: String?): String {
        val url = URL(supabaseUrl.trimEnd('/') + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5000
            readTimeout = 8000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("apikey", supabaseAnonKey)
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (jsonBody != null) {
                doOutput = true
                outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } } ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("Supabase HTTP $code: $text")
        }
        return text
    }

    fun healthCheck(): Result<String> = runCatching {
        val resp = request("GET", "/api/health", null, useAuth = false)
        val json = JSONObject(resp)
        "OK (${json.optInt("communityItems")} cloud items)"
    }

    fun register(email: String, password: String, displayName: String): Result<CloudAuthResult> = runCatching {
        val payload = JSONObject().apply {
            put("email", email)
            put("password", password)
            put("displayName", displayName)
        }
        val json = JSONObject(request("POST", "/api/auth/register", payload.toString(), useAuth = false))
        val res = CloudAuthResult(json.getString("token"), json.getString("email"), json.getString("displayName"))
        token = res.token
        res
    }

    fun login(email: String, password: String): Result<CloudAuthResult> = runCatching {
        val payload = JSONObject().apply {
            put("email", email)
            put("password", password)
        }
        val json = JSONObject(request("POST", "/api/auth/login", payload.toString(), useAuth = false))
        val res = CloudAuthResult(json.getString("token"), json.getString("email"), json.getString("displayName"))
        token = res.token
        res
    }

    fun pullCommunityItems(): Result<List<CloudCommunityItem>> = runCatching {
        val json = JSONObject(request("GET", "/api/community/items", null, useAuth = false))
        val arr = json.optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CloudCommunityItem(
                id = o.optString("id"),
                name = o.optString("name", "Cloud Session"),
                author = o.optString("author", "Community"),
                pitch = PitchName.entries.firstOrNull { it.name == o.optString("pitch") } ?: PitchName.C_SHARP_3,
                ragaId = o.optString("ragaId", "yaman"),
                taalId = o.optString("taalId", "teentaal"),
                bpm = o.optInt("bpm", 112),
                tempoFamily = TempoFamily.entries.firstOrNull { it.name == o.optString("tempoFamily") } ?: TempoFamily.MADHYA,
                a4Hz = o.optDouble("a4Hz", 440.0)
            )
        }
    }

    fun backupAll(
        sessions: List<SessionPreset>,
        customRagas: List<RagaDef>,
        customLoops: List<CustomLoop>,
        a4Hz: Double,
        fineTuneCents: Int
    ): Result<String> = runCatching {
        val sessArr = JSONArray().apply {
            sessions.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("pitch", s.pitch.name)
                    put("ragaId", s.ragaId); put("taalId", s.taalId); put("bpm", s.bpm)
                    put("tempoFamily", s.tempoFamily.name); put("a4Hz", s.a4Hz); put("fineTuneCents", s.fineTuneCents)
                })
            }
        }
        val ragaArr = JSONArray().apply {
            customRagas.filter { it.isCustom }.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("name", r.name); put("thaat", r.thaat)
                    put("timeOfDay", r.timeOfDay); put("vadi", r.vadi.name); put("samvadi", r.samvadi.name)
                    put("defaultTanpura", r.defaultTanpura.name)
                    put("aroha", JSONArray(r.aroha.map { it.name }))
                    put("avaroha", JSONArray(r.avaroha.map { it.name }))
                })
            }
        }
        val loopArr = JSONArray().apply {
            customLoops.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("name", l.name); put("instrument", l.instrument)
                    put("events", JSONArray(l.events.map { e ->
                        JSONObject().apply { put("offsetMs", e.offsetMs); put("label", e.label); put("value", e.value) }
                    }))
                })
            }
        }
        val payload = JSONObject().apply {
            put("sessions", sessArr)
            put("customRagas", ragaArr)
            put("customLoops", loopArr)
            put("preferences", JSONObject().apply { put("a4Hz", a4Hz); put("fineTuneCents", fineTuneCents) })
        }
        val json = JSONObject(request("POST", "/api/backup", payload.toString(), useAuth = true))
        json.optString("savedAt", "now")
    }

    fun publishLoop(loop: CustomLoop): Result<String> = runCatching {
        val payload = JSONObject().apply {
            put("id", loop.id)
            put("type", "loop")
            put("name", loop.name)
            put("instrument", loop.instrument)
            put("events", JSONArray(loop.events.map { e ->
                JSONObject().apply { put("offsetMs", e.offsetMs); put("label", e.label); put("value", e.value) }
            }))
        }
        request("POST", "/api/community/items", payload.toString(), useAuth = true)
        loop.name
    }

    fun restoreLatest(): Result<CloudBackupSnapshot> = runCatching {
        val json = JSONObject(request("GET", "/api/backup/latest", null, useAuth = true))
        val sessArr = json.optJSONArray("sessions") ?: JSONArray()
        val sessions = (0 until sessArr.length()).map { i ->
            val o = sessArr.getJSONObject(i)
            SessionPreset(
                id = o.optString("id"),
                name = o.optString("name", "Restored"),
                pitch = PitchName.entries.firstOrNull { it.name == o.optString("pitch") } ?: PitchName.C_SHARP_3,
                ragaId = o.optString("ragaId", "yaman"),
                taalId = o.optString("taalId", "teentaal"),
                bpm = o.optInt("bpm", 112),
                tempoFamily = TempoFamily.entries.firstOrNull { it.name == o.optString("tempoFamily") } ?: TempoFamily.MADHYA,
                a4Hz = o.optDouble("a4Hz", 440.0),
                fineTuneCents = o.optInt("fineTuneCents", 0)
            )
        }
        val ragaArr = json.optJSONArray("customRagas") ?: JSONArray()
        val ragas = (0 until ragaArr.length()).map { i ->
            val o = ragaArr.getJSONObject(i)
            val aArr = o.optJSONArray("aroha") ?: JSONArray()
            val avArr = o.optJSONArray("avaroha") ?: JSONArray()
            RagaDef(
                id = o.optString("id"),
                name = o.optString("name", "Restored Raga"),
                thaat = o.optString("thaat", "Custom"),
                timeOfDay = o.optString("timeOfDay", "Anytime"),
                vadi = Swara.entries.firstOrNull { it.name == o.optString("vadi") } ?: Swara.SHUDDH_GA,
                samvadi = Swara.entries.firstOrNull { it.name == o.optString("samvadi") } ?: Swara.SHUDDH_NI,
                defaultTanpura = TanpuraStringPreset.entries.firstOrNull { it.name == o.optString("defaultTanpura") }
                    ?: TanpuraStringPreset.PA_SA_SA_SA,
                aroha = (0 until aArr.length()).mapNotNull { idx -> Swara.entries.firstOrNull { it.name == aArr.optString(idx) } }
                    .ifEmpty { listOf(Swara.SA, Swara.SHUDDH_RE, Swara.SHUDDH_GA, Swara.PA, Swara.SHUDDH_DHA, Swara.SA) },
                avaroha = (0 until avArr.length()).mapNotNull { idx -> Swara.entries.firstOrNull { it.name == avArr.optString(idx) } }
                    .ifEmpty { listOf(Swara.SA, Swara.SHUDDH_DHA, Swara.PA, Swara.SHUDDH_GA, Swara.SHUDDH_RE, Swara.SA) },
                isCustom = true
            )
        }
        val loopArr = json.optJSONArray("customLoops") ?: JSONArray()
        val loops = (0 until loopArr.length()).map { i ->
            val o = loopArr.getJSONObject(i)
            val evArr = o.optJSONArray("events") ?: JSONArray()
            val evs = (0 until evArr.length()).map { j ->
                val e = evArr.getJSONObject(j)
                LoopEvent(e.optLong("offsetMs"), e.optString("label"), e.optInt("value"))
            }
            CustomLoop(o.optString("id"), o.optString("name", "Loop"), o.optString("instrument", "tabla"), evs)
        }
        CloudBackupSnapshot(json.optString("savedAt"), sessions, ragas, loops)
    }

    private fun request(method: String, path: String, jsonBody: String?, useAuth: Boolean): String {
        val url = URL(baseUrl.trimEnd('/') + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5000
            readTimeout = 8000
            setRequestProperty("Content-Type", "application/json")
            if (useAuth && !token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (jsonBody != null) {
                doOutput = true
                outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } } ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code: $text")
        }
        return text
    }
}
