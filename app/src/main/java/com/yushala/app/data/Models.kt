package com.yushala.app.data

import kotlin.math.pow

/**
 * Chromatic pitch classes mapped relative to C.
 */
enum class Swara(val symbol: String, val label: String, val semitone: Int, val western: String) {
    SA("S", "Sa", 0, "C"),
    KOMAL_RE("r", "re", 1, "Db"),
    SHUDDH_RE("R", "Re", 2, "D"),
    KOMAL_GA("g", "ga", 3, "Eb"),
    SHUDDH_GA("G", "Ga", 4, "E"),
    SHUDDH_MA("m", "Ma", 5, "F"),
    TIVRA_MA("M", "Ma'", 6, "F#"),
    PA("P", "Pa", 7, "G"),
    KOMAL_DHA("d", "dha", 8, "Ab"),
    SHUDDH_DHA("D", "Dha", 9, "A"),
    KOMAL_NI("n", "ni", 10, "Bb"),
    SHUDDH_NI("N", "Ni", 11, "B");

    companion object {
        fun fromSemitone(st: Int): Swara {
            val normalized = ((st % 12) + 12) % 12
            return entries.first { it.semitone == normalized }
        }
    }
}

enum class PitchName(val label: String, val midiNote: Int, val kaliLabel: String) {
    G2("G2", 43, "4.5 Low"),
    G_SHARP_2("G#2", 44, "4 Low"),
    A2("A2", 45, "5 Low"),
    A_SHARP_2("A#2", 46, "5.5 Low"),
    B2("B2", 47, "6 Low"),
    C3("C3", 48, "Safed 1 (Male)"),
    C_SHARP_3("C#3", 49, "Kali 1"),
    D3("D3", 50, "Safed 2"),
    D_SHARP_3("D#3", 51, "Kali 2"),
    E3("E3", 52, "Safed 3"),
    F3("F3", 53, "Safed 4"),
    F_SHARP_3("F#3", 54, "Kali 3"),
    G3("G3", 55, "Safed 5 (Female)"),
    G_SHARP_3("G#3", 56, "Kali 4"),
    A3("A3", 57, "Safed 6"),
    A_SHARP_3("A#3", 58, "Kali 5"),
    B3("B3", 59, "Safed 7"),
    C4("C4", 60, "Middle C"),
    C_SHARP_4("C#4", 61, "Kali 1 High"),
    D4("D4", 62, "Safed 2 High"),
    D_SHARP_4("D#4", 63, "Kali 2 High"),
    E4("E4", 64, "Safed 3 High");

    fun frequencyHz(a4Hz: Double = 440.0, fineTuneCents: Double = 0.0): Double {
        val semitonesFromA4 = (midiNote - 69) + (fineTuneCents / 100.0)
        return a4Hz * 2.0.pow(semitonesFromA4 / 12.0)
    }
}

enum class TempoFamily(val label: String, val range: IntRange, val defaultBpm: Int) {
    ATI_VILAMBIT("Ati Vilambit", 20..40, 32),
    VILAMBIT("Vilambit", 41..70, 56),
    MADHYA_VILAMBIT("Madhya Vilambit", 71..95, 84),
    MADHYA("Madhya", 96..135, 116),
    MADHYA_DRUT("Madhya Drut", 136..175, 152),
    DRUT("Drut", 176..240, 200),
    ATI_DRUT("Ati Drut", 241..340, 280)
}

enum class TanpuraStringPreset(val label: String, val semitoneOffsets: List<Int>) {
    PA_SA_SA_SA("Pa - Sa - Sa - Sa", listOf(7, 12, 12, 0)),
    MA_SA_SA_SA("Ma - Sa - Sa - Sa", listOf(5, 12, 12, 0)),
    NI_SA_SA_SA("Ni - Sa - Sa - Sa", listOf(11, 12, 12, 0)),
    DHA_SA_SA_SA("Dha - Sa - Sa - Sa", listOf(9, 12, 12, 0)),
    SA_SA_SA_SA("Sa - Sa - Sa - Sa", listOf(0, 12, 12, 0)),
    PA_LOW_SA_SA_SA("Pā - Sa - Sa - Sa", listOf(-5, 0, 0, -12))
}

