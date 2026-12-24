package com.yushala.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.yushala.app.data.InstrumentFx
import com.yushala.app.data.InstrumentId
import com.yushala.app.data.Swara
import com.yushala.app.data.TablaBol
import com.yushala.app.data.TanpuraSettings
import com.yushala.app.data.TanpuraStringPreset
import com.yushala.app.data.YushalaUiState
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

private const val SAMPLE_RATE = 44100
private const val BUFFER_FRAMES = 512
private const val TWO_PI = 2.0 * PI

/**
 * Clean-room hybrid real-time 44.1 kHz stereo audio engine for Indian classical accompaniment.
 * Blends bundled MIT-licensed acoustic recordings (AcousticSampleBank) with physical-modeling
 * DSP voices (jawari tanpura, Bessel syahi tabla fallback, triple-reed harmonium, swarmandal,
 * manjeera, vibraphone) feeding a warm stereo Schroeder/Freeverb concert-room reverb.
 */
class YushalaAudioEngine(
    private val onBeatAdvanced: (beatIndex: Int, cycleCount: Int) -> Unit,
    private val onAutoAccelerate: (newBpm: Int) -> Unit,
    private val sampleBank: AcousticSampleBank? = null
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

    // Continuous acoustic tanpura bed (fades in smoothly when Pa-Sa-Sa-Sa is active)
    private var tanpuraBedPhase = 0.0
    private var tanpuraBedGain = 0f
    private var tanpuraBedLow = 0f

    // True stereo Schroeder/Freeverb concert room (4 damped combs + 2 allpasses per channel)
    private val roomReverb = StereoRoomReverb()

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

    // Master 1-pole tilt EQ state
    private var lowL = 0f
    private var lowR = 0f

    // Gentle DC blocker state (prevents offset buildup from asymmetric jawari waveshaping)
    private var dcPrevInL = 0f
    private var dcPrevOutL = 0f
    private var dcPrevInR = 0f
    private var dcPrevOutR = 0f

    fun updateState(newState: YushalaUiState) {
        val wasPlaying = state.isPlaying
        state = newState
        if (newState.isPlaying && !wasPlaying) {
            start()
        } else if (!newState.isPlaying && wasPlaying) {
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
        tanpuraBedGain = 0f
        roomReverb.reset()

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
        tanpuraBedGain = 0f
    }

    fun auditionPitch(freqHz: Double) {
        ensureEngineRunningForManual()
        activeVoices.add(
            TanpuraVoice(
                instrumentId = InstrumentId.TANPURA_1,
                freqHz = freqHz,
                gain = 0.44f,
                decaySeconds = 2.0f,
                pan = 0f,
                buzz = 0.50f
            )
        )
    }

    fun triggerTablaBol(bol: TablaBol) {
        ensureEngineRunningForManual()
        val s = state
        val dayanFreq = s.tablaTunePitch.frequencyHz(s.a4Hz, s.fineTuneCents.toDouble())
        val bayanFreq = dayanFreq * 2.0.pow(s.bayanTuneOffset / 12.0) * 1.12
        spawnTablaBol(bol, dayanFreq, bayanFreq, s.tablaVolume, s.bayanVolume, s.tablaPan, 1.0f, humanize = false)
    }

    fun triggerHarmoniumNote(semitoneOffset: Int, durationSec: Float = 0.9f) {
        ensureEngineRunningForManual()
        val s = state
        val swara = Swara.fromSemitone(semitoneOffset)
        val cents = s.activeRaga.swaraCents[swara] ?: 0
        val freq = s.rootFreqHz * intervalRatio(semitoneOffset, cents, s.scaleMode)
        spawnHarmoniumNote(freq, s.harmoniumVolume * 0.44f, durationSec, s.harmoniumSustain, s.harmoniumPan)
    }

    private fun spawnHarmoniumNote(
        freqHz: Double,
        gain: Float,
        durationSec: Float,
        sustain: Float,
        pan: Float
    ) {
        val clip = sampleBank?.nearestHarmoniumClip(freqHz)
        if (clip != null) {
            val rate = sampleBank.computePlaybackRate(
                clip = clip,
                targetHz = freqHz,
                outputSampleRate = SAMPLE_RATE,
                foldOctave = false,
                minRate = 0.20,
                maxRate = 1.85
            )
            activeVoices.add(
                SampledHarmoniumVoice(
                    clip = clip,
                    playbackRate = rate,
                    gain = gain * 1.18f,
                    durationSec = durationSec,
                    sustain = sustain,
                    pan = pan
                )
            )
        } else {
            activeVoices.add(
                HarmoniumVoice(
                    freqHz = freqHz,
                    gain = gain,
                    durationSec = durationSec,
                    sustain = sustain,
                    pan = pan
                )
            )
        }
    }

    fun triggerSwarmandalStrum(ascending: Boolean = true) {
        ensureEngineRunningForManual()
        val s = state
        // Layer a real recorded CC0 Swarmandal strum when the optional pack is installed
        val strumClip = sampleBank?.nextSwarmandalStrum()
        if (strumClip != null) {
            val strumRate = sampleBank.computePlaybackRate(
                clip = strumClip,
                targetHz = s.rootFreqHz,
                outputSampleRate = SAMPLE_RATE,
                foldOctave = true,
                minRate = 0.72,
                maxRate = 1.40
            )
            activeVoices.add(
                SampledOneShotVoice(
                    instrumentId = InstrumentId.SWARMANDAL,
                    clip = strumClip,
                    playbackRate = strumRate,
                    gain = s.swarmandalVolume * 0.34f,
                    pan = s.swarmandalPan
                )
            )
        }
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
                        gain = s.swarmandalVolume * (if (strumClip != null) 0.14f else 0.20f),
                        delaySamples = noteIdx * (SAMPLE_RATE * 0.068).toInt() + Random.nextInt(0, 120),
                        decaySec = 2.3f,
                        pan = (s.swarmandalPan + (idx - baseScale.size / 2f) * 0.06f).coerceIn(-1f, 1f)
                    )
                )
                noteIdx++
            }
        }
    }

    fun triggerManjeeraHit(accent: Float = 1.0f) {
        ensureEngineRunningForManual()
        spawnManjeera(state.manjeeraVolume * 0.28f * accent, 0.35f)
    }

    private fun spawnManjeera(gain: Float, pan: Float, delaySamples: Int = 0) {
        val clip = sampleBank?.nextManjeeraClip()
        if (clip != null) {
            activeVoices.add(
                SampledManjeeraVoice(
                    clip = clip,
                    gain = gain * 1.15f,
                    pan = pan,
                    delaySamples = delaySamples,
                    rate = Random.nextDouble(0.985, 1.015)
                )
            )
        } else {
            activeVoices.add(ManjeeraVoice(gain = gain, pan = pan))
        }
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
            val reverbMix = if (reverbActive) fx.reverbWet.coerceIn(0f, 0.85f) else 0f
            val reverbFb = (0.68f + fx.reverbRoomSize * 0.22f).coerceIn(0.55f, 0.90f)
            val eqActive = fx.eqEnabled
            val eqLow = fx.eqLow
            val eqHigh = fx.eqHigh
            val compActive = fx.compEnabled
            val compThresh = (0.15f + fx.compThreshold * 0.75f).coerceIn(0.15f, 0.9f)
            val compRatio = 1f + fx.compFactor * 6f
            val compAtt = 0.002f + fx.compAttack * 0.05f
            val compRel = 0.0005f + (1f - fx.compRelease) * 0.008f

            // Continuous acoustic tanpura bed (Pa-Sa-Sa-Sa natural drone texture)
            val tanpuraClip = sampleBank?.tanpuraLoop
            val useAcousticBed = s.isPlaying &&
                s.tanpura1.enabled &&
                tanpuraClip != null &&
                s.tanpura1.preset == TanpuraStringPreset.PA_SA_SA_SA
            val targetBedGain = if (useAcousticBed) s.tanpura1.volume * 0.30f else 0f
            val bedRate = if (tanpuraClip != null) {
                sampleBank.computePlaybackRate(
                    clip = tanpuraClip,
                    targetHz = s.rootFreqHz,
                    outputSampleRate = SAMPLE_RATE,
                    foldOctave = true,
                    minRate = 0.70,
                    maxRate = 1.42
                )
            } else 1.0
            val bedPanAngle = ((s.tanpura1.pan.coerceIn(-1f, 1f) + 1f) * 0.5f) * (PI.toFloat() * 0.5f)
            val bedPanL = cos(bedPanAngle)
            val bedPanR = sin(bedPanAngle)
            val tanpura1Fx = s.fxMap[InstrumentId.TANPURA_1]
            val bedFxScale = if (tanpura1Fx != null && tanpura1Fx.eqEnabled) {
                0.72f + tanpura1Fx.eqMid * 0.56f
            } else 1f
            val bedWarmthCoeff = (0.18f + s.tanpura1.jawariBuzz.coerceIn(0f, 1f) * 0.52f)

            for (i in 0 until BUFFER_FRAMES) {
                if (s.isPlaying) {
                    scheduleAccompaniment(s)
                }

                var l = 0f
                var r = 0f

                // Blend real acoustic tanpura recording smoothly when Pa-Sa-Sa-Sa is active
                tanpuraBedGain += (targetBedGain - tanpuraBedGain) * 0.0012f
                if (tanpuraClip != null && tanpuraBedGain > 0.0004f) {
                    val rawBed = sampleBank.sampleLoopLinear(tanpuraClip.pcm, tanpuraBedPhase)
                    tanpuraBedPhase += bedRate
                    if (tanpuraBedPhase >= tanpuraClip.pcm.size) {
                        tanpuraBedPhase -= tanpuraClip.pcm.size
                    }
                    // Jawari tone tilt controls upper shimmer naturally
                    tanpuraBedLow += bedWarmthCoeff * (rawBed - tanpuraBedLow)
                    val bedSample = tanpuraBedLow * tanpuraBedGain * bedFxScale
                    // Subtle stereo drift keeps drone wide like a real dual-mic studio room
                    val drift = 0.08f * sin(sampleCounter.toDouble() * 0.000035).toFloat()
                    l += bedSample * (bedPanL * (1f - drift))
                    r += bedSample * (bedPanR * (1f + drift))
                }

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
                        l += sample * cos(panAngle)
                        r += sample * sin(panAngle)
                    }
                }

                // True stereo damped Schroeder/Freeverb room reverb
                if (reverbActive && reverbMix > 0.01f) {
                    roomReverb.process(l, r, reverbFb, 0.28f, fx.reverbWidth)
                    l = l * fx.reverbDry + roomReverb.outL * reverbMix * 0.58f
                    r = r * fx.reverbDry + roomReverb.outR * reverbMix * 0.58f
                }

                // DC block (cleans subtle asymmetry from jawari nonlinear bridge)
                val cleanL = l - dcPrevInL + 0.996f * dcPrevOutL
                dcPrevInL = l; dcPrevOutL = cleanL; l = cleanL
                val cleanR = r - dcPrevInR + 0.996f * dcPrevOutR
                dcPrevInR = r; dcPrevOutR = cleanR; r = cleanR

                // Master low/high tilt EQ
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
        val hasAcousticBed = s.tanpura1.enabled &&
            sampleBank?.tanpuraLoop != null &&
            s.tanpura1.preset == TanpuraStringPreset.PA_SA_SA_SA

        // Tanpura 1 individual strings (lowered gently when real acoustic bed is layered underneath)
        if (s.tanpura1.enabled && sampleCounter >= nextTanpura1Sample) {
            val layerScale = if (hasAcousticBed) 0.58f else 1.0f
            triggerTanpuraString(InstrumentId.TANPURA_1, s.tanpura1, rootHz, tanpura1StringIdx, layerScale)
            val intervalSec = tanpuraIntervalSec(s.tanpura1.speed, s.tanpuraSpacing, tanpura1StringIdx)
            val jitter = Random.nextDouble(-0.012, 0.012) // subtle human pluck drift
            tanpura1StringIdx = (tanpura1StringIdx + 1) % 4
            nextTanpura1Sample = sampleCounter + ((intervalSec + jitter).coerceAtLeast(0.25) * SAMPLE_RATE).toLong()
        }

        // Tanpura 2
        if (s.tanpura2.enabled && sampleCounter >= nextTanpura2Sample) {
            triggerTanpuraString(InstrumentId.TANPURA_2, s.tanpura2, rootHz, tanpura2StringIdx, 1.0f)
            val intervalSec = tanpuraIntervalSec(s.tanpura2.speed, s.tanpuraSpacing, tanpura2StringIdx) + 0.08
            val jitter = Random.nextDouble(-0.014, 0.014)
            tanpura2StringIdx = (tanpura2StringIdx + 1) % 4
            nextTanpura2Sample = sampleCounter + ((intervalSec + jitter).coerceAtLeast(0.25) * SAMPLE_RATE).toLong()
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
                val baseAccent = when {
                    isSam -> 1.0f
                    marker != null -> 0.88f
                    else -> 0.72f
                }
                val velHumanize = if (isSam) 1.0f else Random.nextFloat() * 0.10f + 0.95f
                val dayanFreq = s.tablaTunePitch.frequencyHz(s.a4Hz, s.fineTuneCents.toDouble())
                val bayanFreq = dayanFreq * 2.0.pow(s.bayanTuneOffset / 12.0) * 1.15
                spawnTablaBol(
                    bol = bol,
                    dayanFreq = dayanFreq,
                    bayanFreq = bayanFreq,
                    tablaVol = s.tablaVolume,
                    bayanVol = s.bayanVolume,
                    pan = s.tablaPan,
                    accent = baseAccent * velHumanize,
                    humanize = !isSam
                )
            }

            val triggerManjeera = when (s.manjeeraCycle) {
                "Single stroke on Sam" -> isSam
                "Every beat" -> true
                "Off-beats" -> current % 2 == 1
                else -> marker != null || current % 2 == 0
            }
            if (s.manjeeraEnabled && triggerManjeera) {
                val accent = if (isSam) 1.0f else if (marker != null) 0.76f else 0.48f
                spawnManjeera(s.manjeeraVolume * 0.24f * accent, 0.35f)
                if (s.manjeeraSpeedMult >= 2) {
                    val subOffset = (SAMPLE_RATE * 30.0 / s.bpm.coerceIn(20, 340)).toInt()
                    spawnManjeera(s.manjeeraVolume * 0.15f * accent, 0.28f, delaySamples = subOffset)
                }
            }

            if (s.harmoniumEnabled) {
                val lehra = s.activeRaga.lehraDegrees
                val deg = lehra[current % lehra.size]
                val swara = Swara.fromSemitone(deg)
                val cents = s.activeRaga.swaraCents[swara] ?: 0
                val freq = rootHz * intervalRatio(deg, cents, s.scaleMode)
                val beatSec = (60.0 / s.bpm.coerceIn(20, 340)).toFloat()
                spawnHarmoniumNote(
                    freqHz = freq,
                    gain = s.harmoniumVolume * (if (isSam) 0.36f else 0.28f),
                    durationSec = beatSec * 0.94f,
                    sustain = s.harmoniumSustain,
                    pan = s.harmoniumPan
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

    private fun triggerTanpuraString(
        instId: InstrumentId,
        t: TanpuraSettings,
        rootHz: Double,
        stringIdx: Int,
        layerScale: Float
    ) {
        val cfg = t.strings.getOrElse(stringIdx) { return }
        val freq = rootHz * intervalRatio(cfg.semitoneOffset, 0, state.scaleMode)
        val finalFreq = if (cfg.semitoneOffset == 0 && (cfg.label.contains("̣") || cfg.index == 3)) freq * 0.5 else freq
        val decaySec = 2.8f + cfg.decay * 3.0f
        val panPos = (t.pan + (stringIdx - 1.5f) * 0.05f).coerceIn(-1f, 1f)
        // Layer real CC0 Tanpura pluck recording when the downloadable pack is installed
        val cc0Clip = sampleBank?.nearestTanpuraPluck(finalFreq)
        if (cc0Clip != null) {
            val rate = sampleBank.computePlaybackRate(
                clip = cc0Clip,
                targetHz = finalFreq,
                outputSampleRate = SAMPLE_RATE,
                foldOctave = true,
                minRate = 0.72,
                maxRate = 1.40
            )
            activeVoices.add(
                SampledOneShotVoice(
                    instrumentId = instId,
                    clip = cc0Clip,
                    playbackRate = rate,
                    gain = t.volume * cfg.gain * 0.36f * layerScale,
                    pan = panPos
                )
            )
        }
        activeVoices.add(
            TanpuraVoice(
                instrumentId = instId,
                freqHz = finalFreq,
                gain = t.volume * cfg.gain * (if (cc0Clip != null) 0.14f else 0.25f) * layerScale,
                decaySeconds = decaySec,
                pan = panPos,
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
        accent: Float,
        humanize: Boolean
    ) {
        if (bol == TablaBol.REST) return
        val humanDelay = if (humanize) Random.nextInt(0, 145) else 0 // up to ~3.3ms natural swing

        // Prefer real MIT-licensed acoustic round-robin recordings when loaded
        val clip = sampleBank?.nextTablaClip(bol)
        if (clip != null) {
            val isPureBayan = bol.hasBayan && !bol.hasDayan
            val targetHz = when {
                isPureBayan -> bayanFreq * 0.68
                dayanFreq < 200.0 -> dayanFreq * 2.0 // fold male Sa octave up to Dayan head register (~C4-G4)
                else -> dayanFreq
            }
            val rate = sampleBank.computePlaybackRate(
                clip = clip,
                targetHz = if (bol == TablaBol.TUN) targetHz * 1.02 else targetHz,
                outputSampleRate = SAMPLE_RATE,
                foldOctave = true,
                minRate = 0.72,
                maxRate = 1.42
            ) * (if (humanize) Random.nextDouble(0.992, 1.008) else 1.0)

            val compositeGain = when {
                bol.hasDayan && bol.hasBayan -> (tablaVol * 0.55f + bayanVol * 0.45f) * 0.72f
                bol.hasBayan -> bayanVol * 0.74f
                else -> tablaVol * 0.68f
            } * accent
            val bolPan = when {
                bol.hasBayan && !bol.hasDayan -> (pan - 0.16f).coerceIn(-1f, 1f)
                bol.hasDayan && !bol.hasBayan -> (pan + 0.14f).coerceIn(-1f, 1f)
                else -> pan
            }
            activeVoices.add(
                SampledTablaVoice(
                    clip = clip,
                    playbackRate = rate,
                    gain = compositeGain,
                    pan = bolPan,
                    delaySamples = humanDelay
                )
            )
            return
        }

        // Physical-modeling fallback (Bessel syahi modes + gliding bayan membrane)
        if (bol.hasDayan) {
            activeVoices.add(
                DayanVoice(
                    freqHz = if (bol == TablaBol.TUN) dayanFreq * 1.02 else dayanFreq,
                    gain = tablaVol * 0.44f * accent,
                    isOpen = bol.isOpen,
                    pan = (pan + 0.12f).coerceIn(-1f, 1f),
                    delaySamples = humanDelay
                )
            )
        }
        if (bol.hasBayan) {
            activeVoices.add(
                BayanVoice(
                    freqHz = bayanFreq,
                    gain = bayanVol * 0.50f * accent,
                    isOpen = bol.isOpen,
                    pan = (pan - 0.15f).coerceIn(-1f, 1f),
                    delaySamples = humanDelay
                )
            )
        }
    }

    private interface Voice {
        val instrumentId: InstrumentId
        val pan: Float
        val done: Boolean
        fun nextSample(): Float
    }

    /**
     * Generic one-shot acoustic sample voice for downloaded CC0 Tanpura plucks and Swarmandal strums.
     */
    private class SampledOneShotVoice(
        override val instrumentId: InstrumentId,
        private val clip: AcousticSampleBank.SampleClip,
        private val playbackRate: Double,
        private val gain: Float,
        override val pan: Float
    ) : Voice {
        private var pos = 0.0
        private val pcm = clip.pcm
        private val fadeInLen = 64
        private val fadeOutLen = 441 // ~10ms smooth tail
        override val done: Boolean get() = pos >= pcm.size - 1

        override fun nextSample(): Float {
            val idx = pos.toInt()
            if (idx >= pcm.size - 1) return 0f
            val frac = (pos - idx).toFloat()
            var s = pcm[idx] + (pcm[idx + 1] - pcm[idx]) * frac
            if (idx < fadeInLen) s *= idx.toFloat() / fadeInLen
            val rem = pcm.size - idx
            if (rem < fadeOutLen) s *= rem.toFloat() / fadeOutLen
            pos += playbackRate
            return s * gain
        }
    }

    /**
     * Plays a real acoustic tabla bol WAV sample with linear-interpolated pitch tuning.
     */
    private class SampledTablaVoice(
        private val clip: AcousticSampleBank.SampleClip,
        private val playbackRate: Double,
        private val gain: Float,
        override val pan: Float,
        private var delaySamples: Int = 0
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.TABLA
        private var pos = 0.0
        private val pcm = clip.pcm
        private val fadeLen = 264 // ~6ms anti-click tail
        override val done: Boolean get() = pos >= pcm.size - 1

        override fun nextSample(): Float {
            if (delaySamples > 0) {
                delaySamples--
                return 0f
            }
            val idx = pos.toInt()
            if (idx >= pcm.size - 1) return 0f
            val frac = (pos - idx).toFloat()
            var s = pcm[idx] + (pcm[idx + 1] - pcm[idx]) * frac
            val remaining = pcm.size - idx
            if (remaining < fadeLen) {
                s *= remaining.toFloat() / fadeLen
            }
            pos += playbackRate
            return s * gain
        }
    }

    /**
     * Plays a real acoustic manjeera / ghungru cymbal hit.
     */
    private class SampledManjeeraVoice(
        private val clip: AcousticSampleBank.SampleClip,
        private val gain: Float,
        override val pan: Float,
        private var delaySamples: Int = 0,
        private val rate: Double = 1.0
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.MANJEERA
        private var pos = 0.0
        private val pcm = clip.pcm
        override val done: Boolean get() = pos >= pcm.size - 1

        override fun nextSample(): Float {
            if (delaySamples > 0) {
                delaySamples--
                return 0f
            }
            val idx = pos.toInt()
            if (idx >= pcm.size - 1) return 0f
            val frac = (pos - idx).toFloat()
            val s = pcm[idx] + (pcm[idx + 1] - pcm[idx]) * frac
            pos += rate
            return s * gain
        }
    }

    /**
     * Physical-modeling Tanpura string with nonlinear jawari bridge dispersion,
     * subtle beating harmonic partials, fingernail transient, and hollow gourd body tilt.
     */
    private class TanpuraVoice(
        override val instrumentId: InstrumentId,
        private val freqHz: Double,
        private val gain: Float,
        decaySeconds: Float,
        override val pan: Float,
        private val buzz: Float
    ) : Voice {
        private var age = 0
        private val maxAge = (SAMPLE_RATE * decaySeconds).toInt()
        private val p1 = Random.nextDouble(0.0, TWO_PI)
        private val p2 = Random.nextDouble(0.0, TWO_PI)
        private val driftRate = Random.nextDouble(0.32, 0.78)
        private var gourdLp = 0.0
        private var bodyLp = 0.0
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val dur = maxAge.toDouble() / SAMPLE_RATE
            val env = (1.0 - exp(-t * 20.0)) * exp(-t * (2.35 / dur))
            // Slow thread-bridge phase modulation simulates authentic sweeping jawari overtones
            val bridgeSweep = 0.55 + 0.45 * sin(TWO_PI * driftRate * t + p2)
            val shimmer = buzz * bridgeSweep

            val s1 = sin(TWO_PI * freqHz * t + p1)
            val s2 = 0.58 * sin(TWO_PI * freqHz * 2.0012 * t + p1 * 0.5)
            val s3 = 0.34 * (0.75 + 0.55 * shimmer) * sin(TWO_PI * freqHz * 3.0028 * t)
            val s4 = 0.24 * shimmer * sin(TWO_PI * freqHz * 4.0052 * t)
            val s5 = 0.18 * shimmer * sin(TWO_PI * freqHz * 5.0085 * t) * exp(-t * 0.45)
            val s6 = 0.12 * shimmer * sin(TWO_PI * freqHz * 6.013 * t) * exp(-t * 0.75)
            val s7 = 0.08 * shimmer * sin(TWO_PI * freqHz * 7.018 * t) * exp(-t * 1.1)
            val s8 = 0.05 * shimmer * sin(TWO_PI * freqHz * 8.024 * t) * exp(-t * 1.5)

            var raw = (s1 + s2 + s3 + s4 + s5 + s6 + s7 + s8) * 0.38
            // Asymmetric soft-clip mimics string grazing the curved bone jawari bridge
            if (buzz > 0.05f) {
                val drive = 1.0 + buzz * 1.35
                raw = tanh((raw + 0.08 * buzz * raw * raw) * drive) / tanh(drive)
            }
            // Brief fingernail pluck transient
            val nail = if (t < 0.011) (Random.nextDouble(-1.0, 1.0)) * exp(-t * 340.0) * 0.16 else 0.0
            // Dual low-pass warmth shaping resembling a hollow pumpkin tumbi body
            gourdLp += 0.16 * (raw - gourdLp)
            bodyLp += 0.032 * (raw - bodyLp)
            val shaped = raw * 0.42 + gourdLp * 0.40 + bodyLp * 0.30 + nail
            age++
            return (shaped * env * gain).toFloat()
        }
    }

    /**
     * Physical-modeling Dayan fallback using Bessel-weighted syahi membrane modes.
     */
    private class DayanVoice(
        private val freqHz: Double,
        private val gain: Float,
        private val isOpen: Boolean,
        override val pan: Float,
        private var delaySamples: Int = 0
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.TABLA
        private var age = 0
        private val maxAge = (SAMPLE_RATE * (if (isOpen) 0.72 else 0.13)).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            if (delaySamples > 0) {
                delaySamples--
                return 0f
            }
            val t = age.toDouble() / SAMPLE_RATE
            val headHz = if (freqHz < 190.0) freqHz * 2.0 else freqHz
            val decayRate = if (isOpen) 6.4 else 38.0
            val env = exp(-t * decayRate)
            val click = if (t < 0.014) (Random.nextFloat() * 2f - 1f) * exp(-t * 290.0).toFloat() * 0.42f else 0f
            // Authentic syahi-loaded circular drumhead modal ratios
            val body = sin(TWO_PI * headHz * t) * 0.85 +
                0.42 * sin(TWO_PI * headHz * 1.593 * t) * exp(-t * 8.5) +
                0.50 * sin(TWO_PI * headHz * 2.004 * t) * exp(-t * 4.2) +
                0.20 * sin(TWO_PI * headHz * 2.653 * t) * exp(-t * 14.0) +
                0.12 * sin(TWO_PI * headHz * 2.917 * t) * exp(-t * 18.0)
            age++
            return ((body * env * 0.56 + click) * gain).toFloat()
        }
    }

    /**
     * Physical-modeling Bayan (Dagga) fallback with wrist-pressure pitch glide and slap.
     */
    private class BayanVoice(
        private val freqHz: Double,
        private val gain: Float,
        private val isOpen: Boolean,
        override val pan: Float,
        private var delaySamples: Int = 0
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.TABLA
        private var age = 0
        private var phase = 0.0
        private val maxAge = (SAMPLE_RATE * (if (isOpen) 0.65 else 0.12)).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            if (delaySamples > 0) {
                delaySamples--
                return 0f
            }
            val t = age.toDouble() / SAMPLE_RATE
            val env = exp(-t * (if (isOpen) 4.6 else 32.0))
            val baseHz = (freqHz * 0.68).coerceIn(68.0, 125.0)
            val glide = if (isOpen) baseHz * (0.82 + 0.30 * (1.0 - exp(-t * 8.5))) else baseHz * 1.4
            phase += TWO_PI * glide / SAMPLE_RATE
            val slap = if (t < 0.012) (Random.nextFloat() * 2f - 1f) * exp(-t * 240.0).toFloat() * 0.30f else 0f
            val s = sin(phase) * 0.88 + sin(phase * 1.58) * 0.22 * exp(-t * 10.0) + sin(phase * 2.02) * 0.16
            age++
            return ((s * env + slap) * gain).toFloat()
        }
    }

    /**
     * Plays a real recorded Indian Harmonium anchor reed resampled cleanly to the exact target frequency,
     * with seamless equal-power sustain looping for long vilambit notes and subtle bellows swell.
     */
    private class SampledHarmoniumVoice(
        private val clip: AcousticSampleBank.SampleClip,
        private val playbackRate: Double,
        private val gain: Float,
        durationSec: Float,
        private val sustain: Float,
        override val pan: Float
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.HARMONIUM
        private var age = 0
        private var pos = 0.0
        private val maxAge = (SAMPLE_RATE * durationSec.coerceAtLeast(0.18f)).toInt()
        private val pcm = clip.pcm
        private val loopStart = (pcm.size * 0.26).toInt().coerceAtLeast(0)
        private val loopEnd = (pcm.size * 0.88).toInt().coerceAtMost(pcm.size - 2)
        private val xfade = (pcm.size * 0.08).toInt().coerceAtLeast(128)
        private var boxLp = 0f
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val total = maxAge.toDouble() / SAMPLE_RATE
            val attack = (t / 0.032).coerceIn(0.0, 1.0)
            val release = ((total - t) / (0.08 + sustain * 0.22)).coerceIn(0.0, 1.0)
            val env = (attack * release).toFloat()
            val bellows = (0.95 + 0.05 * sin(TWO_PI * 2.1 * t)).toFloat()

            if (pos >= loopEnd) {
                pos = loopStart + (pos - loopEnd)
            }
            val idx = pos.toInt().coerceIn(0, pcm.size - 2)
            val frac = (pos - idx).toFloat()
            var s = pcm[idx] + (pcm[idx + 1] - pcm[idx]) * frac
            // Equal-power crossfade near loop end back into loopStart for click-free sustains
            if (idx >= loopEnd - xfade && loopStart + xfade < pcm.size) {
                val progress = ((idx - (loopEnd - xfade)).toFloat() / xfade).coerceIn(0f, 1f)
                val wrapIdx = (loopStart - xfade + (idx - (loopEnd - xfade))).coerceIn(0, pcm.size - 2)
                val wrapS = pcm[wrapIdx]
                val gOut = cos(progress * (PI.toFloat() * 0.5f))
                val gIn = sin(progress * (PI.toFloat() * 0.5f))
                s = s * gOut + wrapS * gIn
            }
            // Subtle cabinet warmth smoothing prevents aliasing artifacts on upward shifts
            boxLp += 0.42f * (s - boxLp)
            pos += playbackRate
            age++
            return boxLp * bellows * env * gain
        }
    }

    /**
     * Triple-reed detuned Harmonium fallback voice with wood-box warmth filter and subtle bellows breath.
     */
    private class HarmoniumVoice(
        private val freqHz: Double,
        private val gain: Float,
        durationSec: Float,
        private val sustain: Float,
        override val pan: Float
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.HARMONIUM
        private var age = 0
        private val maxAge = (SAMPLE_RATE * durationSec.coerceAtLeast(0.15f)).toInt()
        private var boxLp = 0.0
        private var airLp = 0.0
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val total = maxAge.toDouble() / SAMPLE_RATE
            val attack = (t / 0.048).coerceIn(0.0, 1.0)
            val release = ((total - t) / (0.09 + sustain * 0.26)).coerceIn(0.0, 1.0)
            val env = attack * release
            // Subtle hand-pumped bellows tremolo
            val bellows = 0.94 + 0.06 * sin(TWO_PI * 2.6 * t)

            val fA = freqHz * 0.9981 // -3.3 cents
            val fB = freqHz
            val fC = freqHz * 1.0021 // +3.6 cents
            val reedFund = (sin(TWO_PI * fA * t) + sin(TWO_PI * fB * t) + sin(TWO_PI * fC * t)) * 0.38
            val reedH2 = 0.46 * (sin(TWO_PI * fB * 2.0 * t) * 0.7 + sin(TWO_PI * fC * 2.0 * t) * 0.3)
            val reedH3 = 0.34 * sin(TWO_PI * fA * 3.0 * t)
            val reedH4 = 0.16 * sin(TWO_PI * fB * 4.0 * t)
            val reedH5 = 0.11 * sin(TWO_PI * fB * 5.0 * t)
            val reedH6 = 0.06 * sin(TWO_PI * fB * 6.0 * t)

            // Filtered bellows air hiss gives real acoustic reed breath
            val noise = Random.nextDouble(-1.0, 1.0)
            airLp += 0.11 * (noise - airLp)
            val breath = airLp * 0.045 * bellows

            val raw = (reedFund + reedH2 + reedH3 + reedH4 + reedH5 + reedH6) * 0.38 + breath
            // Wood cabinet low-pass warmth
            boxLp += 0.26 * (raw - boxLp)
            age++
            return (boxLp * bellows * env * gain).toFloat()
        }
    }

    /**
     * Doubled steel-wire Swarmandal pluck with plectrum transient and harmonic decay.
     */
    private class PluckVoice(
        private val freqHz: Double,
        private val gain: Float,
        private var delaySamples: Int,
        decaySec: Float,
        override val pan: Float
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.SWARMANDAL
        private var age = 0
        private val maxAge = (SAMPLE_RATE * decaySec).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            if (delaySamples > 0) {
                delaySamples--
                return 0f
            }
            val t = age.toDouble() / SAMPLE_RATE
            val env = (1.0 - exp(-t * 260.0)) * exp(-t * 2.4)
            val f2 = freqHz * 1.0014 // +2.4c sympathetic string shimmer
            val click = if (t < 0.008) (Random.nextDouble(-1.0, 1.0)) * exp(-t * 480.0) * 0.22 else 0.0
            val s = (sin(TWO_PI * freqHz * t) + sin(TWO_PI * f2 * t)) * 0.52 +
                0.44 * sin(TWO_PI * freqHz * 2.001 * t) * exp(-t * 2.2) +
                0.26 * sin(TWO_PI * freqHz * 3.003 * t) * exp(-t * 4.5) +
                0.14 * sin(TWO_PI * freqHz * 4.006 * t) * exp(-t * 7.5)
            age++
            return ((s * env * 0.46 + click) * gain).toFloat()
        }
    }

    /**
     * Brass cymbal Manjeera fallback using 6 inharmonic metallic modes.
     */
    private class ManjeeraVoice(
        private val gain: Float,
        override val pan: Float
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.MANJEERA
        private var age = 0
        private val maxAge = (SAMPLE_RATE * 0.52).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val env = exp(-t * 9.8)
            val bell = sin(TWO_PI * 2420.0 * t) * 0.36 +
                sin(TWO_PI * 3310.0 * t) * 0.28 +
                sin(TWO_PI * 4180.0 * t) * 0.24 +
                sin(TWO_PI * 5790.0 * t) * 0.18 +
                sin(TWO_PI * 7340.0 * t) * 0.12 +
                sin(TWO_PI * 9120.0 * t) * 0.08
            age++
            return (bell * env * gain).toFloat()
        }
    }

    /**
     * Warm Vibraphone voice with mallet attack transient, 4th-harmonic bar clang, and motor tremolo.
     */
    private class VibraphoneVoice(
        private val freqHz: Double,
        private val gain: Float,
        decaySec: Float,
        override val pan: Float
    ) : Voice {
        override val instrumentId: InstrumentId = InstrumentId.VIBRAPHONE
        private var age = 0
        private val maxAge = (SAMPLE_RATE * decaySec).toInt()
        override val done: Boolean get() = age >= maxAge

        override fun nextSample(): Float {
            val t = age.toDouble() / SAMPLE_RATE
            val tremolo = 0.78 + 0.22 * sin(TWO_PI * 4.6 * t)
            val env = (1.0 - exp(-t * 55.0)) * exp(-t * 1.35)
            val mallet = if (t < 0.01) (Random.nextDouble(-1.0, 1.0)) * exp(-t * 360.0) * 0.08 else 0.0
            val tone = sin(TWO_PI * freqHz * t) +
                0.24 * sin(TWO_PI * freqHz * 3.98 * t) * exp(-t * 4.5) +
                0.08 * sin(TWO_PI * freqHz * 9.8 * t) * exp(-t * 18.0)
            age++
            return ((tone * tremolo * env + mallet) * gain).toFloat()
        }
    }

    /**
     * Zero-allocation stereo Freeverb/Schroeder room reverb:
     * 4 parallel damped comb filters + 2 series allpass diffusers per channel.
     */
    private class StereoRoomReverb {
        private val combL = arrayOf(
            DampedComb(1116), DampedComb(1188), DampedComb(1277), DampedComb(1356)
        )
        private val combR = arrayOf(
            DampedComb(1139), DampedComb(1211), DampedComb(1300), DampedComb(1379)
        )
        private val apL = arrayOf(Allpass(556), Allpass(441))
        private val apR = arrayOf(Allpass(579), Allpass(464))

        var outL = 0f
            private set
        var outR = 0f
            private set

        fun process(inL: Float, inR: Float, feedback: Float, damp: Float, width: Float) {
            val input = (inL + inR) * 0.18f
            var accL = 0f
            var accR = 0f
            for (c in 0 until 4) {
                accL += combL[c].process(input, feedback, damp)
                accR += combR[c].process(input, feedback, damp)
            }
            var yL = accL
            var yR = accR
            for (a in 0 until 2) {
                yL = apL[a].process(yL)
                yR = apR[a].process(yR)
            }
            val w1 = 0.5f + width.coerceIn(0f, 1f) * 0.5f
            val w2 = 1f - w1
            outL = yL * w1 + yR * w2
            outR = yR * w1 + yL * w2
        }

        fun reset() {
            combL.forEach { it.reset() }
            combR.forEach { it.reset() }
            apL.forEach { it.reset() }
            apR.forEach { it.reset() }
            outL = 0f
            outR = 0f
        }
    }

    private class DampedComb(size: Int) {
        private val buf = FloatArray(size)
        private var idx = 0
        private var filterStore = 0f

        fun process(input: Float, feedback: Float, damp: Float): Float {
            val output = buf[idx]
            filterStore = output * (1f - damp) + filterStore * damp
            buf[idx] = input + filterStore * feedback
            idx++
            if (idx >= buf.size) idx = 0
            return output
        }

        fun reset() {
            buf.fill(0f)
            idx = 0
            filterStore = 0f
        }
    }

    private class Allpass(size: Int) {
        private val buf = FloatArray(size)
        private var idx = 0

        fun process(input: Float): Float {
            val bufOut = buf[idx]
            val output = -input + bufOut
            buf[idx] = input + bufOut * 0.5f
            idx++
            if (idx >= buf.size) idx = 0
            return output
        }

        fun reset() {
            buf.fill(0f)
            idx = 0
        }
    }
}
