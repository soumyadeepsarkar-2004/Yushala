package com.yushala.app.audio

import android.content.res.AssetManager
import com.yushala.app.data.TablaBol
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * Pure-Kotlin 16-bit PCM WAV sample bank backed by bundled MIT-licensed acoustic recordings
 * (see assets/samples/CREDITS.md). Gracefully falls back to null when assets are unavailable
 * (e.g., during JVM unit tests or before background loading completes).
 */
class AcousticSampleBank {
    data class SampleClip(
        val pcm: FloatArray,
        val sampleRate: Int,
        val baseHz: Double,
        val isPitched: Boolean,
        val hasLowEnd: Boolean = false
    )

    private val loaded = AtomicBoolean(false)
    private val clips = ConcurrentHashMap<String, SampleClip>()
    private val bolCounters = ConcurrentHashMap<TablaBol, AtomicInteger>()
    private val manjeeraCounter = AtomicInteger(0)

    val isLoaded: Boolean get() = loaded.get()

    val tanpuraLoop: SampleClip?
        get() = clips["tanpura_g"]

    // Measured fundamental pitch per file from FFT/autocorrelation analysis so every
    // round-robin stroke lands dead-on in tune when resampled to the user's Sa / Dayan pitch.
    private val fileMeta = listOf(
        Meta("tanpura_g", "samples/tanpura_g.wav", 130.81, true, true),
        Meta("manjeera_1", "samples/manjeera_1.wav", 0.0, false, false),
        Meta("manjeera_2", "samples/manjeera_2.wav", 0.0, false, false),
        Meta("dha_1", "samples/dha_1.wav", 263.0, true, true),
        Meta("dha_2", "samples/dha_2.wav", 262.0, true, true),
        Meta("dha_3", "samples/dha_3.wav", 278.0, true, true),
        Meta("dhin_1", "samples/dhin_1.wav", 263.0, true, true),
        Meta("dhin_2", "samples/dhin_2.wav", 256.0, true, true),
        Meta("dhin_3", "samples/dhin_3.wav", 278.0, true, true),
        Meta("dhi_1", "samples/dhi_1.wav", 262.5, true, true),
        Meta("dhi_2", "samples/dhi_2.wav", 262.5, true, true),
        Meta("dhun_1", "samples/dhun_1.wav", 262.5, true, true),
        Meta("ge_1", "samples/ge_1.wav", 94.0, true, true),
        Meta("ge_2", "samples/ge_2.wav", 92.0, true, true),
        Meta("ga_1", "samples/ga_1.wav", 90.7, true, true),
        Meta("ke_1", "samples/ke_1.wav", 0.0, false, false),
        Meta("ke_2", "samples/ke_2.wav", 0.0, false, false),
        Meta("na_1", "samples/na_1.wav", 262.5, true, false),
        Meta("na_2", "samples/na_2.wav", 0.0, false, false),
        Meta("na_3", "samples/na_3.wav", 310.6, true, false),
        Meta("ta_1", "samples/ta_1.wav", 262.5, true, false),
        Meta("ta_2", "samples/ta_2.wav", 0.0, false, false),
        Meta("ta_3", "samples/ta_3.wav", 0.0, false, false),
        Meta("ti_1", "samples/ti_1.wav", 0.0, false, false),
        Meta("ti_2", "samples/ti_2.wav", 0.0, false, false),
        Meta("tin_1", "samples/tin_1.wav", 264.1, true, false),
        Meta("tin_2", "samples/tin_2.wav", 310.6, true, false),
        Meta("tun_1", "samples/tun_1.wav", 284.5, true, false),
        Meta("tun_2", "samples/tun_2.wav", 222.7, true, false),
        // Real Indian Harmonium anchor reeds (G2..F4, 22.05 kHz mono PCM WAV)
        Meta("harm_g2", "samples/harm_g2.wav", 98.00, true, true),
        Meta("harm_c3", "samples/harm_c3.wav", 130.81, true, true),
        Meta("harm_f3", "samples/harm_f3.wav", 174.61, true, false),
        Meta("harm_b3", "samples/harm_b3.wav", 246.94, true, false),
        Meta("harm_d4", "samples/harm_d4.wav", 293.66, true, false),
        Meta("harm_f4", "samples/harm_f4.wav", 349.23, true, false)
    )

    private val harmoniumKeys = listOf("harm_g2", "harm_c3", "harm_f3", "harm_b3", "harm_d4", "harm_f4")
    private val customHarmoniumKeys = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val customTanpuraKeys = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val customSwarmandalKeys = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val swarmandalCounter = AtomicInteger(0)

