package com.yushala.app.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class SamplePackInfo(
    val id: String,
    val name: String,
    val instrument: String,
    val bundled: Boolean,
    val format: String,
    val sizeBytes: Long,
    val contributor: String,
    val creditUrl: String,
    val license: String,
    val notes: String,
    val downloadUrl: String = "",
    val sha256: String = "",
    val isInstalled: Boolean = bundled
)

/**
 * Manages optional downloadable acoustic sample packs (fetched from GitHub Releases
 * via the /api/packs catalog) and displays permanent contributor credits inside Yushala.
 */
object SamplePackManager {
    private const val PACKS_DIR = "packs"

    fun bundledDefaults(): List<SamplePackInfo> = listOf(
        SamplePackInfo(
            id = "core-naad-tabla-tanpura-v1",
            name = "Core Tabla, Tanpura & Manjeera",
            instrument = "tabla, tanpura, manjeera",
            bundled = true,
            format = "wav",
            sizeBytes = 2_390_000L,
            contributor = "Oormi Creations and Contributors (naad)",
            creditUrl = "https://github.com/oormicreations/naad",
            license = "MIT",
            notes = "Bundled inside the APK (29 mono 44.1 kHz recordings).",
            isInstalled = true
        ),
        SamplePackInfo(
            id = "core-harmonium-reeds-v1",
            name = "Indian Harmonium Anchor Reeds (G2–F4)",
            instrument = "harmonium",
            bundled = true,
            format = "wav",
            sizeBytes = 635_300L,
            contributor = "rtalwar26 / Vadims Maksimovs (harmonium-companion)",
            creditUrl = "https://github.com/ledlaux/harmonium-companion",
            license = "ISC / MIT",
            notes = "Bundled inside the APK (6 real anchor reeds).",
            isInstalled = true
        )
    )

    fun packsRoot(context: Context): File =
        File(context.filesDir, PACKS_DIR).apply { if (!exists()) mkdirs() }

    fun listInstalledPackIds(context: Context): Set<String> {
        val root = packsRoot(context)
        return root.listFiles()
            ?.filter { it.isDirectory && File(it, "manifest.json").exists() }
            ?.map { it.name }
            ?.toSet()
            .orEmpty()
    }

    internal fun parsePacksJson(jsonText: String, installedIds: Set<String>): List<SamplePackInfo> {
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("packs") ?: return emptyList()
        val list = mutableListOf<SamplePackInfo>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            val bundled = o.optBoolean("bundled", false)
            list.add(
                SamplePackInfo(
                    id = id,
                    name = o.optString("name", id),
                    instrument = o.optString("instrument", ""),
                    bundled = bundled,
                    format = o.optString("format", "ogg"),
                    sizeBytes = o.optLong("sizeBytes", 0L),
                    contributor = o.optString("contributor", "Community Contributor"),
                    creditUrl = o.optString("creditUrl", ""),
                    license = o.optString("license", "CC-BY-4.0"),
                    notes = o.optString("notes", ""),
                    downloadUrl = o.optString("downloadUrl", ""),
                    sha256 = o.optString("sha256", ""),
                    isInstalled = bundled || installedIds.contains(id)
                )
            )
        }
        return list
    }

    fun fetchCatalog(cloudBaseUrl: String, installedIds: Set<String>): Result<List<SamplePackInfo>> {
        return try {
            val endpoint = "${cloudBaseUrl.trimEnd('/')}/api/packs"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                Result.failure(Exception("HTTP $code"))
            } else {
                val parsed = parsePacksJson(body, installedIds)
                Result.success(if (parsed.isNotEmpty()) parsed else bundledDefaults())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun downloadAndInstall(
        context: Context,
        pack: SamplePackInfo,
        onProgress: (Float) -> Unit
    ): Result<File> {
        if (pack.downloadUrl.isBlank()) {
            return Result.failure(Exception("Pack has no download URL"))
        }
        return try {
            val cacheZip = File(context.cacheDir, "packs/${pack.id}.zip").apply {
                parentFile?.mkdirs()
                if (exists()) delete()
            }
            var currentUrl = pack.downloadUrl
            var conn: HttpURLConnection? = null
            for (hop in 0 until 5) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "Yushala-Android")
                }
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) throw Exception("Redirect missing Location")
                    currentUrl = loc
                    continue
                }
                if (code !in 200..299) {
                    c.disconnect()
                    throw Exception("Download HTTP $code")
                }
                conn = c
                break
            }
            val active = conn ?: throw Exception("Too many redirects")
            val total = if (active.contentLengthLong > 0L) active.contentLengthLong else pack.sizeBytes
            var downloaded = 0L
            active.inputStream.use { input ->
                FileOutputStream(cacheZip).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.95f))
                    }
                }
            }
            active.disconnect()

            if (pack.sha256.isNotBlank()) {
                val actual = sha256Hex(cacheZip)
                if (!actual.equals(pack.sha256, ignoreCase = true)) {
                    cacheZip.delete()
                    throw Exception("Checksum mismatch on ${pack.id}")
                }
            }

            val destDir = File(packsRoot(context), pack.id).apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }
            val destRootCanonical = destDir.canonicalPath + File.separator
            ZipInputStream(cacheZip.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(destDir, entry.name)
                    if (!outFile.canonicalPath.startsWith(destRootCanonical)) {
                        throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { zis.copyTo(it) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            cacheZip.delete()
            onProgress(1f)
            Result.success(destDir)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deletePack(context: Context, packId: String): Boolean {
        val dir = File(packsRoot(context), packId)
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    /**
     * Decodes a compressed Ogg Vorbis / M4A / FLAC file to mono float PCM using Android's
     * native MediaExtractor + MediaCodec APIs (zero extra native libraries required).
     */
    fun decodeCompressedToMono(file: File): Pair<FloatArray, Int>? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i; format = f; break
                }
            }
            if (trackIndex < 0 || format == null) return null
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1

            extractor.selectTrack(trackIndex)
            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcmBytes = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx) ?: continue
                        val read = extractor.readSampleData(buf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        val chunk = ByteArray(info.size)
                        outBuf.position(info.offset)
                        outBuf.get(chunk)
                        pcmBytes.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
            }
            codec.stop()
            codec.release()

            val raw = pcmBytes.toByteArray()
            val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val totalShorts = raw.size / 2
            val frames = totalShorts / channels.coerceAtLeast(1)
            val mono = FloatArray(frames)
            for (i in 0 until frames) {
                var sum = 0f
                for (c in 0 until channels) sum += bb.short / 32768f
                mono[i] = sum / channels
            }
            mono to sampleRate
        } catch (_: Exception) {
            null
        } finally {
            extractor.release()
        }
    }
}