data class TanpuraStringConfig(
    val index: Int,
    val label: String,
    val semitoneOffset: Int,
    val gain: Float = 0.85f,
    val decay: Float = 0.78f
)

data class TanpuraSettings(
    val enabled: Boolean = true,
    val modelName: String = "Male Classic 1",
    val preset: TanpuraStringPreset = TanpuraStringPreset.PA_SA_SA_SA,
    val volume: Float = 0.78f,
    val pan: Float = 0f,
    val speed: Float = 0.50f,
    val jawariBuzz: Float = 0.65f,
    val strings: List<TanpuraStringConfig> = defaultStringsFor(TanpuraStringPreset.PA_SA_SA_SA)
)

fun defaultStringsFor(preset: TanpuraStringPreset): List<TanpuraStringConfig> {
    val labels = when (preset) {
        TanpuraStringPreset.PA_SA_SA_SA -> listOf("Pa", "Sa", "Sa", "Sạ")
        TanpuraStringPreset.MA_SA_SA_SA -> listOf("Ma", "Sa", "Sa", "Sạ")
        TanpuraStringPreset.NI_SA_SA_SA -> listOf("Ni", "Sa", "Sa", "Sạ")
        TanpuraStringPreset.DHA_SA_SA_SA -> listOf("Dha", "Sa", "Sa", "Sạ")
        TanpuraStringPreset.SA_SA_SA_SA -> listOf("Sa", "Sa", "Sa", "Sạ")
        TanpuraStringPreset.PA_LOW_SA_SA_SA -> listOf("Pā", "Sa", "Sa", "Sạ")
    }
    return preset.semitoneOffsets.mapIndexed { idx, offset ->
        TanpuraStringConfig(
            index = idx,
            label = labels[idx],
            semitoneOffset = offset,
            gain = if (idx == 3) 0.95f else 0.82f,
            decay = if (idx == 3) 0.88f else 0.76f
        )
    }
}

enum class InstrumentId(val label: String) {
    TANPURA_1("Tanpura 1"),
    TANPURA_2("Tanpura 2"),
    TABLA("Tabla"),
    HARMONIUM("Harmonium"),
    SWARMANDAL("Swarmandal"),
    MANJEERA("Manjeera"),
    VIBRAPHONE("Vibraphone"),
    MASTER("Master")
}

data class InstrumentFx(
    val eqEnabled: Boolean = true,
    val eqLow: Float = 0.5f,
    val eqMid: Float = 0.5f,
    val eqHigh: Float = 0.5f,
    val reverbEnabled: Boolean = true,
    val reverb: Float = 0.28f,
    val reverbRoomSize: Float = 0.55f,
    val reverbDry: Float = 0.78f,
    val reverbWet: Float = 0.28f,
    val reverbWidth: Float = 0.70f,
    val compEnabled: Boolean = false,
    val compThreshold: Float = 0.55f,
    val compFactor: Float = 0.45f,
    val compAttack: Float = 0.15f,
    val compRelease: Float = 0.45f,
    val attack: Float = 0.12f,
    val decay: Float = 0.35f,
    val sustain: Float = 0.75f,
    val release: Float = 0.65f
)

data class LoopEvent(
    val offsetMs: Long,
    val label: String,
    val value: Int
)

data class CustomLoop(
    val id: String,
    val name: String,
    val instrument: String,
    val events: List<LoopEvent>
)

data class RagaDef(
    val id: String,
    val name: String,
    val thaat: String,
    val timeOfDay: String,
    val vadi: Swara,
    val samvadi: Swara,
    val defaultTanpura: TanpuraStringPreset,
    val aroha: List<Swara>,
    val avaroha: List<Swara>,
    val swaraCents: Map<Swara, Int> = emptyMap(),
    val lehraDegrees: List<Int> = listOf(0, 2, 4, 7, 4, 2, 11, 0),
    val isCustom: Boolean = false
)

