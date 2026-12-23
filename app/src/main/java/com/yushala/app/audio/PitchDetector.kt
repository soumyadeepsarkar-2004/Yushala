package com.yushala.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.yushala.app.data.Swara
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PitchReading(
    val hz: Double,
    val swara: Swara?,
    val octave: Int,
    val centsOffset: Float
)

/**
 * Real-time autocorrelation pitch detector for the Yushala Tuner / Pitch Meter.
 */
class PitchDetector(
    private val sampleRate: Int = 44100,
    private val onReading: (PitchReading) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    @Volatile private var rootHz: Double = 277.18

    fun setRootHz(hz: Double) {
        rootHz = hz.coerceAtLeast(60.0)
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (running.getAndSet(true)) return
        val bufSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize
            )
        } catch (_: Exception) {
            running.set(false)
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            running.set(false)
            return
        }

        thread = Thread({
            val samples = ShortArray(2048)
            val floats = FloatArray(2048)
            try {
                record.startRecording()
                while (running.get()) {
                    val read = record.read(samples, 0, samples.size)
                    if (read > 512) {
                        var energy = 0.0
                        for (i in 0 until read) {
                            val v = samples[i] / 32768f
                            floats[i] = v
                            energy += v * v
                        }
                        val rms = sqrt(energy / read)
                        if (rms < 0.015) {
                            onReading(PitchReading(0.0, null, 0, 0f))
                        } else {
                            val hz = detectAutocorrelation(floats, read)
                            if (hz in 65.0..1100.0) {
                                val semitonesFromSa = 12.0 * log2(hz / rootHz)
                                val nearest = semitonesFromSa.roundToInt()
                                val cents = ((semitonesFromSa - nearest) * 100.0).toFloat()
                                val octave = floor(nearest / 12.0).toInt() + 4
                                val swara = Swara.fromSemitone(nearest)
                                onReading(PitchReading(hz, swara, octave, cents))
                            }
                        }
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
        }, "YushalaPitchThread").apply { start() }
    }

    fun stop() {
        running.set(false)
        try {
            thread?.join(300)
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    private fun detectAutocorrelation(buf: FloatArray, size: Int): Double {
        val minLag = sampleRate / 1000
        val maxLag = (sampleRate / 70).coerceAtMost(size / 2)
        var bestLag = -1
        var bestCorr = 0.0

        for (lag in minLag until maxLag) {
            var corr = 0.0
            for (i in 0 until size - lag) {
                corr += buf[i] * buf[i + lag]
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return if (bestLag > 0) sampleRate.toDouble() / bestLag else 0.0
    }
}
