package com.yushala.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.yushala.app.data.InstrumentFx
import com.yushala.app.data.InstrumentId
import com.yushala.app.data.Swara
import com.yushala.app.data.TablaBol
import com.yushala.app.data.TanpuraSettings
import com.yushala.app.data.YushalaUiState
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

private const val SAMPLE_RATE = 44100
private const val BUFFER_FRAMES = 512
private const val TWO_PI = 2.0 * PI

/**
 * Clean-room real-time stereo PCM synthesizer for Indian classical accompaniment:
 * Tanpura (1 & 2), Tabla (Dayan + Bayan), Harmonium/Lehra, Swarmandal, Manjeera, Vibraphone.
 */
class YushalaAudioEngine(
    private val onBeatAdvanced: (beatIndex: Int, cycleCount: Int) -> Unit,
    private val onAutoAccelerate: (newBpm: Int) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var state: YushalaUiState = YushalaUiState()

    @Volatile
    var wavRecorder: SessionWavRecorder? = null

    private val activeVoices = CopyOnWriteArrayList<Voice>()
    private var compEnv = 0f

    // Simple mono comb reverb buffers
    private val reverbDelay1 = FloatArray(1557)
    private val reverbDelay2 = FloatArray(1617)
    private var revIdx1 = 0
    private var revIdx2 = 0

    // Scheduler counters (in samples)
    private var sampleCounter = 0L
    private var nextBeatSample = 0L
    private var beatIndex = 0
    private var cycleCount = 1
    private var nextTanpura1Sample = 0L
    private var tanpura1StringIdx = 0
    private var nextTanpura2Sample = 0L
    private var tanpura2StringIdx = 0
    private var nextSwarmandalSample = 0L
    private var nextVibeSample = 0L

    // Simple 1-pole tone tilt state
    private var lowL = 0f
    private var lowR = 0f

    fun updateState(newState: YushalaUiState) {
        val wasPlaying = state.isPlaying
        state = newState
        if (newState.isPlaying && !wasPlaying) {
            start()
        } else if (!newState.isPlaying && wasPlaying) {
            // Keep thread alive for manual play? No, gracefully pause playback clock
            beatIndex = 0
            cycleCount = 1
            sampleCounter = 0L
            nextBeatSample = 0L
            nextTanpura1Sample = 0L
            nextTanpura2Sample = 0L
            nextSwarmandalSample = SAMPLE_RATE * 2L
            nextVibeSample = 0L
        }
    }

    fun start() {
        if (running.getAndSet(true)) return
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        sampleCounter = 0L
        nextBeatSample = 0L
        nextTanpura1Sample = 0L
        nextTanpura2Sample = SAMPLE_RATE / 2L
        nextSwarmandalSample = SAMPLE_RATE * 2L
        nextVibeSample = 0L
        beatIndex = 0
        cycleCount = 1

        audioThread = Thread({ renderLoop(track) }, "YushalaAudioThread").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        try {
            audioThread?.join(500)
        } catch (_: InterruptedException) {
        }
        audioThread = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
        activeVoices.clear()
    }

    fun auditionPitch(freqHz: Double) {
        ensureEngineRunningForManual()
        activeVoices.add(
            TanpuraVoice(
                freqHz = freqHz,
                gain = 0.45f,
                decaySeconds = 1.6f,
                pan = 0f,
                buzz = 0.4f
            )
        )
    }

    fun triggerTablaBol(bol: TablaBol) {
        ensureEngineRunningForManual()
        val s = state
        val dayanFreq = s.tablaTunePitch.frequencyHz(s.a4Hz, s.fineTuneCents.toDouble())
        val bayanFreq = dayanFreq * 2.0.pow(s.bayanTuneOffset / 12.0) * 1.12
        spawnTablaBol(bol, dayanFreq, bayanFreq, s.tablaVolume, s.bayanVolume, s.tablaPan, 1.0f)
    }

    fun triggerHarmoniumNote(semitoneOffset: Int, durationSec: Float = 0.9f) {
        ensureEngineRunningForManual()
        val s = state
        val swara = Swara.fromSemitone(semitoneOffset)
        val cents = s.activeRaga.swaraCents[swara] ?: 0
        val freq = s.rootFreqHz * intervalRatio(semitoneOffset, cents, s.scaleMode)
        activeVoices.add(
            HarmoniumVoice(
                freqHz = freq,
                gain = s.harmoniumVolume * 0.40f,
                durationSec = durationSec,
                sustain = s.harmoniumSustain,
                pan = s.harmoniumPan
            )
        )
    }

    fun triggerSwarmandalStrum(ascending: Boolean = true) {
        ensureEngineRunningForManual()
        val s = state
        val baseScale = if (ascending) s.activeRaga.aroha else s.activeRaga.avaroha
        val octaves = s.swarmandalOctaves.coerceIn(1, 3)
        var noteIdx = 0
        for (oct in 0 until octaves) {
            if (activeVoices.size >= s.maxPolyphony) break
            baseScale.forEachIndexed { idx, swara ->
                val octaveShift = (oct * 12) + (if (ascending && idx == baseScale.lastIndex && swara == Swara.SA) 12 else 0)
                val cents = s.activeRaga.swaraCents[swara] ?: 0
                val freq = s.rootFreqHz * intervalRatio(swara.semitone + octaveShift, cents, s.scaleMode)
                activeVoices.add(
                    PluckVoice(
                        freqHz = freq,
                        gain = s.swarmandalVolume * 0.20f,
                        delaySamples = noteIdx * (SAMPLE_RATE * 0.075).toInt(),
                        decaySec = 2.1f,
                        pan = (s.swarmandalPan + (idx - baseScale.size / 2f) * 0.05f).coerceIn(-1f, 1f)
                    )
                )
                noteIdx++
            }
        }
    }

    fun triggerManjeeraHit(accent: Float = 1.0f) {
        ensureEngineRunningForManual()
        activeVoices.add(ManjeeraVoice(gain = state.manjeeraVolume * 0.28f * accent, pan = 0.35f))
    }

    private fun ensureEngineRunningForManual() {
        if (!running.get()) {
            start()
        }
    }

    private fun renderLoop(track: AudioTrack) {
        val pcm = ShortArray(BUFFER_FRAMES * 2)

        while (running.get()) {
            val s = state
            val fx = s.fxMap[InstrumentId.MASTER] ?: InstrumentFx()
            val reverbActive = fx.reverbEnabled
            val reverbMix = (if (reverbActive) fx.reverbWet.coerceIn(0f, 0.85f) else 0f)
            val reverbFb = (0.28f + fx.reverbRoomSize * 0.36f).coerceIn(0.2f, 0.72f)
            val eqActive = fx.eqEnabled
            val eqLow = fx.eqLow
            val eqHigh = fx.eqHigh
            val compActive = fx.compEnabled
            val compThresh = (0.15f + fx.compThreshold * 0.75f).coerceIn(0.15f, 0.9f)
            val compRatio = 1f + fx.compFactor * 6f
            val compAtt = (0.002f + fx.compAttack * 0.05f)
            val compRel = (0.0005f + (1f - fx.compRelease) * 0.008f)

            for (i in 0 until BUFFER_FRAMES) {
                if (s.isPlaying) {
                    scheduleAccompaniment(s)
                }

                var l = 0f
                var r = 0f
                val iter = activeVoices.iterator()
                while (iter.hasNext()) {
                    val v = iter.next()
                    val raw = v.nextSample()
                    if (v.done) {
                        activeVoices.remove(v)
                    } else {
                        val instFx = s.fxMap[v.instrumentId]
                        val sample = if (instFx != null && instFx.eqEnabled) {
                            val toneScale = 0.72f + instFx.eqMid * 0.56f
                            raw * toneScale
                        } else raw
                        val panAngle = ((v.pan.coerceIn(-1f, 1f) + 1f) * 0.5f) * (PI.toFloat() * 0.5f)
                        l += sample * kotlin.math.cos(panAngle)
                        r += sample * sin(panAngle)
                    }
                }

                // Light comb reverb
                if (reverbActive && reverbMix > 0.01f) {
                    val revIn = (l + r) * 0.5f
                    val d1 = reverbDelay1[revIdx1]
                    val d2 = reverbDelay2[revIdx2]
                    reverbDelay1[revIdx1] = revIn + d1 * reverbFb
                    reverbDelay2[revIdx2] = revIn + d2 * (reverbFb * 0.92f)
                    revIdx1 = (revIdx1 + 1) % reverbDelay1.size
                    revIdx2 = (revIdx2 + 1) % reverbDelay2.size
                    val wetL = d1 * fx.reverbWidth + d2 * (1f - fx.reverbWidth)
                    val wetR = d2 * fx.reverbWidth + d1 * (1f - fx.reverbWidth)
                    l = l * fx.reverbDry + wetL * reverbMix * 0.55f
                    r = r * fx.reverbDry + wetR * reverbMix * 0.55f
                }

                // Simple low/high tilt EQ
                if (eqActive) {
                    lowL += 0.08f * (l - lowL)
                    lowR += 0.08f * (r - lowR)
                    val highL = l - lowL
                    val highR = r - lowR
                    val lowGain = 0.65f + eqLow * 0.7f
                    val highGain = 0.65f + eqHigh * 0.7f
                    l = lowL * lowGain + highL * highGain
                    r = lowR * lowGain + highR * highGain
                }

                // Dynamics Compressor DSP
                if (compActive) {
                    val peak = maxOf(abs(l), abs(r))
                    compEnv += if (peak > compEnv) (peak - compEnv) * compAtt else (peak - compEnv) * compRel
                    if (compEnv > compThresh) {
                        val over = compEnv - compThresh
                        val target = compThresh + over / compRatio
                        val gain = (target / compEnv).coerceIn(0.15f, 1.0f)
                        l *= gain
                        r *= gain
                    }
                }

                l *= s.masterVolume
                r *= s.masterVolume

                // Soft analog saturation limiter
                val outL = tanh(l.toDouble()).toFloat()
                val outR = tanh(r.toDouble()).toFloat()

                pcm[i * 2] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                pcm[i * 2 + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                sampleCounter++
            }

            wavRecorder?.writePcm16Stereo(pcm, pcm.size)

            try {
                track.write(pcm, 0, pcm.size)
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun scheduleAccompaniment(s: YushalaUiState) {
        val rootHz = s.rootFreqHz

        // Tanpura 1
        if (s.tanpura1.enabled && sampleCounter >= nextTanpura1Sample) {
            triggerTanpuraString(s.tanpura1, rootHz, tanpura1StringIdx)
            val intervalSec = tanpuraIntervalSec(s.tanpura1.speed, s.tanpuraSpacing, tanpura1StringIdx)
            tanpura1StringIdx = (tanpura1StringIdx + 1) % 4
            nextTanpura1Sample = sampleCounter + (intervalSec * SAMPLE_RATE).toLong()
        }

        // Tanpura 2
        if (s.tanpura2.enabled && sampleCounter >= nextTanpura2Sample) {
            triggerTanpuraString(s.tanpura2, rootHz, tanpura2StringIdx)
            val intervalSec = tanpuraIntervalSec(s.tanpura2.speed, s.tanpuraSpacing, tanpura2StringIdx) + 0.08
            tanpura2StringIdx = (tanpura2StringIdx + 1) % 4
            nextTanpura2Sample = sampleCounter + (intervalSec * SAMPLE_RATE).toLong()
        }

        // Swarmandal auto-arpeggio
        if (s.swarmandalEnabled && sampleCounter >= nextSwarmandalSample) {
            triggerSwarmandalStrum(ascending = (sampleCounter / SAMPLE_RATE) % 2 == 0L)
            nextSwarmandalSample = sampleCounter + (s.swarmandalIntervalSeconds.coerceIn(4, 24) * SAMPLE_RATE.toLong())
        }

        // Vibraphone pad
        if (s.vibraphoneEnabled && sampleCounter >= nextVibeSample) {
            val vadiFreq = rootHz * intervalRatio(s.activeRaga.vadi.semitone, s.activeRaga.swaraCents[s.activeRaga.vadi] ?: 0, s.scaleMode)
            activeVoices.add(VibraphoneVoice(vadiFreq, s.vibraphoneVolume * 0.22f, 2.8f, 0.2f))
            nextVibeSample = sampleCounter + (3.2 * SAMPLE_RATE).toLong()
        }

        // Rhythm / Taal clock (Tabla, Harmonium Lehra, Manjeera)
        if (sampleCounter >= nextBeatSample) {
            val taal = s.activeTaal
            val current = beatIndex % taal.matras
            val isSam = current == 0
            val marker = taal.markers[current]

            if (s.tablaEnabled) {
                val bol = taal.bols.getOrElse(current) { TablaBol.REST }
                val accent = when {
                    isSam -> 1.0f
                    marker != null -> 0.88f
                    else -> 0.72f
                }
                val dayanFreq = s.tablaTunePitch.frequencyHz(s.a4Hz, s.fineTuneCents.toDouble())
                val bayanFreq = dayanFreq * 2.0.pow(s.bayanTuneOffset / 12.0) * 1.15
                spawnTablaBol(bol, dayanFreq, bayanFreq, s.tablaVolume, s.bayanVolume, s.tablaPan, accent)
            }

            val triggerManjeera = when (s.manjeeraCycle) {
                "Single stroke on Sam" -> isSam
                "Every beat" -> true
                "Off-beats" -> current % 2 == 1
                else -> marker != null || current % 2 == 0
            }
            if (s.manjeeraEnabled && triggerManjeera) {
                val accent = if (isSam) 1.0f else if (marker != null) 0.75f else 0.45f
                activeVoices.add(ManjeeraVoice(s.manjeeraVolume * 0.24f * accent, 0.35f))
                if (s.manjeeraSpeedMult >= 2) {
                    activeVoices.add(ManjeeraVoice(s.manjeeraVolume * 0.16f * accent, 0.30f))
                }
            }

            if (s.harmoniumEnabled) {
                val lehra = s.activeRaga.lehraDegrees
                val deg = lehra[current % lehra.size]
                val swara = Swara.fromSemitone(deg)
                val cents = s.activeRaga.swaraCents[swara] ?: 0
                val freq = rootHz * intervalRatio(deg, cents, s.scaleMode)
                val beatSec = (60.0 / s.bpm.coerceIn(20, 340)).toFloat()
                activeVoices.add(
                    HarmoniumVoice(
                        freqHz = freq,
                        gain = s.harmoniumVolume * (if (isSam) 0.34f else 0.26f),
                        durationSec = beatSec * 0.92f,
                        sustain = s.harmoniumSustain,
                        pan = s.harmoniumPan
                    )
                )
            }

            onBeatAdvanced(current, cycleCount)

            beatIndex++
            if (beatIndex % taal.matras == 0) {
                cycleCount++
                if (s.autoAccelerate && cycleCount % s.accelerateEveryCycles == 0 && s.bpm < s.accelerateTillBpm) {
                    onAutoAccelerate((s.bpm + s.accelerateStepBpm).coerceAtMost(s.accelerateTillBpm))
                }
            }

            val samplesPerBeat = (SAMPLE_RATE * 60.0 / s.bpm.coerceIn(20, 340)).toLong()
            nextBeatSample = sampleCounter + samplesPerBeat
        }
    }

    private fun tanpuraIntervalSec(speed: Float, spacing: String, stringIdx: Int): Double {
        val base = 0.72 + (1.0 - speed) * 0.95
        val mult = when (spacing) {
            "After 1st & last" -> if (stringIdx == 0 || stringIdx == 3) 1.45 else 0.92
            "Traditional" -> when (stringIdx) {
                0 -> 1.35
                3 -> 1.75
                else -> 0.85
            }
            else -> 1.0 // "Even"
        }
        return base * mult
    }

    private fun intervalRatio(semitone: Int, centsOffset: Int, scaleMode: String): Double {
        val norm = ((semitone % 12) + 12) % 12
        val octaveShift = (semitone - norm) / 12
        val baseRatio = if (scaleMode == "Natural") {
            // Pure Hindustani Just Intonation ratios
            when (norm) {
                0 -> 1.0
                1 -> 16.0 / 15.0
                2 -> 9.0 / 8.0
                3 -> 6.0 / 5.0
                4 -> 5.0 / 4.0
                5 -> 4.0 / 3.0
                6 -> 45.0 / 32.0
                7 -> 3.0 / 2.0
                8 -> 8.0 / 5.0
                9 -> 5.0 / 3.0
                10 -> 9.0 / 5.0
                11 -> 15.0 / 8.0
                else -> 1.0
            }
        } else {
            2.0.pow(norm / 12.0)
        }
        return baseRatio * 2.0.pow(octaveShift + centsOffset / 1200.0)
    }

    private fun triggerTanpuraString(t: TanpuraSettings, rootHz: Double, stringIdx: Int) {
        val cfg = t.strings.getOrElse(stringIdx) { return }
        val freq = rootHz * intervalRatio(cfg.semitoneOffset, 0, state.scaleMode)
        // Bass Sa gets slightly lower octave for authentic depth
        val finalFreq = if (cfg.semitoneOffset == 0 && cfg.label.contains("̣")) freq * 0.5 else if (cfg.index == 3 && cfg.semitoneOffset == 0) freq * 0.5 else freq
        val decaySec = 2.6f + cfg.decay * 2.8f
        activeVoices.add(
            TanpuraVoice(
                freqHz = finalFreq,
                gain = t.volume * cfg.gain * 0.26f,
                decaySeconds = decaySec,
                pan = t.pan,
                buzz = t.jawariBuzz
            )
        )
    }

    private fun spawnTablaBol(
        bol: TablaBol,
        dayanFreq: Double,
        bayanFreq: Double,
        tablaVol: Float,
        bayanVol: Float,
        pan: Float,
        accent: Float
    ) {
        if (bol == TablaBol.REST) return
        if (bol.hasDayan) {
            activeVoices.add(
                DayanVoice(
                    freqHz = if (bol == TablaBol.TUN) dayanFreq * 1.02 else dayanFreq,
                    gain = tablaVol * 0.42f * accent,
                    isOpen = bol.isOpen,
                    pan = pan + 0.12f
                )
            )
        }
        if (bol.hasBayan) {
            activeVoices.add(
                BayanVoice(
                    freqHz = bayanFreq,
                    gain = bayanVol * 0.48f * accent,
                    isOpen = bol.isOpen,
                    pan = pan - 0.15f
                )
            )
        }
    }

    private interface Voice {
        val instrumentId: InstrumentId get() = InstrumentId.MASTER
        val pan: Float
        val done: Boolean
        fun nextSample(): Float
    }

    private class TanpuraVoice(
        private val freqHz: Double,
        private val gain: Float,
        decaySeconds: Float,
        override val pan: Float,
        private val buzz: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * decaySeconds).toInt()
        private val phaseOffset = Random.nextDouble(0.0, TWO_PI)
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val env = (1.0 - exp(-t * 14.0)) * exp(-t * (2.6 / (maxAge.toDouble() / SAMPLE_RATE)))
            // Jawari shimmer: gentle upper harmonics modulated slightly over time
            val jawariMod = 1.0 + 0.35 * buzz * sin(TWO_PI * 1.4 * t)
            val s1 = sin(TWO_PI * freqHz * t + phaseOffset)
            val s2 = 0.55 * sin(TWO_PI * freqHz * 2.0 * t)
            val s3 = 0.30 * jawariMod * sin(TWO_PI * freqHz * 3.0 * t)
            val s4 = 0.22 * buzz * sin(TWO_PI * freqHz * 4.0 * t)
            val s5 = 0.16 * buzz * sin(TWO_PI * freqHz * 5.0 * t)
            val s6 = 0.10 * buzz * sin(TWO_PI * freqHz * 6.0 * t)
            age++
            return ((s1 + s2 + s3 + s4 + s5 + s6) * 0.45 * env * gain).toFloat()
        }
    }

    private class DayanVoice(
        private val freqHz: Double,
        private val gain: Float,
        private val isOpen: Boolean,
        override val pan: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * (if (isOpen) 0.65 else 0.12)).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val decayRate = if (isOpen) 7.5 else 38.0
            val env = exp(-t * decayRate)
            val click = if (t < 0.012) (Random.nextFloat() * 2f - 1f) * exp(-t * 320.0).toFloat() * 0.45f else 0f
            val body = sin(TWO_PI * freqHz * t) +
                0.45 * sin(TWO_PI * freqHz * 2.02 * t) * exp(-t * 4.0) +
                0.18 * sin(TWO_PI * freqHz * 3.05 * t) * exp(-t * 9.0)
            age++
            return ((body * env * 0.65 + click) * gain).toFloat()
        }
    }

    private class BayanVoice(
        private val freqHz: Double,
        private val gain: Float,
        private val isOpen: Boolean,
        override val pan: Float
    ) : Voice {
        private var age = 0
        private var phase = 0.0
        private val maxAge = (SAMPLE_RATE * (if (isOpen) 0.58 else 0.11)).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val env = exp(-t * (if (isOpen) 5.2 else 34.0))
            // Authentic Dagga upward pitch glide on open stroke
            val glide = if (isOpen) freqHz * (0.78 + 0.34 * (1.0 - exp(-t * 9.0))) else freqHz * 1.35
            phase += TWO_PI * glide / SAMPLE_RATE
            val slap = if (t < 0.01) (Random.nextFloat() * 2f - 1f) * exp(-t * 260.0).toFloat() * 0.3f else 0f
            val s = sin(phase) * 0.9 + sin(phase * 2.0) * 0.18
            age++
            return ((s * env + slap) * gain).toFloat()
        }
    }

    private class HarmoniumVoice(
        private val freqHz: Double,
        private val gain: Float,
        durationSec: Float,
        private val sustain: Float,
        override val pan: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * durationSec.coerceAtLeast(0.15f)).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val total = maxAge.toDouble() / SAMPLE_RATE
            val attack = (t / 0.035).coerceIn(0.0, 1.0)
            val release = ((total - t) / (0.08 + sustain * 0.25)).coerceIn(0.0, 1.0)
            val env = attack * release
            val reed = sin(TWO_PI * freqHz * t) +
                0.42 * sin(TWO_PI * freqHz * 2.0 * t) +
                0.28 * sin(TWO_PI * freqHz * 3.0 * t) +
                0.10 * sin(TWO_PI * freqHz * 4.0 * t)
            age++
            return (reed * 0.42 * env * gain).toFloat()
        }
    }

    private class PluckVoice(
        private val freqHz: Double,
        private val gain: Float,
        private var delaySamples: Int,
        decaySec: Float,
        override val pan: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * decaySec).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            if (delaySamples > 0) {
                delaySamples--
                return 0f
            }
            val t = age.toDouble() / SAMPLE_RATE
            val env = exp(-t * 2.8)
            val s = sin(TWO_PI * freqHz * t) +
                0.48 * sin(TWO_PI * freqHz * 2.0 * t) * exp(-t * 2.0) +
                0.25 * sin(TWO_PI * freqHz * 3.0 * t) * exp(-t * 4.0)
            age++
            return (s * 0.45 * env * gain).toFloat()
        }
    }

    private class ManjeeraVoice(
        private val gain: Float,
        override val pan: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * 0.48).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val env = exp(-t * 10.5)
            val bell = sin(TWO_PI * 2420.0 * t) * 0.45 +
                sin(TWO_PI * 3980.0 * t) * 0.35 +
                sin(TWO_PI * 6120.0 * t) * 0.25 +
                sin(TWO_PI * 8430.0 * t) * 0.15
            age++
            return (bell * env * gain).toFloat()
        }
    }

    private class VibraphoneVoice(
        private val freqHz: Double,
        private val gain: Float,
        decaySec: Float,
        override val pan: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * decaySec).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val tremolo = 0.8 + 0.2 * sin(TWO_PI * 4.8 * t)
            val env = (1.0 - exp(-t * 45.0)) * exp(-t * 1.4)
            val tone = sin(TWO_PI * freqHz * t) + 0.22 * sin(TWO_PI * freqHz * 3.98 * t) * exp(-t * 5.0)
            age++
            return (tone * tremolo * env * gain).toFloat()
        }
    }
}