    /**
     * Loads any downloaded community sample packs inside filesDir/packs/<id>/manifest.json
     * (supporting both uncompressed PCM16 WAV and compressed Ogg Vorbis via Android MediaCodec).
     */
    fun loadInstalledPacks(packsRoot: java.io.File): Int {
        if (!packsRoot.isDirectory) return 0
        var count = 0
        packsRoot.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            val manifestFile = java.io.File(dir, "manifest.json")
            if (!manifestFile.exists()) return@forEach
            try {
                val root = org.json.JSONObject(manifestFile.readText())
                val instrument = root.optString("instrument", "").lowercase()
                val arr = root.optJSONArray("samples") ?: return@forEach
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val key = o.optString("key", "").lowercase()
                    val fileName = o.optString("file", "")
                    val estHz = o.optDouble("estHz", 0.0)
                    if (key.isBlank() || fileName.isBlank()) continue
                    val f = java.io.File(dir, fileName)
                    if (!f.exists()) continue
                    val clip = if (f.extension.equals("wav", ignoreCase = true)) {
                        decodePcm16Wav(f.readBytes(), estHz, estHz > 1.0, instrument == "tanpura")
                    } else {
                        SamplePackManager.decodeCompressedToMono(f)?.let { (pcm, sr) ->
                            SampleClip(pcm, sr, estHz, estHz > 1.0, instrument == "tanpura")
                        }
                    }
                    if (clip != null) {
                        val isSwarm = key.contains("swarm") || key.contains("harp") || instrument == "swarmandal"
                        val isTanp = key.contains("tanpura") || instrument == "tanpura"
                        val fullKey = if (instrument == "harmonium" && !isSwarm && !isTanp) {
                            "pack_harm_${dir.name}_$key"
                        } else {
                            "pack_${dir.name}_$key"
                        }
                        clips[fullKey] = clip
                        if (isSwarm && !customSwarmandalKeys.contains(fullKey)) {
                            customSwarmandalKeys.add(fullKey)
                        } else if (isTanp && clip.isPitched && !customTanpuraKeys.contains(fullKey)) {
                            customTanpuraKeys.add(fullKey)
                        } else if (instrument == "harmonium" && clip.isPitched && !customHarmoniumKeys.contains(fullKey)) {
                            customHarmoniumKeys.add(fullKey)
                        }
                        count++
                    }
                }
            } catch (_: Exception) {
                // Skip malformed pack gracefully
            }
        }
        if (count > 0) loaded.set(true)
        return count
    }

    private val bolPools: Map<TablaBol, List<String>> = mapOf(
        TablaBol.DHA to listOf("dha_1", "dha_2", "dha_3"),
        TablaBol.DHIN to listOf("dhin_1", "dhin_2", "dhin_3", "dhun_1"),
        TablaBol.DHI to listOf("dhi_1", "dhi_2"),
        TablaBol.GE to listOf("ge_1", "ge_2"),
        TablaBol.GHE to listOf("ge_2", "ga_1", "ge_1"),
        TablaBol.TA to listOf("ta_1", "ta_2", "ta_3"),
        TablaBol.NA to listOf("na_1", "na_3"),
        TablaBol.TIN to listOf("tin_1", "tin_2"),
        TablaBol.TI to listOf("ti_1", "ti_2"),
        TablaBol.TE to listOf("ti_2", "ta_2"),
        TablaBol.RE to listOf("ta_3", "ti_1"),
        TablaBol.KE to listOf("ke_1", "ke_2"),
        TablaBol.KAT to listOf("ke_2", "ke_1"),
        TablaBol.TUN to listOf("tun_1", "tun_2")
    )

    fun loadFromAssets(assets: AssetManager): Int {
        if (loaded.get()) return clips.size
        var count = 0
        for (m in fileMeta) {
            try {
                val bytes = assets.open(m.assetPath).use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                val parsed = decodePcm16Wav(bytes, m.baseHz, m.isPitched, m.hasLowEnd)
                if (parsed != null) {
                    clips[m.key] = parsed
                    count++
                }
            } catch (_: Exception) {
                // Missing or unreadable asset falls back cleanly to physical-modeling DSP
            }
        }
        loaded.set(count > 0)
        return count
    }

    fun nextTablaClip(bol: TablaBol): SampleClip? {
        val pool = bolPools[bol] ?: return null
        if (pool.isEmpty()) return null
        val counter = bolCounters.getOrPut(bol) { AtomicInteger(0) }
        val startIdx = (counter.getAndIncrement() and Int.MAX_VALUE) % pool.size
        for (offset in pool.indices) {
            val clip = clips[pool[(startIdx + offset) % pool.size]]
            if (clip != null) return clip
        }
        return null
    }

    fun nextManjeeraClip(): SampleClip? {
        val pool = listOf("manjeera_1", "manjeera_2")
        val idx = (manjeeraCounter.getAndIncrement() and Int.MAX_VALUE) % pool.size
        return clips[pool[idx]] ?: clips["manjeera_1"] ?: clips["manjeera_2"]
    }

    /**
     * Picks the recorded Harmonium anchor reed closest in pitch (in log-frequency / semitone distance)
     * so pitch-shifting stays subtle and natural across octaves.
     */
    fun nearestHarmoniumClip(targetHz: Double): SampleClip? {
        if (targetHz <= 1.0) return null
        val allKeys = harmoniumKeys + customHarmoniumKeys
        val available = allKeys.mapNotNull { clips[it] }
        if (available.isEmpty()) return null
        return available.minByOrNull { abs(ln(targetHz / it.baseHz)) }
    }

    /**
     * Picks the closest downloaded CC0 Tanpura pluck recording (e.g. C#3, G#2, A#2)
     * in log-frequency space so pitch shifting stays minimal and natural.
     */
    fun nearestTanpuraPluck(targetHz: Double): SampleClip? {
        if (targetHz <= 1.0 || customTanpuraKeys.isEmpty()) return null
        val available = customTanpuraKeys.mapNotNull { clips[it] }
        if (available.isEmpty()) return null
        return available.minByOrNull { abs(ln(targetHz / it.baseHz)) }
    }

    /**
     * Round-robin selector for downloaded CC0 Swarmandal / Indian harp strum recordings.
     */
    fun nextSwarmandalStrum(): SampleClip? {
        if (customSwarmandalKeys.isEmpty()) return null
        val idx = (swarmandalCounter.getAndIncrement() and Int.MAX_VALUE) % customSwarmandalKeys.size
        return clips[customSwarmandalKeys[idx]]
    }

    /**
     * Computes a safe resampling playback rate that keeps pitch natural without chipmunking.
     * When [foldOctave] is true, shifts targetHz by powers of 2 to stay within [0.707, 1.414].
     */
    fun computePlaybackRate(
        clip: SampleClip,
        targetHz: Double,
        outputSampleRate: Int,
        foldOctave: Boolean = true,
        minRate: Double = 0.65,
        maxRate: Double = 1.55
    ): Double {
        val srRatio = clip.sampleRate.toDouble() / outputSampleRate.toDouble()
        if (!clip.isPitched || clip.baseHz <= 1.0 || targetHz <= 1.0) {
            return srRatio
        }
        var ratio = targetHz / clip.baseHz
        if (foldOctave) {
            while (ratio > 1.41421356) ratio *= 0.5
            while (ratio < 0.70710678) ratio *= 2.0
        }
        return (ratio * srRatio).coerceIn(minRate, maxRate)
    }

    /**
     * Linearly resampled read helper shared by voice implementations.
     */
    fun sampleLinear(pcm: FloatArray, pos: Double): Float {
        val idx = pos.toInt()
        if (idx < 0 || idx >= pcm.size) return 0f
        val next = if (idx + 1 < pcm.size) pcm[idx + 1] else 0f
        val frac = (pos - idx).toFloat()
        return pcm[idx] + (next - pcm[idx]) * frac
    }

    fun sampleLoopLinear(pcm: FloatArray, pos: Double): Float {
        if (pcm.isEmpty()) return 0f
        val len = pcm.size
        val wrapped = ((pos % len) + len) % len
        val idx = wrapped.toInt()
        val next = if (idx + 1 < len) pcm[idx + 1] else pcm[0]
        val frac = (wrapped - idx).toFloat()
        return pcm[idx] + (next - pcm[idx]) * frac
    }

    private data class Meta(
        val key: String,
        val assetPath: String,
        val baseHz: Double,
        val isPitched: Boolean,
        val hasLowEnd: Boolean
    )

    companion object {
        fun decodePcm16Wav(
            bytes: ByteArray,
            baseHz: Double,
            isPitched: Boolean,
            hasLowEnd: Boolean
        ): SampleClip? {
            if (bytes.size < 44) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val riff = String(bytes, 0, 4, Charsets.US_ASCII)
            val wave = String(bytes, 8, 4, Charsets.US_ASCII)
            if (riff != "RIFF" || wave != "WAVE") return null

            var channels = 1
            var sampleRate = 44100
            var bitsPerSample = 16
            var dataOffset = -1
            var dataSize = 0
            var pos = 12

            while (pos + 8 <= bytes.size) {
                val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
                val chunkSize = bb.getInt(pos + 4)
                val bodyStart = pos + 8
                if (chunkSize < 0 || bodyStart + chunkSize > bytes.size) break
                when (chunkId) {
                    "fmt " -> if (chunkSize >= 16) {
                        val audioFormat = bb.getShort(bodyStart).toInt() and 0xFFFF
                        if (audioFormat != 1) return null // PCM only
                        channels = (bb.getShort(bodyStart + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                        sampleRate = bb.getInt(bodyStart + 4).coerceAtLeast(8000)
                        bitsPerSample = bb.getShort(bodyStart + 14).toInt() and 0xFFFF
                    }
                    "data" -> {
                        dataOffset = bodyStart
                        dataSize = chunkSize
                    }
                }
                pos = bodyStart + chunkSize + (chunkSize and 1)
            }

            if (bitsPerSample != 16 || dataOffset < 0 || dataSize <= 0) return null
            val frameCount = dataSize / (2 * channels)
            if (frameCount <= 0) return null
            val pcm = FloatArray(frameCount)
            var cursor = dataOffset
            for (i in 0 until frameCount) {
                var sum = 0f
                for (c in 0 until channels) {
                    sum += bb.getShort(cursor) / 32768f
                    cursor += 2
                }
                pcm[i] = sum / channels
            }
            return SampleClip(pcm, sampleRate, baseHz, isPitched, hasLowEnd)
        }

        fun semitoneRatio(semitones: Double): Double = 2.0.pow(semitones / 12.0)
    }
}