enum class TablaBol(val label: String, val hasDayan: Boolean, val hasBayan: Boolean, val isOpen: Boolean) {
    DHA("Dha", true, true, true),
    DHIN("Dhin", true, true, true),
    DHI("Dhi", true, true, false),
    GE("Ge", false, true, true),
    GHE("Ghe", false, true, true),
    TA("Ta", true, false, true),
    NA("Na", true, false, true),
    TIN("Tin", true, false, true),
    TI("Ti", true, false, false),
    TE("Te", true, false, false),
    RE("Re", true, false, false),
    KE("Ke", false, true, false),
    KAT("Kat", false, true, false),
    TUN("Tun", true, false, true),
    REST("-", false, false, false)
}

enum class BeatMarker(val symbol: String) {
    SAM("X"),
    TAALI_2("2"),
    TAALI_3("3"),
    TAALI_4("4"),
    KHALI("0"),
    NORMAL("•")
}

data class TaalDef(
    val id: String,
    val name: String,
    val matras: Int,
    val vibhags: List<Int>,
    val category: String,
    val defaultBpm: Int,
    val bols: List<TablaBol>,
    val markers: Map<Int, BeatMarker>
)

data class SessionPreset(
    val id: String,
    val name: String,
    val pitch: PitchName = PitchName.C_SHARP_3,
    val ragaId: String = "yaman",
    val taalId: String = "teentaal",
    val bpm: Int = 112,
    val tempoFamily: TempoFamily = TempoFamily.MADHYA,
    val a4Hz: Double = 440.0,
    val fineTuneCents: Int = 0
)

enum class AppTab(val label: String) {
    GLOBAL("Global"),
    TANPURA("Tanpura"),
    TABLA("Tabla"),
    HARMONIUM("Harmonium"),
    SWARMANDAL("Swarmandal"),
    MANJEERA("Manjeera"),
    VIBRAPHONE("Vibes"),
    FX("FX"),
    TUNER("Tuner"),
    CLOUD("Cloud"),
    SETTINGS("Prefs")
}

