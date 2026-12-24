package com.yushala.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yushala.app.audio.AcousticSampleBank
import com.yushala.app.audio.MidiInputManager
import com.yushala.app.audio.SamplePackInfo
import com.yushala.app.audio.SamplePackManager
import com.yushala.app.audio.PitchDetector
import com.yushala.app.audio.RecordingItem
import com.yushala.app.audio.SessionWavRecorder
import com.yushala.app.audio.YushalaAudioEngine
import com.yushala.app.data.AppTab
import com.yushala.app.data.CloudSyncClient
import com.yushala.app.data.CustomLoop
import com.yushala.app.data.LoopEvent
import com.yushala.app.data.InstrumentFx
import com.yushala.app.data.InstrumentId
import com.yushala.app.data.PitchName
import com.yushala.app.data.RagaCatalog
import com.yushala.app.data.RagaDef
import com.yushala.app.data.SessionPreset
import com.yushala.app.data.SessionStore
import com.yushala.app.data.Swara
import com.yushala.app.data.TaalDef
import com.yushala.app.data.TablaBol
import com.yushala.app.data.TanpuraSettings
import com.yushala.app.data.TanpuraStringConfig
import com.yushala.app.data.TanpuraStringPreset
import com.yushala.app.data.TempoFamily
import com.yushala.app.data.YushalaUiState
import com.yushala.app.data.defaultStringsFor
import com.yushala.app.update.AppUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

class YushalaViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application.applicationContext)
    private val wavRecorder = SessionWavRecorder(application.applicationContext)
    private val cloudClient = CloudSyncClient()
    private val sampleBank = AcousticSampleBank()

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<YushalaUiState> = _uiState.asStateFlow()

    private val loopEventsBuffer = mutableListOf<LoopEvent>()
    private var loopRecordStartMs = 0L

    private val midiManager = MidiInputManager(
        context = application.applicationContext,
        onNoteOn = { midiNote, _ ->
            val s = _uiState.value
            val rootMidi = s.pitch.midiNote
            when (s.midiTargetInstrument) {
                "Tabla" -> audioEngine.triggerTablaBol(TablaBol.entries[midiNote % TablaBol.entries.size])
                "Swarmandal" -> audioEngine.triggerSwarmandalStrum(ascending = midiNote >= rootMidi)
                else -> audioEngine.triggerHarmoniumNote(midiNote - rootMidi)
            }
        },
        onDeviceStatus = { status ->
            viewModelScope.launch {
                _uiState.update { it.copy(midiStatus = status, statusBanner = status) }
            }
        }
    )

    private val audioEngine = YushalaAudioEngine(
        onBeatAdvanced = { beat, cycle ->
            viewModelScope.launch {
                _uiState.update { it.copy(currentBeat = beat, cycleCount = cycle) }
            }
        },
        onAutoAccelerate = { newBpm ->
            viewModelScope.launch {
                setBpm(newBpm)
            }
        },
        sampleBank = sampleBank
    )

    private val pitchDetector = PitchDetector { reading ->
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    detectedHz = reading.hz,
                    detectedSwara = reading.swara,
                    detectedOctave = reading.octave,
                    detectedCents = reading.centsOffset
                )
            }
        }
    }

    private val tapTimestamps = ArrayDeque<Long>()

    init {
        audioEngine.wavRecorder = wavRecorder
        pitchDetector.setRootHz(_uiState.value.rootFreqHz)
        audioEngine.updateState(_uiState.value)
        _uiState.update { it.copy(recordings = wavRecorder.listRecordings()) }
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            sampleBank.loadFromAssets(appCtx.assets)
            sampleBank.loadInstalledPacks(SamplePackManager.packsRoot(appCtx))
        }
        refreshSamplePacks(silent = true)
        checkForUpdates(manual = false)
    }

    fun refreshSamplePacks(silent: Boolean = false) {
        if (_uiState.value.packsLoading) return
        _uiState.update { it.copy(packsLoading = true, packsStatus = if (silent) it.packsStatus else "Refreshing packs...") }
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val installed = SamplePackManager.listInstalledPackIds(appCtx)
            val res = SamplePackManager.fetchCatalog(_uiState.value.cloudUrl, installed)
            res.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            packsLoading = false,
                            samplePacks = list,
                            packsStatus = if (silent) it.packsStatus else "${list.size} pack(s) available"
                        )
                    }
                },
                onFailure = {
                    val fallback = SamplePackManager.bundledDefaults()
                    _uiState.update {
                        it.copy(
                            packsLoading = false,
                            samplePacks = fallback,
                            packsStatus = if (silent) it.packsStatus else "Offline: showing bundled core packs"
                        )
                    }
                }
            )
        }
    }

    fun downloadSamplePack(pack: SamplePackInfo) {
        if (_uiState.value.activePackDownloadId != null || pack.downloadUrl.isBlank()) return
        _uiState.update {
            it.copy(
                activePackDownloadId = pack.id,
                packDownloadProgress = 0.02f,
                packsStatus = "Downloading ${pack.name}..."
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val res = SamplePackManager.downloadAndInstall(appCtx, pack) { p ->
                _uiState.update { it.copy(packDownloadProgress = p) }
            }
            res.fold(
                onSuccess = {
                    sampleBank.loadInstalledPacks(SamplePackManager.packsRoot(appCtx))
                    val installed = SamplePackManager.listInstalledPackIds(appCtx)
                    _uiState.update { s ->
                        s.copy(
                            activePackDownloadId = null,
                            packDownloadProgress = 0f,
                            samplePacks = s.samplePacks.map { if (it.id == pack.id || installed.contains(it.id)) it.copy(isInstalled = true) else it },
                            packsStatus = "Installed ${pack.name}",
                            statusBanner = "Installed pack: ${pack.name}"
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            activePackDownloadId = null,
                            packDownloadProgress = 0f,
                            packsStatus = "Pack failed: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    fun removeSamplePack(packId: String) {
        val appCtx = getApplication<Application>()
        SamplePackManager.deletePack(appCtx, packId)
        _uiState.update { s ->
            s.copy(
                samplePacks = s.samplePacks.map { if (it.id == packId && !it.bundled) it.copy(isInstalled = false) else it },
                packsStatus = "Removed pack"
            )
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (_uiState.value.updateChecking) return
        val currentVersion = AppUpdater.currentVersionName(getApplication())
        _uiState.update {
            it.copy(
                updateChecking = true,
                updateStatus = if (manual) "Checking GitHub Releases..." else it.updateStatus
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val res = AppUpdater.checkLatestRelease(currentVersion)
            res.fold(
                onSuccess = { info ->
                    if (info != null) {
                        _uiState.update {
                            it.copy(
                                updateChecking = false,
                                availableUpdate = info,
                                updateStatus = "Update ${info.tagName} available",
                                showUpdateDialog = manual,
                                statusBanner = "Update ${info.tagName} ready — tap to install"
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                updateChecking = false,
                                availableUpdate = null,
                                updateStatus = if (manual) "You're up to date (v$currentVersion)" else it.updateStatus
                            )
                        }
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            updateChecking = false,
                            updateStatus = if (manual) "Check failed: ${e.message}" else it.updateStatus
                        )
                    }
                }
            )
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.availableUpdate != null) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun downloadAndInstallUpdate() {
        val info = _uiState.value.availableUpdate ?: return
        if (_uiState.value.updateDownloadProgress != null && _uiState.value.updateDownloadProgress!! < 1f) return
        _uiState.update {
            it.copy(updateDownloadProgress = 0.01f, updateStatus = "Downloading ${info.apkName}...")
        }
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val result = AppUpdater.downloadApk(appCtx, info) { progress ->
                _uiState.update { it.copy(updateDownloadProgress = progress) }
            }
            result.fold(
                onSuccess = { apkFile ->
                    launch(Dispatchers.Main) {
                        val launched = AppUpdater.launchInstaller(appCtx, apkFile)
                        _uiState.update {
                            it.copy(
                                updateDownloadProgress = null,
                                showUpdateDialog = false,
                                updateStatus = if (launched) "Opening installer for ${info.tagName}" else "Allow 'Install unknown apps' then tap Install again",
                                statusBanner = if (launched) "Installing ${info.tagName}" else "Enable 'Install unknown apps' to finish updating"
                            )
                        }
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            updateDownloadProgress = null,
                            updateStatus = "Download failed: ${e.message}"
                        )
                    }
                }
            )
        }
    }

    private fun loadInitialState(): YushalaUiState {
        val savedSessions = store.loadSessions()
        val customRagas = store.loadCustomRagas()
        val customLoops = store.loadCustomLoops()
        cloudClient.baseUrl = store.loadCloudUrl()
        cloudClient.token = store.loadCloudToken()
        val base = YushalaUiState()
        return base.copy(
            sessions = savedSessions?.takeIf { it.isNotEmpty() } ?: base.sessions,
            ragas = RagaCatalog.all + customRagas,
            customLoops = customLoops,
            a4Hz = store.loadA4Hz(),
            fineTuneCents = store.loadFineCents(),
            scaleMode = store.loadScaleMode(),
            notationMode = store.loadNotationMode(),
            appLanguage = store.loadLanguage(),
            favoriteRagaIds = store.loadFavoriteRagas(),
            cloudUrl = store.loadCloudUrl(),
            cloudEmail = store.loadCloudEmail(),
            cloudDisplayName = store.loadCloudName()
        )
    }

    private fun persistPrefs() {
        val s = _uiState.value
        store.savePreferences(s.a4Hz, s.fineTuneCents, s.scaleMode, s.notationMode, s.appLanguage, s.favoriteRagaIds)
    }

    private fun syncEngine() {
        val s = _uiState.value
        audioEngine.updateState(s)
        pitchDetector.setRootHz(s.rootFreqHz)
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun togglePlay() {
        _uiState.update { it.copy(isPlaying = !it.isPlaying, currentBeat = 0, cycleCount = 1) }
        syncEngine()
    }

    fun toggleRecording() {
        val currently = _uiState.value.isRecording
        if (!currently) {
            if (!_uiState.value.isPlaying) {
                audioEngine.start()
            }
            val file = wavRecorder.start(
                sessionLabel = _uiState.value.activeSession.name,
                includeMic = true,
                initialMicGain = _uiState.value.micMonitorLevel
            )
            _uiState.update {
                it.copy(
                    isRecording = file != null,
                    statusBanner = if (file != null) "Recording WAV (mic + mix): ${file.name}" else "Failed to start WAV recorder"
                )
            }
        } else {
            val saved = wavRecorder.stop()
            _uiState.update {
                it.copy(
                    isRecording = false,
                    recordings = wavRecorder.listRecordings(),
                    statusBanner = if (saved != null) "Saved WAV: ${saved.name}" else "Recording stopped"
                )
            }
        }
    }

    fun playRecording(item: RecordingItem) {
        wavRecorder.playRecording(item.path)
        _uiState.update { it.copy(statusBanner = "Playing: ${item.name}") }
    }

    fun stopRecordingPlayback() = wavRecorder.stopPlayback()

    fun deleteRecording(item: RecordingItem) {
        wavRecorder.deleteRecording(item.path)
        _uiState.update { it.copy(recordings = wavRecorder.listRecordings(), statusBanner = "Deleted: ${item.name}") }
    }

    fun scanMidiDevices() = midiManager.startScanning()

    fun toggleLoopRecording(instrument: String = "tabla") {
        val nowRec = _uiState.value.isLoopRecording
        if (!nowRec) {
            loopEventsBuffer.clear()
            loopRecordStartMs = System.currentTimeMillis()
            _uiState.update { it.copy(isLoopRecording = true, statusBanner = "Recording custom loop ($instrument)...") }
        } else {
            val captured = loopEventsBuffer.toList()
            if (captured.isNotEmpty()) {
                val loop = CustomLoop(
                    id = UUID.randomUUID().toString(),
                    name = "${instrument.replaceFirstChar { it.uppercase() }} Loop ${(_uiState.value.customLoops.size + 1)}",
                    instrument = instrument,
                    events = captured
                )
                _uiState.update {
                    val updated = it.customLoops + loop
                    store.saveCustomLoops(updated)
                    it.copy(
                        isLoopRecording = false,
                        customLoops = updated,
                        statusBanner = "Saved loop: ${loop.name} (${captured.size} hits)"
                    )
                }
            } else {
                _uiState.update { it.copy(isLoopRecording = false, statusBanner = "Loop discarded (no hits recorded)") }
            }
        }
    }

    fun playCustomLoop(loop: CustomLoop) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Playing loop: ${loop.name}") }
            var last = 0L
            loop.events.forEach { ev ->
                val wait = (ev.offsetMs - last).coerceIn(0L, 4000L)
                if (wait > 0) delay(wait)
                last = ev.offsetMs
                when (loop.instrument) {
                    "tabla" -> TablaBol.entries.firstOrNull { it.name == ev.label }?.let { audioEngine.triggerTablaBol(it) }
                    "harmonium" -> audioEngine.triggerHarmoniumNote(ev.value)
                }
            }
        }
    }

    fun publishCustomLoop(loop: CustomLoop) {
        viewModelScope.launch(Dispatchers.IO) {
            cloudClient.baseUrl = _uiState.value.cloudUrl
            val res = cloudClient.publishLoop(loop)
            _uiState.update {
                it.copy(statusBanner = res.fold(
                    onSuccess = { name -> "Published loop to cloud: $name" },
                    onFailure = { e -> "Publish failed (sign in on Cloud tab): ${e.message}" }
                ))
            }
        }
    }

    // --- Cloud Sync Methods ---
    fun setCloudUrl(url: String) {
        val clean = url.trim()
        cloudClient.baseUrl = clean
        _uiState.update {
            store.saveCloudMeta(clean, it.cloudEmail, it.cloudDisplayName, cloudClient.token)
            it.copy(cloudUrl = clean)
        }
    }

    fun checkCloudHealth() {
        viewModelScope.launch(Dispatchers.IO) {
            cloudClient.baseUrl = _uiState.value.cloudUrl
            val res = cloudClient.healthCheck()
            _uiState.update {
                it.copy(statusBanner = res.fold(
                    onSuccess = { msg -> "Cloud connected: $msg" },
                    onFailure = { e -> "Cloud offline: ${e.message}" }
                ))
            }
        }
    }

    fun cloudRegister(email: String, password: String, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            cloudClient.baseUrl = _uiState.value.cloudUrl
            val res = cloudClient.register(email, password, displayName)
            res.fold(
                onSuccess = { auth ->
                    store.saveCloudMeta(_uiState.value.cloudUrl, auth.email, auth.displayName, auth.token)
                    _uiState.update { it.copy(cloudLoading = false, cloudEmail = auth.email, cloudDisplayName = auth.displayName, statusBanner = "Signed in as ${auth.displayName}") }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(cloudLoading = false, statusBanner = "Register failed: ${e.message}") }
                }
            )
        }
    }

    fun cloudSignOut() {
        cloudClient.token = null
        store.saveCloudMeta(_uiState.value.cloudUrl, null, null, null)
        _uiState.update {
            it.copy(
                cloudEmail = null,
                cloudDisplayName = null,
                statusBanner = "Signed out"
            )
        }
    }

    fun cloudLogin(email: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            cloudClient.baseUrl = _uiState.value.cloudUrl
            val res = cloudClient.login(email, password)
            res.fold(
                onSuccess = { auth ->
                    store.saveCloudMeta(_uiState.value.cloudUrl, auth.email, auth.displayName, auth.token)
                    _uiState.update { it.copy(cloudLoading = false, cloudEmail = auth.email, cloudDisplayName = auth.displayName, statusBanner = "Welcome back, ${auth.displayName}") }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(cloudLoading = false, statusBanner = "Login failed: ${e.message}") }
                }
            )
        }
    }

    fun supabaseRegister(email: String, password: String, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            val res = cloudClient.supabaseSignUp(email.trim(), password, displayName.ifBlank { "Musician" })
            res.fold(
                onSuccess = { auth ->
                    if (auth.token.isNotBlank()) {
                        store.saveCloudMeta(_uiState.value.cloudUrl, auth.email, auth.displayName, auth.token)
                        _uiState.update { it.copy(cloudLoading = false, cloudEmail = auth.email, cloudDisplayName = auth.displayName, statusBanner = "Supabase account created for ${auth.displayName}") }
                    } else {
                        _uiState.update { it.copy(cloudLoading = false, statusBanner = "Check ${auth.email} to confirm your Supabase account") }
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(cloudLoading = false, statusBanner = "Supabase sign up: ${e.message}") }
                }
            )
        }
    }

    fun supabaseLogin(email: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            val res = cloudClient.supabaseSignIn(email.trim(), password)
            res.fold(
                onSuccess = { auth ->
                    store.saveCloudMeta(_uiState.value.cloudUrl, auth.email, auth.displayName, auth.token)
                    _uiState.update { it.copy(cloudLoading = false, cloudEmail = auth.email, cloudDisplayName = auth.displayName, statusBanner = "Signed in via Supabase as ${auth.displayName}") }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(cloudLoading = false, statusBanner = "Supabase sign in: ${e.message}") }
                }
            )
        }
    }

    fun supabaseResetPassword(email: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            val res = cloudClient.supabaseResetPassword(email.trim())
            _uiState.update {
                it.copy(
                    cloudLoading = false,
                    statusBanner = res.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { e -> "Reset failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun pullCloudItems() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            cloudClient.baseUrl = _uiState.value.cloudUrl
            val res = cloudClient.pullCommunityItems()
            res.fold(
                onSuccess = { items ->
                    _uiState.update { it.copy(cloudLoading = false, communityItems = items, statusBanner = "Pulled ${items.size} cloud sessions") }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(cloudLoading = false, statusBanner = "Pull failed: ${e.message}") }
                }
            )
        }
    }

    fun backupToCloud() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            val s = _uiState.value
            cloudClient.baseUrl = s.cloudUrl
            val res = cloudClient.backupAll(s.sessions, s.ragas, s.customLoops, s.a4Hz, s.fineTuneCents)
            _uiState.update {
                it.copy(cloudLoading = false, statusBanner = res.fold(
                    onSuccess = { ts -> "Cloud backup saved ($ts)" },
                    onFailure = { e -> "Backup failed: ${e.message}" }
                ))
            }
        }
    }

    fun restoreFromCloud() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cloudLoading = true) }
            cloudClient.baseUrl = _uiState.value.cloudUrl
            val res = cloudClient.restoreLatest()
            res.fold(
                onSuccess = { snap ->
                    if (snap.sessions.isNotEmpty()) store.saveSessions(snap.sessions)
                    if (snap.customRagas.isNotEmpty()) store.saveCustomRagas(snap.customRagas)
                    _uiState.update {
                        it.copy(
                            cloudLoading = false,
                            sessions = snap.sessions.ifEmpty { it.sessions },
                            ragas = RagaCatalog.all + snap.customRagas,
                            customLoops = snap.customLoops.ifEmpty { it.customLoops },
                            statusBanner = "Restored backup from ${snap.savedAt}"
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(cloudLoading = false, statusBanner = "Restore failed: ${e.message}") }
                }
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun setPitch(pitch: PitchName) {
        _uiState.update { it.copy(pitch = pitch, tablaTunePitch = pitch) }
        syncEngine()
    }

    fun auditionPitch(pitch: PitchName = _uiState.value.pitch) {
        val s = _uiState.value
        audioEngine.auditionPitch(pitch.frequencyHz(s.a4Hz, s.fineTuneCents.toDouble()))
    }

    fun setA4Hz(hz: Double) {
        _uiState.update { it.copy(a4Hz = hz) }
        persistPrefs()
        syncEngine()
    }

    fun setFineTuneCents(cents: Int) {
        _uiState.update { it.copy(fineTuneCents = cents.coerceIn(-100, 100)) }
        persistPrefs()
        syncEngine()
    }

    fun selectRaga(raga: RagaDef) {
        _uiState.update {
            val newPreset = raga.defaultTanpura
            it.copy(
                activeRagaId = raga.id,
                tanpura1 = it.tanpura1.copy(preset = newPreset, strings = defaultStringsFor(newPreset))
            )
        }
        syncEngine()
    }

    fun saveCustomRaga(raga: RagaDef) {
        _uiState.update { state ->
            val updated = state.ragas.filterNot { it.id == raga.id } + raga.copy(isCustom = true)
            store.saveCustomRagas(updated)
            state.copy(ragas = updated, activeRagaId = raga.id, statusBanner = "Saved raga: ${raga.name}")
        }
        syncEngine()
    }

    fun updateRagaSwaraCents(swara: Swara, cents: Int) {
        _uiState.update { state ->
            val active = state.activeRaga
            val updatedMap = active.swaraCents.toMutableMap().apply { put(swara, cents.coerceIn(-50, 50)) }
            val updatedRaga = active.copy(swaraCents = updatedMap, isCustom = active.isCustom)
            val updatedList = state.ragas.map { if (it.id == active.id) updatedRaga else it }
            if (updatedRaga.isCustom) store.saveCustomRagas(updatedList)
            state.copy(ragas = updatedList)
        }
        syncEngine()
    }

    fun selectTaal(taal: TaalDef) {
        _uiState.update {
            it.copy(activeTaalId = taal.id, bpm = taal.defaultBpm, currentBeat = 0, cycleCount = 1)
        }
        syncEngine()
    }

    fun setBpm(bpm: Int) {
        val clamped = bpm.coerceIn(20, 340)
        val family = TempoFamily.entries.firstOrNull { clamped in it.range } ?: TempoFamily.MADHYA
        _uiState.update { it.copy(bpm = clamped, tempoFamily = family) }
        syncEngine()
    }

    fun setTempoFamily(family: TempoFamily) {
        _uiState.update { it.copy(tempoFamily = family, bpm = family.defaultBpm) }
        syncEngine()
    }

    fun tapTempo() {
        val now = System.currentTimeMillis()
        if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > 2600L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        if (tapTimestamps.size > 6) tapTimestamps.removeFirst()
        if (tapTimestamps.size >= 2) {
            val diffs = tapTimestamps.zipWithNext { a, b -> b - a }
            val avgMs = diffs.average()
            if (avgMs > 150.0) {
                setBpm((60_000.0 / avgMs).roundToInt())
            }
        }
    }

    fun setAutoAccelerate(enabled: Boolean) {
        _uiState.update { it.copy(autoAccelerate = enabled) }
        syncEngine()
    }

    fun setAccelerateTillBpm(tillBpm: Int) {
        _uiState.update { it.copy(accelerateTillBpm = tillBpm.coerceIn(60, 340)) }
    }

    fun setScaleMode(mode: String) {
        _uiState.update { it.copy(scaleMode = mode, statusBanner = "Scale mode: $mode") }
        persistPrefs()
        syncEngine()
    }

    fun setNotationMode(mode: String) {
        _uiState.update { it.copy(notationMode = mode) }
        persistPrefs()
    }

    fun setAppLanguage(lang: String) {
        _uiState.update { it.copy(appLanguage = lang, statusBanner = "Language: $lang") }
        persistPrefs()
    }

    fun toggleFavoriteRaga(ragaId: String) {
        _uiState.update { s ->
            val next = if (ragaId in s.favoriteRagaIds) s.favoriteRagaIds - ragaId else s.favoriteRagaIds + ragaId
            s.copy(favoriteRagaIds = next)
        }
        persistPrefs()
    }

    fun setTanpuraSpacing(spacing: String) {
        _uiState.update { it.copy(tanpuraSpacing = spacing) }
    }

    fun switchTanpuraStrings(slot: Int) {
        val updater: (TanpuraSettings) -> TanpuraSettings = { t ->
            t.copy(strings = t.strings.reversed().mapIndexed { idx, s -> s.copy(index = idx) })
        }
        if (slot == 1) updateTanpura1(updater) else updateTanpura2(updater)
        _uiState.update { it.copy(statusBanner = "Reversed Tanpura $slot string order") }
    }

    fun setHarmoniumExtras(octave: Int? = null, onlyInRaga: Boolean? = null, holdNotes: Boolean? = null, difficulty: Float? = null) {
        _uiState.update {
            it.copy(
                harmoniumOctave = (octave ?: it.harmoniumOctave).coerceIn(-2, 2),
                harmoniumOnlyInRaga = onlyInRaga ?: it.harmoniumOnlyInRaga,
                harmoniumHoldNotes = holdNotes ?: it.harmoniumHoldNotes,
                harmoniumDifficulty = difficulty ?: it.harmoniumDifficulty
            )
        }
    }

    fun setSwarmandalExtras(tilt: Boolean? = null, rotated: Boolean? = null) {
        _uiState.update {
            it.copy(
                swarmandalTiltEnabled = tilt ?: it.swarmandalTiltEnabled,
                swarmandalRotated = rotated ?: it.swarmandalRotated
            )
        }
    }

    fun setMidiTarget(target: String) {
        _uiState.update { it.copy(midiTargetInstrument = target, statusBanner = "MIDI routed to $target") }
    }

    fun setHeadphoneMonitor(enabled: Boolean) {
        if (enabled && !_uiState.value.headphonesConnected) {
            _uiState.update { it.copy(headphoneMonitor = false, statusBanner = "Turn Headphones ON first to avoid audio feedback!") }
            return
        }
        _uiState.update { it.copy(headphoneMonitor = enabled) }
    }

    fun setHeadphonesConnected(connected: Boolean) {
        _uiState.update { it.copy(headphonesConnected = connected, headphoneMonitor = if (!connected) false else it.headphoneMonitor) }
    }

    fun setMicMuted(muted: Boolean) {
        wavRecorder.micGain = if (muted) 0f else _uiState.value.micMonitorLevel
        _uiState.update { it.copy(micMuted = muted) }
    }

    fun setRecordingMusicLevel(level: Float) {
        _uiState.update { it.copy(recordingMusicLevel = level.coerceIn(0f, 1f)) }
    }

    fun setAutoTuneAdjustCents(enabled: Boolean) {
        _uiState.update { it.copy(autoTuneAdjustCents = enabled) }
    }

    fun setVisualLatencyMs(ms: Int) {
        _uiState.update { it.copy(visualLatencyMs = ms.coerceIn(0, 300)) }
    }

    fun setMaxPolyphony(maxVoices: Int) {
        _uiState.update { it.copy(maxPolyphony = maxVoices.coerceIn(8, 48)) }
        syncEngine()
    }

    fun setHarmoniumPlayAtOctave(enabled: Boolean) {
        _uiState.update { it.copy(harmoniumPlayAtOctave = enabled) }
    }

    fun setHarmoniumPumpingFreq(freq: Float) {
        _uiState.update { it.copy(harmoniumPumpingFreq = freq.coerceIn(0f, 1f)) }
    }

    fun setSwarmandalOctaves(octaves: Int) {
        _uiState.update { it.copy(swarmandalOctaves = octaves.coerceIn(1, 3)) }
        syncEngine()
    }

    fun setManjeeraExtras(cycle: String? = null, speedMult: Int? = null) {
        _uiState.update {
            it.copy(
                manjeeraCycle = cycle ?: it.manjeeraCycle,
                manjeeraSpeedMult = (speedMult ?: it.manjeeraSpeedMult).coerceIn(1, 4)
            )
        }
        syncEngine()
    }

    fun resetActiveRagaShrutis() {
        _uiState.update { state ->
            val active = state.activeRaga
            val resetRaga = active.copy(swaraCents = emptyMap())
            val list = state.ragas.map { if (it.id == active.id) resetRaga else it }
            if (resetRaga.isCustom) store.saveCustomRagas(list)
            state.copy(ragas = list, statusBanner = "Reset all shruti offsets to 0¢")
        }
        syncEngine()
    }

    fun playRagaPreview() {
        audioEngine.triggerSwarmandalStrum(ascending = true)
    }

    fun playChord(semitones: List<Int>) {
        semitones.forEach { audioEngine.triggerHarmoniumNote(it, 2.2f) }
    }

    fun setShowMicOverlay(show: Boolean) {
        _uiState.update { it.copy(showMicOverlay = show) }
    }

    fun updateAccelerateParams(stepBpm: Int, everyCycles: Int) {
        _uiState.update {
            it.copy(
                accelerateStepBpm = stepBpm.coerceIn(1, 20),
                accelerateEveryCycles = everyCycles.coerceIn(1, 16)
            )
        }
        syncEngine()
    }

    fun updateTanpura1(transform: (TanpuraSettings) -> TanpuraSettings) {
        _uiState.update { it.copy(tanpura1 = transform(it.tanpura1)) }
        syncEngine()
    }

    fun updateTanpura2(transform: (TanpuraSettings) -> TanpuraSettings) {
        _uiState.update { it.copy(tanpura2 = transform(it.tanpura2)) }
        syncEngine()
    }

    fun setTanpuraPreset(slot: Int, preset: TanpuraStringPreset) {
        val updater: (TanpuraSettings) -> TanpuraSettings = {
            it.copy(preset = preset, strings = defaultStringsFor(preset))
        }
        if (slot == 1) updateTanpura1(updater) else updateTanpura2(updater)
    }

    fun updateTanpuraString(slot: Int, stringIndex: Int, transform: (TanpuraStringConfig) -> TanpuraStringConfig) {
        val updater: (TanpuraSettings) -> TanpuraSettings = { t ->
            t.copy(strings = t.strings.map { if (it.index == stringIndex) transform(it) else it })
        }
        if (slot == 1) updateTanpura1(updater) else updateTanpura2(updater)
    }

    fun setTablaEnabled(enabled: Boolean) {
        _uiState.update { it.copy(tablaEnabled = enabled) }
        syncEngine()
    }

    fun setTablaModel(model: String) {
        _uiState.update { it.copy(tablaModel = model) }
        syncEngine()
    }

    fun setTablaVolumes(dayan: Float, bayan: Float) {
        _uiState.update { it.copy(tablaVolume = dayan, bayanVolume = bayan) }
        syncEngine()
    }

    fun setTablaTunePitch(pitch: PitchName) {
        _uiState.update { it.copy(tablaTunePitch = pitch) }
        syncEngine()
    }

    fun setBayanTuneOffset(offset: Int) {
        _uiState.update { it.copy(bayanTuneOffset = offset.coerceIn(-24, 0)) }
        syncEngine()
    }

    fun setTablaFills(enabled: Boolean) {
        _uiState.update { it.copy(tablaFillsEnabled = enabled) }
        syncEngine()
    }

    fun playManualTabla(bol: TablaBol) {
        if (_uiState.value.isLoopRecording) {
            loopEventsBuffer.add(LoopEvent(System.currentTimeMillis() - loopRecordStartMs, bol.name, 0))
        }
        audioEngine.triggerTablaBol(bol)
    }

    fun setHarmonium(enabled: Boolean? = null, volume: Float? = null, sustain: Float? = null) {
        _uiState.update {
            it.copy(
                harmoniumEnabled = enabled ?: it.harmoniumEnabled,
                harmoniumVolume = volume ?: it.harmoniumVolume,
                harmoniumSustain = sustain ?: it.harmoniumSustain
            )
        }
        syncEngine()
    }

    fun playManualHarmonium(semitone: Int) {
        val shifted = semitone + (_uiState.value.harmoniumOctave * 12)
        val dur = if (_uiState.value.harmoniumHoldNotes) 2.2f else 0.9f
        if (_uiState.value.isLoopRecording) {
            loopEventsBuffer.add(LoopEvent(System.currentTimeMillis() - loopRecordStartMs, "H", shifted))
        }
        audioEngine.triggerHarmoniumNote(shifted, dur)
        if (_uiState.value.harmoniumPlayAtOctave) {
            audioEngine.triggerHarmoniumNote(shifted + 12, dur)
        }
    }

    fun setSwarmandal(enabled: Boolean? = null, volume: Float? = null, intervalSec: Int? = null) {
        _uiState.update {
            it.copy(
                swarmandalEnabled = enabled ?: it.swarmandalEnabled,
                swarmandalVolume = volume ?: it.swarmandalVolume,
                swarmandalIntervalSeconds = intervalSec ?: it.swarmandalIntervalSeconds
            )
        }
        syncEngine()
    }

    fun playSwarmandalStrum(ascending: Boolean = true) = audioEngine.triggerSwarmandalStrum(ascending)

    fun setManjeera(enabled: Boolean? = null, model: String? = null, volume: Float? = null) {
        _uiState.update {
            it.copy(
                manjeeraEnabled = enabled ?: it.manjeeraEnabled,
                manjeeraModel = model ?: it.manjeeraModel,
                manjeeraVolume = volume ?: it.manjeeraVolume
            )
        }
        syncEngine()
    }

    fun playManjeeraHit() = audioEngine.triggerManjeeraHit(1.0f)

    fun setVibraphone(enabled: Boolean? = null, volume: Float? = null) {
        _uiState.update {
            it.copy(
                vibraphoneEnabled = enabled ?: it.vibraphoneEnabled,
                vibraphoneVolume = volume ?: it.vibraphoneVolume
            )
        }
        syncEngine()
    }

    fun setMasterVolume(volume: Float) {
        _uiState.update { it.copy(masterVolume = volume.coerceIn(0f, 1f)) }
        syncEngine()
    }

    fun setMicMonitorLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        wavRecorder.micGain = clamped
        _uiState.update { it.copy(micMonitorLevel = clamped) }
    }

    fun selectFxInstrument(id: InstrumentId) {
        _uiState.update { it.copy(selectedFxInstrument = id) }
    }

    fun updateSelectedFx(transform: (InstrumentFx) -> InstrumentFx) {
        _uiState.update { s ->
            val id = s.selectedFxInstrument
            val current = s.fxMap[id] ?: InstrumentFx()
            val updated = s.fxMap.toMutableMap().apply { put(id, transform(current)) }
            s.copy(fxMap = updated)
        }
        syncEngine()
    }

    fun loadSession(session: SessionPreset) {
        _uiState.update {
            it.copy(
                activeSessionId = session.id,
                pitch = session.pitch,
                tablaTunePitch = session.pitch,
                activeRagaId = session.ragaId,
                activeTaalId = session.taalId,
                bpm = session.bpm,
                tempoFamily = session.tempoFamily,
                a4Hz = session.a4Hz,
                fineTuneCents = session.fineTuneCents,
                statusBanner = "Loaded session: ${session.name}"
            )
        }
        syncEngine()
    }

    fun saveSessionAs(name: String) {
        val cleanName = name.trim().ifEmpty { "My Riyaz" }
        val s = _uiState.value
        val preset = SessionPreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            pitch = s.pitch,
            ragaId = s.activeRagaId,
            taalId = s.activeTaalId,
            bpm = s.bpm,
            tempoFamily = s.tempoFamily,
            a4Hz = s.a4Hz,
            fineTuneCents = s.fineTuneCents
        )
        _uiState.update {
            val updated = it.sessions + preset
            store.saveSessions(updated)
            it.copy(sessions = updated, activeSessionId = preset.id, statusBanner = "Saved: $cleanName")
        }
    }

    fun deleteActiveSession() {
        _uiState.update { s ->
            if (s.sessions.size <= 1) return@update s.copy(statusBanner = "Keep at least one session")
            val remaining = s.sessions.filterNot { it.id == s.activeSessionId }
            store.saveSessions(remaining)
            s.copy(sessions = remaining, activeSessionId = remaining.first().id, statusBanner = "Session deleted")
        }
    }

    fun setTunerRunning(run: Boolean) {
        if (run) {
            pitchDetector.setRootHz(_uiState.value.rootFreqHz)
            pitchDetector.start()
        } else {
            pitchDetector.stop()
        }
        _uiState.update { it.copy(tunerRunning = run) }
    }

    fun autoTuneFromMic() {
        val hz = _uiState.value.detectedHz
        if (hz <= 60.0) {
            _uiState.update { it.copy(statusBanner = "Sing or play Sa into mic while Tuner is active") }
            return
        }
        val nearest = PitchName.entries.minByOrNull {
            kotlin.math.abs(it.frequencyHz(_uiState.value.a4Hz, 0.0) - hz)
        } ?: return
        setPitch(nearest)
        _uiState.update { it.copy(statusBanner = "Auto-tuned Sa to ${nearest.label}") }
    }

    override fun onCleared() {
        wavRecorder.stop()
        wavRecorder.stopPlayback()
        midiManager.close()
        audioEngine.stop()
        pitchDetector.stop()
        super.onCleared()
    }
}
