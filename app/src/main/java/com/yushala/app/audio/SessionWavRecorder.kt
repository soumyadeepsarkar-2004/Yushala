package com.yushala.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class RecordingItem(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val createdMs: Long
)

/**
 * Real stereo 16-bit PCM WAV recorder for Yushala practice sessions.
 * Mixes live microphone input (when permitted) with Yushala's accompaniment stream.
 * Writes directly from YushalaAudioEngine and patches the RIFF header on stop().
 */
class SessionWavRecorder(private val context: Context) {
    private val recordingsDir: File by lazy {
        File(context.filesDir, "recordings").apply { mkdirs() }
    }

    @Volatile
    private var outputFile: File? = null
    @Volatile
    private var raf: RandomAccessFile? = null
    @Volatile
    private var bytesWritten: Long = 0L
    @Volatile
    var isRecording: Boolean = false
        private set

    @Volatile
    var micGain: Float = 0.70f

    // Lock-free-ish circular buffer for live microphone mono PCM samples
    private val micBuf = ShortArray(16384)
    private val writePos = AtomicInteger(0)
    private val readPos = AtomicInteger(0)
    private val micRunning = AtomicBoolean(false)
    private var micThread: Thread? = null

    private var player: MediaPlayer? = null

    fun start(sessionLabel: String = "riyaz", includeMic: Boolean = true, initialMicGain: Float = 0.70f): File? {
        if (isRecording) return outputFile
        micGain = initialMicGain.coerceIn(0f, 1.5f)
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safe = sessionLabel.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
            val file = File(recordingsDir, "yushala_${safe}_$stamp.wav")
            val r = RandomAccessFile(file, "rw")
            r.write(ByteArray(44)) // placeholder WAV header
            outputFile = file
            raf = r
            bytesWritten = 0L
            writePos.set(0)
            readPos.set(0)
            isRecording = true
            if (includeMic) startMicCapture()
            file
        } catch (_: Exception) {
            isRecording = false
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicCapture() {
        if (micRunning.getAndSet(true)) return
        val bufSize = AudioRecord.getMinBufferSize(
            44100,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                44100,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize
            )
        } catch (_: Exception) {
            micRunning.set(false)
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            micRunning.set(false)
            return
        }

        micThread = Thread({
            val temp = ShortArray(512)
            try {
                record.startRecording()
                while (micRunning.get() && isRecording) {
                    val read = record.read(temp, 0, temp.size)
                    if (read > 0) {
                        var wp = writePos.get()
                        for (i in 0 until read) {
                            micBuf[wp and (micBuf.size - 1)] = temp[i]
                            wp++
                        }
                        writePos.set(wp)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    record.stop()
                } catch (_: Exception) {
                }
                record.release()
            }
        }, "YushalaMicMixThread").apply { start() }
    }

    private fun stopMicCapture() {
        micRunning.set(false)
        try {
            micThread?.join(300)
        } catch (_: InterruptedException) {
        }
        micThread = null
    }

    fun writePcm16Stereo(samples: ShortArray, sampleCount: Int) {
        if (!isRecording) return
        val r = raf ?: return
        try {
            val byteBuf = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            val gain = micGain
            var rp = readPos.get()
            val wp = writePos.get()
            val frames = sampleCount / 2
            for (f in 0 until frames) {
                val micSample = if (rp < wp) {
                    val s = micBuf[rp and (micBuf.size - 1)].toFloat() * gain
                    rp++
                    s
                } else 0f
                val l = (samples[f * 2].toFloat() + micSample).toInt().coerceIn(-32768, 32767).toShort()
                val rv = (samples[f * 2 + 1].toFloat() + micSample).toInt().coerceIn(-32768, 32767).toShort()
                byteBuf.putShort(l)
                byteBuf.putShort(rv)
            }
            readPos.set(rp)
            val arr = byteBuf.array()
            r.write(arr)
            bytesWritten += arr.size
        } catch (_: Exception) {
        }
    }

    fun stop(): RecordingItem? {
        if (!isRecording) return null
        isRecording = false
        stopMicCapture()
        val file = outputFile
        val r = raf
        outputFile = null
        raf = null
        return try {
            if (r != null && file != null) {
                writeWavHeader(r, sampleRate = 44100, channels = 2, bitsPerSample = 16, dataSize = bytesWritten)
                r.close()
                RecordingItem(file.name, file.absolutePath, file.length(), file.lastModified())
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun listRecordings(): List<RecordingItem> {
        return recordingsDir.listFiles { f -> f.extension.equals("wav", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { RecordingItem(it.name, it.absolutePath, it.length(), it.lastModified()) }
            ?: emptyList()
    }

    fun deleteRecording(path: String) {
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }

    fun playRecording(path: String) {
        stopPlayback()
        try {
            player = MediaPlayer().apply {
                setDataSource(path)
                prepare()
                start()
            }
        } catch (_: Exception) {
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    private fun writeWavHeader(
        r: RandomAccessFile,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
        dataSize: Long
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val totalDataLen = dataSize + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(dataSize.toInt())
        }
        r.seek(0)
        r.write(header.array())
    }
}