data class YushalaUiState(
    val activeTab: AppTab = AppTab.GLOBAL,
    val isPlaying: Boolean = false,
    val isRecording: Boolean = false,
    val currentBeat: Int = 0,
    val cycleCount: Int = 1,
    val sessions: List<SessionPreset> = listOf(
        SessionPreset("default_yaman", "Morning Yaman Riyaz", PitchName.C_SHARP_3, "yaman", "teentaal", 112, TempoFamily.MADHYA),
        SessionPreset("bhairav_vilambit", "Bhairav Vilambit", PitchName.C3, "bhairav", "ektaal", 54, TempoFamily.VILAMBIT),
        SessionPreset("malkauns_jhap", "Malkauns Jhaptaal", PitchName.D_SHARP_3, "malkauns", "jhaptaal", 104, TempoFamily.MADHYA)
    ),
    val activeSessionId: String = "default_yaman",
    val pitch: PitchName = PitchName.C_SHARP_3,
    val a4Hz: Double = 440.0,
    val fineTuneCents: Int = 0,
    val ragas: List<RagaDef> = RagaCatalog.all,
    val activeRagaId: String = "yaman",
    val taals: List<TaalDef> = TaalCatalog.all,
    val activeTaalId: String = "teentaal",
    val bpm: Int = 112,
    val tempoFamily: TempoFamily = TempoFamily.MADHYA,
    val autoAccelerate: Boolean = false,
    val accelerateStepBpm: Int = 4,
    val accelerateEveryCycles: Int = 4,
    val accelerateTillBpm: Int = 240,
    val scaleMode: String = "Tempered",
    val notationMode: String = "Indian",
    val appLanguage: String = "English",
    val favoriteRagaIds: Set<String> = setOf("yaman", "bhairav", "malkauns"),
    val tanpuraSpacing: String = "After 1st & last",
    val harmoniumOctave: Int = 0,
    val harmoniumOnlyInRaga: Boolean = false,
    val harmoniumHoldNotes: Boolean = false,
    val harmoniumDifficulty: Float = 0.5f,
    val swarmandalTiltEnabled: Boolean = false,
    val swarmandalRotated: Boolean = false,
    val midiTargetInstrument: String = "Harmonium",
    val headphoneMonitor: Boolean = false,
    val headphonesConnected: Boolean = false,
    val micMuted: Boolean = false,
    val recordingMusicLevel: Float = 0.85f,
    val showMicOverlay: Boolean = false,
    val autoTuneAdjustCents: Boolean = true,
    val visualLatencyMs: Int = 0,
    val maxPolyphony: Int = 24,
    val harmoniumPlayAtOctave: Boolean = false,
    val harmoniumPumpingFreq: Float = 0.25f,
    val swarmandalOctaves: Int = 2,
    val manjeeraCycle: String = "Sam & Taali",
    val manjeeraSpeedMult: Int = 1,
    val tanpura1: TanpuraSettings = TanpuraSettings(enabled = true, modelName = "Male Classic 1", volume = 0.78f, pan = -0.25f),
    val tanpura2: TanpuraSettings = TanpuraSettings(enabled = false, modelName = "Female Warm 2", volume = 0.55f, pan = 0.25f, speed = 0.62f),
    val tablaEnabled: Boolean = true,
    val tablaModel: String = "Standard Dayan 1",
    val tablaVolume: Float = 0.80f,
    val bayanVolume: Float = 0.72f,
    val tablaPan: Float = 0.0f,
    val tablaTunePitch: PitchName = PitchName.C_SHARP_3,
    val bayanTuneOffset: Int = -12,
    val tablaFillsEnabled: Boolean = true,
    val harmoniumEnabled: Boolean = false,
    val harmoniumVolume: Float = 0.52f,
    val harmoniumSustain: Float = 0.75f,
    val harmoniumPan: Float = 0.1f,
    val swarmandalEnabled: Boolean = true,
    val swarmandalVolume: Float = 0.48f,
    val swarmandalIntervalSeconds: Int = 8,
    val swarmandalPan: Float = -0.15f,
    val manjeeraEnabled: Boolean = false,
    val manjeeraModel: String = "Temple Brass 1",
    val manjeeraVolume: Float = 0.42f,
    val vibraphoneEnabled: Boolean = false,
    val vibraphoneVolume: Float = 0.35f,
    val micMonitorLevel: Float = 0.70f,
    val masterVolume: Float = 0.90f,
    val fxMap: Map<InstrumentId, InstrumentFx> = InstrumentId.entries.associateWith { InstrumentFx() },
    val selectedFxInstrument: InstrumentId = InstrumentId.MASTER,
    val detectedHz: Double = 0.0,
    val detectedSwara: Swara? = null,
    val detectedOctave: Int = 0,
    val detectedCents: Float = 0f,
    val tunerRunning: Boolean = false,
    val midiStatus: String = "Tap Scan MIDI in Prefs to connect",
    val recordings: List<com.yushala.app.audio.RecordingItem> = emptyList(),
    val customLoops: List<CustomLoop> = emptyList(),
    val isLoopRecording: Boolean = false,
    val cloudUrl: String = "https://yushala-cloud-backend.onrender.com",
    val cloudEmail: String? = null,
    val cloudDisplayName: String? = null,
    val cloudLoading: Boolean = false,
    val communityItems: List<CloudCommunityItem> = emptyList(),
    val statusBanner: String? = null,
    val availableUpdate: com.yushala.app.update.UpdateInfo? = null,
    val updateChecking: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val updateStatus: String? = null,
    val showUpdateDialog: Boolean = false,
    val samplePacks: List<com.yushala.app.audio.SamplePackInfo> = com.yushala.app.audio.SamplePackManager.bundledDefaults(),
    val packsLoading: Boolean = false,
    val activePackDownloadId: String? = null,
    val packDownloadProgress: Float = 0f,
    val packsStatus: String? = null
) {
    val activeRaga: RagaDef get() = ragas.firstOrNull { it.id == activeRagaId } ?: ragas.first()
    val activeTaal: TaalDef get() = taals.firstOrNull { it.id == activeTaalId } ?: taals.first()
    val activeSession: SessionPreset get() = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.first()
    val rootFreqHz: Double get() = pitch.frequencyHz(a4Hz, fineTuneCents.toDouble())
}
