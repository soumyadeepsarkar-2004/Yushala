package com.yushala.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local persistence for custom Yushala sessions and custom microtonal Ragas.
 */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("yushala_prefs", Context.MODE_PRIVATE)

    fun saveSessions(sessions: List<SessionPreset>) {
        val arr = JSONArray()
        sessions.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("pitch", s.pitch.name)
                put("ragaId", s.ragaId)
                put("taalId", s.taalId)
                put("bpm", s.bpm)
                put("tempoFamily", s.tempoFamily.name)
                put("a4Hz", s.a4Hz)
                put("fineTuneCents", s.fineTuneCents)
            })
        }
        prefs.edit().putString("sessions_json", arr.toString()).apply()
    }

    fun loadSessions(): List<SessionPreset>? {
        val raw = prefs.getString("sessions_json", null) ?: return null
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SessionPreset(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    pitch = PitchName.entries.firstOrNull { it.name == o.optString("pitch") } ?: PitchName.C_SHARP_3,
                    ragaId = o.optString("ragaId", "yaman"),
                    taalId = o.optString("taalId", "teentaal"),
                    bpm = o.optInt("bpm", 112),
                    tempoFamily = TempoFamily.entries.firstOrNull { it.name == o.optString("tempoFamily") } ?: TempoFamily.MADHYA,
                    a4Hz = o.optDouble("a4Hz", 440.0),
                    fineTuneCents = o.optInt("fineTuneCents", 0)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saveCustomRagas(ragas: List<RagaDef>) {
        val arr = JSONArray()
        ragas.filter { it.isCustom }.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("thaat", r.thaat)
                put("timeOfDay", r.timeOfDay)
                put("vadi", r.vadi.name)
                put("samvadi", r.samvadi.name)
                put("defaultTanpura", r.defaultTanpura.name)
                put("aroha", JSONArray(r.aroha.map { it.name }))
                put("avaroha", JSONArray(r.avaroha.map { it.name }))
                val centsObj = JSONObject()
                r.swaraCents.forEach { (k, v) -> centsObj.put(k.name, v) }
                put("swaraCents", centsObj)
            })
        }
        prefs.edit().putString("custom_ragas_json", arr.toString()).apply()
    }

    fun loadCustomRagas(): List<RagaDef> {
        val raw = prefs.getString("custom_ragas_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val arohaArr = o.optJSONArray("aroha") ?: JSONArray()
                val avarohaArr = o.optJSONArray("avaroha") ?: JSONArray()
                val centsObj = o.optJSONObject("swaraCents") ?: JSONObject()
                val centsMap = mutableMapOf<Swara, Int>()
                centsObj.keys().forEach { k ->
                    Swara.entries.firstOrNull { it.name == k }?.let { sw ->
                        centsMap[sw] = centsObj.optInt(k, 0)
                    }
                }
                RagaDef(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    thaat = o.optString("thaat", "Custom"),
                    timeOfDay = o.optString("timeOfDay", "Anytime"),
                    vadi = Swara.entries.firstOrNull { it.name == o.optString("vadi") } ?: Swara.SHUDDH_GA,
                    samvadi = Swara.entries.firstOrNull { it.name == o.optString("samvadi") } ?: Swara.SHUDDH_NI,
                    defaultTanpura = TanpuraStringPreset.entries.firstOrNull { it.name == o.optString("defaultTanpura") }
                        ?: TanpuraStringPreset.PA_SA_SA_SA,
                    aroha = (0 until arohaArr.length()).mapNotNull { idx ->
                        Swara.entries.firstOrNull { it.name == arohaArr.optString(idx) }
                    }.ifEmpty { listOf(Swara.SA, Swara.SHUDDH_RE, Swara.SHUDDH_GA, Swara.PA, Swara.SHUDDH_DHA, Swara.SA) },
                    avaroha = (0 until avarohaArr.length()).mapNotNull { idx ->
                        Swara.entries.firstOrNull { it.name == avarohaArr.optString(idx) }
                    }.ifEmpty { listOf(Swara.SA, Swara.SHUDDH_DHA, Swara.PA, Swara.SHUDDH_GA, Swara.SHUDDH_RE, Swara.SA) },
                    swaraCents = centsMap,
                    isCustom = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomLoops(loops: List<CustomLoop>) {
        val arr = JSONArray()
        loops.forEach { l ->
            arr.put(JSONObject().apply {
                put("id", l.id)
                put("name", l.name)
                put("instrument", l.instrument)
                val evs = JSONArray()
                l.events.forEach { e ->
                    evs.put(JSONObject().apply {
                        put("offsetMs", e.offsetMs)
                        put("label", e.label)
                        put("value", e.value)
                    })
                }
                put("events", evs)
            })
        }
        prefs.edit().putString("custom_loops_json", arr.toString()).apply()
    }

    fun loadCustomLoops(): List<CustomLoop> {
        val raw = prefs.getString("custom_loops_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val evArr = o.optJSONArray("events") ?: JSONArray()
                val evs = (0 until evArr.length()).map { j ->
                    val e = evArr.getJSONObject(j)
                    LoopEvent(e.optLong("offsetMs"), e.optString("label"), e.optInt("value"))
                }
                CustomLoop(o.optString("id"), o.optString("name", "Loop"), o.optString("instrument", "tabla"), evs)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCloudMeta(url: String, email: String?, displayName: String?, token: String?) {
        prefs.edit()
            .putString("cloud_url", url)
            .putString("cloud_email", email)
            .putString("cloud_name", displayName)
            .putString("cloud_token", token)
            .apply()
    }

    fun loadCloudUrl(): String {
        val saved = prefs.getString("cloud_url", null)
        return if (saved.isNullOrBlank() || saved.contains("10.0.2.2")) {
            "https://yushala-cloud-backend.onrender.com"
        } else {
            saved
        }
    }
    fun loadCloudEmail(): String? = prefs.getString("cloud_email", null)
    fun loadCloudName(): String? = prefs.getString("cloud_name", null)
    fun loadCloudToken(): String? = prefs.getString("cloud_token", null)

    fun savePreferences(a4Hz: Double, fineTuneCents: Int, scaleMode: String, notationMode: String, lang: String, favorites: Set<String>) {
        prefs.edit()
            .putFloat("pref_a4_hz", a4Hz.toFloat())
            .putInt("pref_fine_cents", fineTuneCents)
            .putString("pref_scale_mode", scaleMode)
            .putString("pref_notation_mode", notationMode)
            .putString("pref_language", lang)
            .putStringSet("pref_fav_ragas", favorites)
            .apply()
    }

    fun loadA4Hz(): Double = prefs.getFloat("pref_a4_hz", 440f).toDouble()
    fun loadFineCents(): Int = prefs.getInt("pref_fine_cents", 0)
    fun loadScaleMode(): String = prefs.getString("pref_scale_mode", "Tempered") ?: "Tempered"
    fun loadNotationMode(): String = prefs.getString("pref_notation_mode", "Indian") ?: "Indian"
    fun loadLanguage(): String = prefs.getString("pref_language", "English") ?: "English"
    fun loadFavoriteRagas(): Set<String> = prefs.getStringSet("pref_fav_ragas", setOf("yaman", "bhairav", "malkauns")) ?: setOf("yaman", "bhairav", "malkauns")
}
