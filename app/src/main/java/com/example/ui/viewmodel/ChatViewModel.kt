package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesManager
import com.example.data.apps.AppPackager
import com.example.data.local.BuiltAppEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.SavedPromptEntity
import com.example.data.local.VelaDatabase
import com.example.data.model.AiMode
import com.example.data.model.AiStudioToolId
import android.content.Intent
import com.example.data.model.AppExportFormat
import com.example.data.model.BuiltAppItem
import com.example.data.model.ChatMessageItem
import com.example.data.model.ChatSessionItem
import com.example.data.model.ComputerGeneratedArtifact
import com.example.data.model.ComputerStepStatus
import com.example.data.model.ComputerUseUiState
import com.example.data.model.ConversationStats
import com.example.data.model.ExtractedBuiltApp
import com.example.data.model.extractBuildableAppInfo
import com.example.data.model.isAppBuildRequest
import com.example.data.workspace.WorkspaceEntry
import com.example.data.workspace.WorkspaceFileManager
import com.example.data.model.GenerationUiState
import com.example.data.model.Export3dFormat
import com.example.data.model.LayoutPreference
import com.example.data.model.MaterialFinish
import com.example.data.model.Model3dCategory
import com.example.data.model.ModelSpeed
import com.example.data.model.SavedPromptItem
import com.example.data.model.Scene3d
import com.example.data.model.SurgicalImageEditUiState
import com.example.data.model.TextTo3dUiState
import com.example.data.model.ThemePreference
import com.example.data.model.buildCombinedWebPreviewIfMultiBlock
import com.example.data.remote.Gemini3dService
import com.example.data.remote.GeminiMediaService
import com.example.data.remote.GeminiRepository
import com.example.data.audio.AudioWavUtil
import com.example.data.audio.VoiceSampleRecorder
import com.example.data.model.CustomVoiceProfile
import com.example.data.model.GeneratedVoiceClip
import com.example.data.model.VoiceCloneUiState
import com.example.data.model.VoiceLanguage
import com.example.data.model.VoicePersonality
import com.example.data.model.VoiceStudioUiState
import com.example.data.model.VoiceStylePreset
import com.example.data.remote.GeminiVoiceService
import com.example.data.three.MeshBuilderAndExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "ChatViewModel"
private val CODE_FENCE_REGEX = Regex("```[a-zA-Z0-9+#_-]*\\s*\\n")

enum class HistoryFilter {
    ALL,
    PINNED,
    CPP,
    HTML,
    APP,
    CODE
}

data class ChatUiState(
    val activeSessionId: Long? = null,
    val isIncognito: Boolean = false,
    val activeMode: AiMode = AiMode.GENERAL,
    val modelSpeed: ModelSpeed = ModelSpeed.SMART,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val layoutPreference: LayoutPreference = LayoutPreference.AUTO,
    val isDesktopSidebarOpen: Boolean = true,
    val activeHtmlPreview: String? = null,
    val selectedLanguageIds: List<String> = emptyList(),
    val autoPreviewEnabled: Boolean = true,
    val draftText: String = "",
    val pendingImagePath: String? = null,
    val isAttachingImage: Boolean = false,
    val searchQuery: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val generationState: GenerationUiState = GenerationUiState.Idle,
    val followUpSuggestions: List<String> = emptyList(),
    val sessions: List<ChatSessionItem> = emptyList(),
    val savedPrompts: List<SavedPromptItem> = emptyList(),
    val messages: List<ChatMessageItem> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = VelaDatabase.getInstance(application).velaDao()
    private val prefs = PreferencesManager(application)
    private val geminiRepo = GeminiRepository(application)
    private val mediaService = GeminiMediaService(application)
    private val model3dService = Gemini3dService()
    private val voiceService = GeminiVoiceService(application)
    private val voiceSampleRecorder = VoiceSampleRecorder()
    private val workspace = WorkspaceFileManager(application)

    private val incognitoIdGen = AtomicLong(-1L)

    private val activeSessionIdFlow = MutableStateFlow<Long?>(null)
    private val isIncognitoFlow = MutableStateFlow(false)
    private val incognitoMessagesFlow = MutableStateFlow<List<ChatMessageItem>>(emptyList())
    private val activeModeFlow = MutableStateFlow(prefs.defaultMode)
    private val modelSpeedFlow = MutableStateFlow(prefs.defaultSpeed)
    private val themePreferenceFlow = MutableStateFlow(prefs.themePreference)
    private val layoutPreferenceFlow = MutableStateFlow(prefs.layoutPreference)
    private val isDesktopSidebarOpenFlow = MutableStateFlow(true)
    private val activeHtmlPreviewFlow = MutableStateFlow<String?>(null)
    private val selectedLanguageIdsFlow = MutableStateFlow(prefs.selectedLanguageIds)
    private val autoPreviewEnabledFlow = MutableStateFlow(prefs.autoPreviewApps)
    private val draftTextFlow = MutableStateFlow("")
    private val pendingImagePathFlow = MutableStateFlow<String?>(null)
    private val isAttachingImageFlow = MutableStateFlow(false)
    private val searchQueryFlow = MutableStateFlow("")
    private val historyFilterFlow = MutableStateFlow(HistoryFilter.ALL)
    private val generationStateFlow = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    private val followUpSuggestionsFlow = MutableStateFlow<List<String>>(emptyList())

    // Dedicated AI Studio tool states (isolated to avoid full chat recomposition churn)
    private val _surgicalEditSourcePath = MutableStateFlow<String?>(null)
    val surgicalEditSourcePath: StateFlow<String?> = _surgicalEditSourcePath.asStateFlow()
    private val _surgicalEditState = MutableStateFlow<SurgicalImageEditUiState>(SurgicalImageEditUiState.Idle)
    val surgicalEditState: StateFlow<SurgicalImageEditUiState> = _surgicalEditState.asStateFlow()

    private val _computerUseScreenshotPath = MutableStateFlow<String?>(null)
    val computerUseScreenshotPath: StateFlow<String?> = _computerUseScreenshotPath.asStateFlow()
    private val _computerUseState = MutableStateFlow<ComputerUseUiState>(ComputerUseUiState.Idle)
    val computerUseState: StateFlow<ComputerUseUiState> = _computerUseState.asStateFlow()
    private val _workspaceEntries = MutableStateFlow<List<WorkspaceEntry>>(emptyList())
    val workspaceEntries: StateFlow<List<WorkspaceEntry>> = _workspaceEntries.asStateFlow()
    private val _computerStepStatuses = MutableStateFlow<Map<Int, ComputerStepStatus>>(emptyMap())
    val computerStepStatuses: StateFlow<Map<Int, ComputerStepStatus>> = _computerStepStatuses.asStateFlow()
    private val _lastArtifactEntry = MutableStateFlow<WorkspaceEntry?>(null)
    val lastArtifactEntry: StateFlow<WorkspaceEntry?> = _lastArtifactEntry.asStateFlow()

    // Dedicated My Apps Launcher & Direct Downloadable App states
    val builtApps: StateFlow<List<BuiltAppItem>> = dao.observeBuiltApps()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )
    private val _runningApp = MutableStateFlow<Pair<BuiltAppItem, String>?>(null)
    val runningApp: StateFlow<Pair<BuiltAppItem, String>?> = _runningApp.asStateFlow()
    private val _apkKitGuideApp = MutableStateFlow<BuiltAppItem?>(null)
    val apkKitGuideApp: StateFlow<BuiltAppItem?> = _apkKitGuideApp.asStateFlow()
    private val _viewCodePayload = MutableStateFlow<Pair<String, String>?>(null)
    val viewCodePayload: StateFlow<Pair<String, String>?> = _viewCodePayload.asStateFlow()
    private val _streamingBuildActive = MutableStateFlow(false)
    val streamingBuildActive: StateFlow<Boolean> = _streamingBuildActive.asStateFlow()
    private val _isExportingBuiltApp = MutableStateFlow(false)
    val isExportingBuiltApp: StateFlow<Boolean> = _isExportingBuiltApp.asStateFlow()

    // Dedicated Text-to-3D Studio state (isolated for snappy real-time material & lighting edits)
    private val _textTo3dState = MutableStateFlow<TextTo3dUiState>(TextTo3dUiState.Idle)
    val textTo3dState: StateFlow<TextTo3dUiState> = _textTo3dState.asStateFlow()
    private val _currentScene3d = MutableStateFlow<Scene3d?>(null)
    val currentScene3d: StateFlow<Scene3d?> = _currentScene3d.asStateFlow()
    private val _isExporting3d = MutableStateFlow(false)
    val isExporting3d: StateFlow<Boolean> = _isExporting3d.asStateFlow()
    private val _last3dExportStatus = MutableStateFlow<String?>(null)
    val last3dExportStatus: StateFlow<String?> = _last3dExportStatus.asStateFlow()

    // Dedicated Voice Cloning & Emotional TTS Studio states
    private val _voiceStudioState = MutableStateFlow<VoiceStudioUiState>(VoiceStudioUiState.Idle)
    val voiceStudioState: StateFlow<VoiceStudioUiState> = _voiceStudioState.asStateFlow()
    private val _voiceCloneState = MutableStateFlow<VoiceCloneUiState>(VoiceCloneUiState.Idle)
    val voiceCloneState: StateFlow<VoiceCloneUiState> = _voiceCloneState.asStateFlow()
    private val _currentVoiceClip = MutableStateFlow<GeneratedVoiceClip?>(null)
    val currentVoiceClip: StateFlow<GeneratedVoiceClip?> = _currentVoiceClip.asStateFlow()
    private val _customVoiceProfiles = MutableStateFlow(
        CustomVoiceProfile.listFromJson(prefs.customVoiceProfilesJson)
    )
    val customVoiceProfiles: StateFlow<List<CustomVoiceProfile>> = _customVoiceProfiles.asStateFlow()
    private val _isRecordingSample = MutableStateFlow(false)
    val isRecordingSample: StateFlow<Boolean> = _isRecordingSample.asStateFlow()
    private val _recordingSeconds = MutableStateFlow(0f)
    val recordingSeconds: StateFlow<Float> = _recordingSeconds.asStateFlow()
    private val _recordingLevel = MutableStateFlow(0f)
    val recordingLevel: StateFlow<Float> = _recordingLevel.asStateFlow()
    private val _isExportingAudio = MutableStateFlow(false)
    val isExportingAudio: StateFlow<Boolean> = _isExportingAudio.asStateFlow()
    private val _lastAudioExportStatus = MutableStateFlow<String?>(null)
    val lastAudioExportStatus: StateFlow<String?> = _lastAudioExportStatus.asStateFlow()
    private var recordingJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var activeGenerationJob: Job? = null
    private var followUpJob: Job? = null

    init {
        refreshWorkspace()
    }

    private val sessionsFlow = combine(
        dao.observeSessions(),
        searchQueryFlow,
        historyFilterFlow
    ) { entities, query, filter ->
        val normalized = query.trim().lowercase()
        entities
            .filter { entity ->
                val matchesSearch = normalized.isEmpty() ||
                    entity.title.lowercase().contains(normalized) ||
                    entity.previewText.lowercase().contains(normalized)
                val matchesFilter = when (filter) {
                    HistoryFilter.ALL -> true
                    HistoryFilter.PINNED -> entity.isPinned
                    HistoryFilter.CPP -> entity.modeId == AiMode.CPP.id
                    HistoryFilter.HTML -> entity.modeId == AiMode.HTML.id
                    HistoryFilter.APP -> entity.modeId == AiMode.APP_BUILDER.id
                    HistoryFilter.CODE -> entity.modeId == AiMode.CODE.id
                }
                matchesSearch && matchesFilter
            }
            .map { it.toDomain() }
    }

    private val savedPromptsFlow = dao.observeSavedPrompts().map { list ->
        list.map {
            SavedPromptItem(
                id = it.id,
                title = it.title,
                prompt = it.prompt,
                mode = AiMode.fromId(it.modeId),
                isBuiltIn = false
            )
        }
    }

    private val persistedMessagesFlow = activeSessionIdFlow.flatMapLatest { sessionId ->
        if (sessionId == null) {
            flowOf(emptyList())
        } else {
            dao.observeMessages(sessionId).map { list -> list.map { it.toDomain() } }
        }
    }

    private val activeMessagesFlow = combine(
        isIncognitoFlow,
        incognitoMessagesFlow,
        persistedMessagesFlow
    ) { incognito, tempMessages, dbMessages ->
        if (incognito) tempMessages else dbMessages
    }

    val uiState: StateFlow<ChatUiState> = combine(
        combine(
            activeSessionIdFlow,
            isIncognitoFlow,
            activeModeFlow,
            modelSpeedFlow,
            themePreferenceFlow
        ) { sessionId, incognito, mode, speed, theme ->
            PrimarySlice(sessionId, incognito, mode, speed, theme)
        },
        combine(
            draftTextFlow,
            pendingImagePathFlow,
            isAttachingImageFlow,
            searchQueryFlow,
            historyFilterFlow
        ) { draft, imagePath, attaching, query, filter ->
            SecondarySlice(draft, imagePath, attaching, query, filter)
        },
        combine(
            generationStateFlow,
            followUpSuggestionsFlow,
            savedPromptsFlow,
            combine(
                layoutPreferenceFlow,
                isDesktopSidebarOpenFlow,
                activeHtmlPreviewFlow,
                selectedLanguageIdsFlow,
                autoPreviewEnabledFlow
            ) { layout, sidebarOpen, htmlPreview, selectedLangs, autoPreview ->
                LayoutSlice(layout, sidebarOpen, htmlPreview, selectedLangs, autoPreview)
            }
        ) { genState, followUps, prompts, layoutSlice ->
            TertiarySlice(genState, followUps, prompts, layoutSlice)
        },
        sessionsFlow,
        activeMessagesFlow
    ) { p, s, t, sessions, messages ->
        ChatUiState(
            activeSessionId = p.sessionId,
            isIncognito = p.isIncognito,
            activeMode = p.mode,
            modelSpeed = p.speed,
            themePreference = p.theme,
            layoutPreference = t.layout.layoutPreference,
            isDesktopSidebarOpen = t.layout.isDesktopSidebarOpen,
            activeHtmlPreview = t.layout.activeHtmlPreview,
            selectedLanguageIds = t.layout.selectedLanguageIds,
            autoPreviewEnabled = t.layout.autoPreviewEnabled,
            draftText = s.draft,
            pendingImagePath = s.imagePath,
            isAttachingImage = s.attaching,
            searchQuery = s.query,
            historyFilter = s.filter,
            generationState = t.genState,
            followUpSuggestions = t.followUps,
            sessions = sessions,
            savedPrompts = t.prompts,
            messages = messages
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ChatUiState(
            activeMode = prefs.defaultMode,
            modelSpeed = prefs.defaultSpeed,
            themePreference = prefs.themePreference,
            layoutPreference = prefs.layoutPreference,
            selectedLanguageIds = prefs.selectedLanguageIds,
            autoPreviewEnabled = prefs.autoPreviewApps
        )
    )

    fun updateDraft(text: String) {
        draftTextFlow.value = text
    }

    fun appendDictatedText(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val current = draftTextFlow.value
        draftTextFlow.value = if (current.isBlank()) cleaned else "$current $cleaned"
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        historyFilterFlow.value = filter
    }

    fun setThemePreference(preference: ThemePreference) {
        prefs.themePreference = preference
        themePreferenceFlow.value = preference
    }

    fun setLayoutPreference(preference: LayoutPreference, announce: Boolean = false) {
        prefs.layoutPreference = preference
        layoutPreferenceFlow.value = preference
        if (announce) {
            val msg = when (preference) {
                LayoutPreference.AUTO -> "View: Auto (rotates with device)"
                LayoutPreference.MOBILE -> "Switched to Mobile view"
                LayoutPreference.DESKTOP -> "Switched to PC / Laptop view"
            }
            _events.tryEmit(msg)
        }
    }

    fun cycleLayoutPreference() {
        val entries = LayoutPreference.entries
        val next = entries[(entries.indexOf(layoutPreferenceFlow.value) + 1) % entries.size]
        setLayoutPreference(next, announce = true)
    }

    fun toggleDesktopSidebar() {
        isDesktopSidebarOpenFlow.value = !isDesktopSidebarOpenFlow.value
    }

    fun setDesktopSidebarOpen(open: Boolean) {
        isDesktopSidebarOpenFlow.value = open
    }

    fun openHtmlPreview(htmlCode: String) {
        activeHtmlPreviewFlow.value = htmlCode
    }

    fun closeHtmlPreview() {
        activeHtmlPreviewFlow.value = null
    }

    fun toggleLanguage(languageId: String) {
        val current = selectedLanguageIdsFlow.value
        val updated = if (languageId in current) {
            current.filterNot { it == languageId }
        } else {
            current + languageId
        }
        prefs.selectedLanguageIds = updated
        selectedLanguageIdsFlow.value = updated
    }

    fun setSelectedLanguages(languageIds: List<String>) {
        val updated = languageIds.distinct()
        prefs.selectedLanguageIds = updated
        selectedLanguageIdsFlow.value = updated
    }

    fun clearSelectedLanguages() {
        prefs.selectedLanguageIds = emptyList()
        selectedLanguageIdsFlow.value = emptyList()
    }

    fun setAutoPreviewEnabled(enabled: Boolean) {
        prefs.autoPreviewApps = enabled
        autoPreviewEnabledFlow.value = enabled
        _events.tryEmit(
            if (enabled) "Instant App & Game Previews ON"
            else "Instant App & Game Previews OFF"
        )
    }

    fun attachCameraBitmap(bitmap: Bitmap) {
        val incognito = isIncognitoFlow.value
        viewModelScope.launch {
            isAttachingImageFlow.value = true
            try {
                val previous = pendingImagePathFlow.value
                val savedPath = geminiRepo.saveBitmapAttachment(bitmap, incognito = incognito)
                pendingImagePathFlow.value = savedPath
                if (previous != null) {
                    geminiRepo.deleteAttachmentFile(previous)
                }
                if (draftTextFlow.value.isBlank()) {
                    draftTextFlow.value = "Analyze what you see here in detail! 👀"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save camera snapshot", e)
                _events.tryEmit("Couldn’t process that camera photo.")
            } finally {
                isAttachingImageFlow.value = false
            }
        }
    }

    fun setSurgicalEditSourceUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val path = geminiRepo.saveCompressedAttachment(uri, incognito = false)
                val previous = _surgicalEditSourcePath.value
                _surgicalEditSourcePath.value = path
                _surgicalEditState.value = SurgicalImageEditUiState.Idle
                if (previous != null) geminiRepo.deleteAttachmentFile(previous)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load edit source image", e)
                _surgicalEditState.value = SurgicalImageEditUiState.Error(
                    e.localizedMessage ?: "Couldn’t load that photo."
                )
            }
        }
    }

    fun clearSurgicalEditSource() {
        val prev = _surgicalEditSourcePath.value
        _surgicalEditSourcePath.value = null
        _surgicalEditState.value = SurgicalImageEditUiState.Idle
        if (prev != null) geminiRepo.deleteAttachmentFile(prev)
    }

    fun runSurgicalImageEdit(instruction: String) {
        val cleaned = instruction.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _surgicalEditState.value = SurgicalImageEditUiState.Loading
            try {
                val outPath = mediaService.generateOrEditImage(
                    sourceImagePath = _surgicalEditSourcePath.value,
                    instruction = cleaned
                )
                _surgicalEditState.value = SurgicalImageEditUiState.Success(outPath)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Surgical image edit timed out", e)
                _surgicalEditState.value = SurgicalImageEditUiState.Error(
                    "Image synthesis timed out after 60 seconds. Please try again."
                )
            } catch (e: CancellationException) {
                _surgicalEditState.value = SurgicalImageEditUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Surgical image edit failed", e)
                _surgicalEditState.value = SurgicalImageEditUiState.Error(
                    e.localizedMessage ?: "Image editing failed. Check Firebase Blaze plan & App Check."
                )
            }
        }
    }

    fun setComputerUseScreenshotUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val path = geminiRepo.saveCompressedAttachment(uri, incognito = false)
                val previous = _computerUseScreenshotPath.value
                _computerUseScreenshotPath.value = path
                if (previous != null) geminiRepo.deleteAttachmentFile(previous)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load screenshot", e)
                _events.tryEmit("Couldn’t load that screenshot.")
            }
        }
    }

    fun setComputerUseScreenshotBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            try {
                val path = geminiRepo.saveBitmapAttachment(bitmap, incognito = false)
                val previous = _computerUseScreenshotPath.value
                _computerUseScreenshotPath.value = path
                if (previous != null) geminiRepo.deleteAttachmentFile(previous)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save computer use camera snapshot", e)
                _events.tryEmit("Couldn’t capture that photo.")
            }
        }
    }

    fun clearComputerUseScreenshot() {
        val prev = _computerUseScreenshotPath.value
        _computerUseScreenshotPath.value = null
        if (prev != null) geminiRepo.deleteAttachmentFile(prev)
    }

    fun runComputerUsePlan(goal: String, targetOs: String) {
        val cleaned = goal.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _computerUseState.value = ComputerUseUiState.Loading
            _computerStepStatuses.value = emptyMap()
            _lastArtifactEntry.value = null
            try {
                val plan = mediaService.generateComputerUsePlan(
                    goal = cleaned,
                    targetOs = targetOs,
                    screenshotPath = _computerUseScreenshotPath.value
                )
                val initialStatuses = plan.steps.associate { step ->
                    val status = when {
                        step.needsApproval -> ComputerStepStatus.AWAITING_APPROVAL
                        !step.executableOnDevice -> ComputerStepStatus.MANUAL_SCRIPT
                        else -> ComputerStepStatus.PENDING
                    }
                    step.index to status
                }
                _computerStepStatuses.value = initialStatuses
                _computerUseState.value = ComputerUseUiState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Computer use plan timed out", e)
                _computerUseState.value = ComputerUseUiState.Error(
                    "Planning timed out. Please try again."
                )
            } catch (e: CancellationException) {
                _computerUseState.value = ComputerUseUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Computer use planning failed", e)
                _computerUseState.value = ComputerUseUiState.Error(
                    e.localizedMessage ?: "Couldn’t generate action plan."
                )
            }
        }
    }

    fun refreshWorkspace() {
        viewModelScope.launch {
            runCatching { workspace.listEntries() }
                .onSuccess { _workspaceEntries.value = it }
                .onFailure { Log.e(TAG, "Failed to list workspace entries", it) }
        }
    }

    fun updateComputerStepStatus(stepIndex: Int, status: ComputerStepStatus) {
        _computerStepStatuses.value = _computerStepStatuses.value + (stepIndex to status)
    }

    fun saveGeneratedArtifact(
        artifact: ComputerGeneratedArtifact,
        onSaved: ((WorkspaceEntry) -> Unit)? = null
    ) {
        viewModelScope.launch {
            runCatching {
                workspace.writeFile(artifact.folder, artifact.fileName, artifact.content)
            }.onSuccess { entry ->
                _lastArtifactEntry.value = entry
                refreshWorkspace()
                _events.tryEmit("Saved ${entry.relativePath}")
                onSaved?.invoke(entry)
            }.onFailure { err ->
                Log.e(TAG, "Failed to save artifact", err)
                _events.tryEmit(err.localizedMessage ?: "Couldn’t save file.")
            }
        }
    }

    fun createWorkspaceFolder(folderName: String) {
        viewModelScope.launch {
            runCatching { workspace.createFolder(folderName) }
                .onSuccess { safe ->
                    refreshWorkspace()
                    _events.tryEmit("Created folder: $safe")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Enter a valid folder name.")
                }
        }
    }

    fun saveWorkspaceFile(folder: String, fileName: String, content: String) {
        viewModelScope.launch {
            runCatching { workspace.writeFile(folder, fileName, content) }
                .onSuccess { entry ->
                    refreshWorkspace()
                    _events.tryEmit("Saved ${entry.relativePath}")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn’t save file.")
                }
        }
    }

    fun readWorkspaceFile(relativePath: String, onLoaded: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { workspace.readFile(relativePath) }
                .onSuccess(onLoaded)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn’t open file.")
                }
        }
    }

    fun moveWorkspaceFile(relativePath: String, targetFolder: String) {
        viewModelScope.launch {
            runCatching { workspace.moveFile(relativePath, targetFolder) }
                .onSuccess { entry ->
                    if (_lastArtifactEntry.value?.relativePath == relativePath) {
                        _lastArtifactEntry.value = entry
                    }
                    refreshWorkspace()
                    _events.tryEmit("Moved to ${entry.relativePath}")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn’t move file.")
                }
        }
    }

    fun deleteWorkspaceEntry(relativePath: String) {
        viewModelScope.launch {
            runCatching { workspace.deleteEntry(relativePath) }
                .onSuccess { deleted ->
                    if (deleted) {
                        if (_lastArtifactEntry.value?.relativePath == relativePath) {
                            _lastArtifactEntry.value = null
                        }
                        refreshWorkspace()
                        _events.tryEmit("Deleted $relativePath")
                    }
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn’t delete item.")
                }
        }
    }

    fun exportWorkspaceFile(relativePath: String) {
        viewModelScope.launch {
            runCatching { workspace.exportToDownloads(relativePath) }
                .onSuccess { res ->
                    if (res.success) {
                        _events.tryEmit("Exported → ${res.locationLabel}")
                    } else {
                        _events.tryEmit(res.errorMessage ?: "Export failed.")
                    }
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Export failed.")
                }
        }
    }

    fun saveAutomationScriptToWorkspace(scriptLanguage: String, script: String) {
        if (script.isBlank()) return
        val ext = when (scriptLanguage.lowercase()) {
            "python", "py" -> "py"
            "bash", "sh", "shell" -> "sh"
            "powershell", "ps1" -> "ps1"
            "javascript", "js", "playwright" -> "js"
            "typescript", "ts" -> "ts"
            else -> "txt"
        }
        val fileName = "vela_workflow_${System.currentTimeMillis() % 10000}.$ext"
        saveWorkspaceFile("scripts", fileName, script)
    }

    fun openWorkspaceEntryInBrowserIntent(relativePath: String): Intent? =
        runCatching { workspace.buildOpenInBrowserIntent(relativePath) }.getOrNull()

    fun shareWorkspaceEntryIntent(relativePath: String): Intent? =
        runCatching { workspace.buildShareFileIntent(relativePath) }.getOrNull()

    fun openWorkspaceHtmlInPreview(relativePath: String, onOpened: (() -> Unit)? = null) {
        readWorkspaceFile(relativePath) { html ->
            activeHtmlPreviewFlow.value = html
            onOpened?.invoke()
        }
    }

    fun generate3dModel(prompt: String, category: Model3dCategory) {
        val cleaned = prompt.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _last3dExportStatus.value = null
            _textTo3dState.value = TextTo3dUiState.Loading("Sculpting 3D geometry & materials…")
            try {
                val scene = model3dService.generateScene3d(cleaned, category)
                _currentScene3d.value = scene
                _textTo3dState.value = TextTo3dUiState.Success(scene)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "3D model generation timed out", e)
                _textTo3dState.value = TextTo3dUiState.Error(
                    "3D generation timed out. Please try a simpler prompt or retry."
                )
            } catch (e: CancellationException) {
                _textTo3dState.value = TextTo3dUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "3D model generation failed", e)
                _textTo3dState.value = TextTo3dUiState.Error(
                    e.localizedMessage ?: "Couldn’t generate 3D model. Check connection & try again."
                )
            }
        }
    }

    fun editCurrent3dModel(editInstruction: String) {
        val scene = _currentScene3d.value ?: return
        val cleaned = editInstruction.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _last3dExportStatus.value = null
            _textTo3dState.value = TextTo3dUiState.Loading("Editing 3D model parts & lighting…")
            try {
                val updated = model3dService.editScene3d(scene, cleaned)
                _currentScene3d.value = updated
                _textTo3dState.value = TextTo3dUiState.Success(updated)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "3D model edit timed out", e)
                _textTo3dState.value = TextTo3dUiState.Error("3D edit timed out. Please try again.")
            } catch (e: CancellationException) {
                _textTo3dState.value = TextTo3dUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "3D model edit failed", e)
                _textTo3dState.value = TextTo3dUiState.Error(
                    e.localizedMessage ?: "Couldn’t edit the 3D model."
                )
            }
        }
    }

    fun importObjUri(uri: Uri) {
        viewModelScope.launch {
            _last3dExportStatus.value = null
            _textTo3dState.value = TextTo3dUiState.Loading("Importing .OBJ mesh…")
            try {
                val (fileName, objText) = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "imported_model.obj"
                    val content = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read the selected file.")
                    name to content
                }
                val importedScene = MeshBuilderAndExporter.importObjText(objText, fileName)
                _currentScene3d.value = importedScene
                _textTo3dState.value = TextTo3dUiState.Success(importedScene)
                _events.tryEmit("Imported ${importedScene.name}")
            } catch (e: CancellationException) {
                _textTo3dState.value = TextTo3dUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OBJ import failed", e)
                _textTo3dState.value = TextTo3dUiState.Error(
                    e.localizedMessage ?: "Couldn’t parse that .OBJ file."
                )
            }
        }
    }

    fun update3dMaterial(
        partId: String?,
        finish: MaterialFinish?,
        colorHex: String?,
        roughness: Float?,
        metalness: Float?,
        emissive: Float?
    ) {
        val current = _currentScene3d.value ?: return
        val updatedParts = current.parts.map { part ->
            if (partId == null || part.id == partId) {
                part.copy(
                    material = finish ?: part.material,
                    colorHex = colorHex ?: part.colorHex,
                    roughness = roughness ?: part.roughness,
                    metalness = metalness ?: part.metalness,
                    emissiveIntensity = emissive ?: part.emissiveIntensity
                )
            } else part
        }
        val updatedImported = current.importedMesh?.let { raw ->
            if (partId == null) {
                raw.copy(
                    material = finish ?: raw.material,
                    colorHex = colorHex ?: raw.colorHex,
                    roughness = roughness ?: raw.roughness,
                    metalness = metalness ?: raw.metalness,
                    emissiveIntensity = emissive ?: raw.emissiveIntensity
                )
            } else raw
        }
        val updated = current.copy(parts = updatedParts, importedMesh = updatedImported)
        _currentScene3d.value = updated
        if (_textTo3dState.value is TextTo3dUiState.Success) {
            _textTo3dState.value = TextTo3dUiState.Success(updated)
        }
    }

    fun export3dModel(format: Export3dFormat) {
        val scene = _currentScene3d.value ?: return
        if (_isExporting3d.value) return
        viewModelScope.launch {
            _isExporting3d.value = true
            try {
                val res = MeshBuilderAndExporter.save3dFileToDownloads(
                    context = getApplication(),
                    scene = scene,
                    format = format
                )
                if (res.success) {
                    val kb = maxOf(1, res.byteSize / 1024)
                    val msg = "Saved ${format.label} (${kb} KB) → ${res.locationLabel}"
                    _last3dExportStatus.value = msg
                    _events.tryEmit("Exported ${res.fileName}")
                } else {
                    val err = res.errorMessage ?: "Export failed."
                    _last3dExportStatus.value = err
                    _events.tryEmit(err)
                }
            } finally {
                _isExporting3d.value = false
            }
        }
    }

    fun send3dSummaryToChat(scene: Scene3d) {
        val triCount = MeshBuilderAndExporter.countTotalTriangles(scene)
        val partsSummary = if (scene.parts.isNotEmpty()) {
            scene.parts.take(8).joinToString(", ") { "${it.name} (${it.shape.label}, ${it.material.label})" }
        } else {
            "Imported Wavefront .OBJ mesh"
        }
        val msg = buildString {
            append("🧊 I just generated a 3D model in Asklea Text-to-3D Studio!\n")
            append("**Model:** ${scene.name} (${scene.category.label})\n")
            if (scene.description.isNotBlank()) append("**Style:** ${scene.description}\n")
            append("**Stats:** ${scene.parts.size} parts · $triCount triangles\n")
            append("**Key Parts:** $partsSummary\n\n")
            append("Give me 3 creative ideas to improve its geometry, materials, or lighting — plus a short Blender/Unity import tip! 🚀")
        }
        draftTextFlow.value = msg
        activeModeFlow.value = AiMode.GENERAL
        sendCurrentMessage()
    }

    fun generateAiVoiceover(
        script: String,
        style: VoiceStylePreset,
        personality: VoicePersonality,
        language: VoiceLanguage,
        customProfile: CustomVoiceProfile?
    ) {
        val cleaned = script.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _lastAudioExportStatus.value = null
            _voiceStudioState.value = VoiceStudioUiState.Loading("Synthesizing ${style.emoji} ${style.label.lowercase()} voiceover…")
            try {
                val clip = voiceService.synthesizeSpeech(
                    script = cleaned,
                    style = style,
                    personality = personality,
                    language = language,
                    customProfile = customProfile
                )
                _currentVoiceClip.value = clip
                _voiceStudioState.value = VoiceStudioUiState.Success(clip)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini TTS timed out", e)
                _voiceStudioState.value = VoiceStudioUiState.Error(
                    "Voice generation timed out. Try a shorter script or use Device Preview."
                )
            } catch (e: CancellationException) {
                _voiceStudioState.value = VoiceStudioUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed", e)
                _voiceStudioState.value = VoiceStudioUiState.Error(
                    e.localizedMessage ?: "Couldn’t synthesize AI voice. Check connection & try again."
                )
            }
        }
    }

    fun startRecordingVoiceSample(profileName: String) {
        if (_isRecordingSample.value) return
        val cleanName = profileName.trim().ifEmpty { "My Voice" }
        _voiceCloneState.value = VoiceCloneUiState.Idle
        _isRecordingSample.value = true
        _recordingSeconds.value = 0f
        _recordingLevel.value = 0f

        recordingJob = viewModelScope.launch {
            try {
                val sample = voiceSampleRecorder.recordUntilStopped { sec, level ->
                    _recordingSeconds.value = sec
                    _recordingLevel.value = level
                }
                _isRecordingSample.value = false
                _voiceCloneState.value = VoiceCloneUiState.Analyzing("Analyzing vocal timbre, pitch & cadence…")
                val profile = voiceService.analyzeVoiceSample(
                    profileName = cleanName,
                    audioBytes = sample.wavBytes,
                    mimeType = "audio/wav",
                    detectedPitchHz = sample.metrics.estimatedPitchHz,
                    durationSec = sample.metrics.durationSec
                )
                saveCustomVoiceProfile(profile)
                _voiceCloneState.value = VoiceCloneUiState.Created(profile)
                _events.tryEmit("Created voice profile: ${profile.name}")
            } catch (e: TimeoutCancellationException) {
                _isRecordingSample.value = false
                _voiceCloneState.value = VoiceCloneUiState.Error("Voice analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                _isRecordingSample.value = false
                _voiceCloneState.value = VoiceCloneUiState.Idle
                throw e
            } catch (e: Exception) {
                _isRecordingSample.value = false
                Log.e(TAG, "Voice sample capture/analysis failed", e)
                _voiceCloneState.value = VoiceCloneUiState.Error(
                    e.localizedMessage ?: "Couldn’t analyze that voice sample."
                )
            } finally {
                recordingJob = null
            }
        }
    }

    fun stopRecordingVoiceSample() {
        voiceSampleRecorder.stop()
    }

    fun importVoiceSampleUri(uri: Uri, profileName: String) {
        val cleanName = profileName.trim().ifEmpty { "Imported Voice" }
        viewModelScope.launch {
            _voiceCloneState.value = VoiceCloneUiState.Analyzing("Reading & analyzing audio sample…")
            try {
                val (bytes, mimeType) = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val mime = resolver.getType(uri)?.takeIf { it.startsWith("audio/") } ?: "audio/wav"
                    val raw = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read selected audio file.")
                    if (raw.size > 16 * 1024 * 1024) {
                        error("Audio file is too large (max 16 MB). Pick a shorter 3–20 second clip.")
                    }
                    raw to mime
                }
                val metrics = if (AudioWavUtil.isWavBytes(bytes) && bytes.size > 44) {
                    val sampleRate = AudioWavUtil.parseSampleRateFromMime(mimeType)
                    AudioWavUtil.analyzePcm16Mono(bytes.copyOfRange(44, bytes.size), sampleRate)
                } else null
                val profile = voiceService.analyzeVoiceSample(
                    profileName = cleanName,
                    audioBytes = bytes,
                    mimeType = mimeType,
                    detectedPitchHz = metrics?.estimatedPitchHz ?: 0,
                    durationSec = metrics?.durationSec ?: 0f
                )
                saveCustomVoiceProfile(profile)
                _voiceCloneState.value = VoiceCloneUiState.Created(profile)
                _events.tryEmit("Created voice profile: ${profile.name}")
            } catch (e: TimeoutCancellationException) {
                _voiceCloneState.value = VoiceCloneUiState.Error("Voice analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                _voiceCloneState.value = VoiceCloneUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio sample import failed", e)
                _voiceCloneState.value = VoiceCloneUiState.Error(
                    e.localizedMessage ?: "Couldn’t analyze that audio file."
                )
            }
        }
    }

    fun deleteVoiceProfile(profileId: String) {
        val updated = _customVoiceProfiles.value.filterNot { it.id == profileId }
        _customVoiceProfiles.value = updated
        prefs.customVoiceProfilesJson = CustomVoiceProfile.listToJson(updated)
        _events.tryEmit("Voice profile deleted")
    }

    fun exportVoiceClip(clip: GeneratedVoiceClip, shareAfterExport: Boolean = false, onShareUri: ((Uri) -> Unit)? = null) {
        if (_isExportingAudio.value) return
        viewModelScope.launch {
            _isExportingAudio.value = true
            try {
                val res = AudioWavUtil.saveWavToMusicLibrary(
                    context = getApplication(),
                    sourcePath = clip.filePath,
                    displayName = "vela_${clip.styleLabel.replace(Regex("[^a-zA-Z0-9]+"), "_")}"
                )
                if (res.success) {
                    val kb = maxOf(1, res.byteSize / 1024)
                    val msg = "Saved WAV (${kb} KB) → ${res.locationLabel}"
                    _lastAudioExportStatus.value = msg
                    _events.tryEmit("Exported ${res.fileName}")
                    if (shareAfterExport && res.uri != null) {
                        onShareUri?.invoke(res.uri)
                    }
                } else {
                    val err = res.errorMessage ?: "Audio export failed."
                    _lastAudioExportStatus.value = err
                    _events.tryEmit(err)
                }
            } finally {
                _isExportingAudio.value = false
            }
        }
    }

    private fun saveCustomVoiceProfile(profile: CustomVoiceProfile) {
        val updated = listOf(profile) + _customVoiceProfiles.value.filterNot { it.id == profile.id }
        _customVoiceProfiles.value = updated
        prefs.customVoiceProfilesJson = CustomVoiceProfile.listToJson(updated)
    }

    fun prepareAiStudioPrompt(tool: AiStudioToolId) {
        val (mode, template) = when (tool) {
            AiStudioToolId.TEXT_TO_3D -> AiMode.HTML to
                "🧊 Build an interactive 3D model in a single self-contained HTML5 file (with embedded CSS + JavaScript 3D canvas/perspective projection, NO external CDN dependencies so it renders offline inside Asklea!). Include smooth drag-to-orbit rotation, pinch/scroll zoom, shading + wireframe toggle, lighting controls, AND a copyable Wavefront .OBJ mesh export block for: [describe your 3D model — e.g. a futuristic sports car or floating crystal castle]"
            AiStudioToolId.TEXT_TO_VIDEO_AUDIO -> AiMode.GENERAL to
                "🎬 Act as an expert Veo/Sora AI Film Director! Write a production-ready Text-to-Video with Audio prompt package (scene beats, camera movements, lighting, spoken dialogue with timestamps, background score, and SFX cues) for: [describe your video idea & duration]"
            AiStudioToolId.IMAGE_TO_VIDEO -> AiMode.GENERAL to
                "🎞️ Analyze the attached image carefully and direct an Image-to-Video animation prompt! Detail exact subject motion, camera pan/zoom path, parallax depth, lighting shifts, ambient sound design, and pacing over 5–10 seconds."
            AiStudioToolId.LIP_SYNC_AVATARS -> AiMode.GENERAL to
                "🤖 Analyze this portrait/character image and write a synchronized Lip-Sync & AI Avatar production sheet: exact dialogue line timing, facial expression beats, blink/head-tilt cues, voice tone direction, and a ready-to-paste avatar prompt for: [type the script or topic]"
            AiStudioToolId.FULL_SONG_SUNO_UDIO -> AiMode.WRITE to
                "🎵 Act as a hit songwriter & Suno/Udio producer! Create a complete full song package (Song Title, Genre, Mood, BPM, Vocal Style, exact copyable Suno/Udio Style Prompt tags, plus full structured lyrics with [Intro], [Verse 1], [Pre-Chorus], [Chorus], [Verse 2], [Bridge], [Outro]) about: [describe your song theme & vibe]"
            else -> return
        }
        activeModeFlow.value = mode
        if (!isIncognitoFlow.value) {
            prefs.defaultMode = mode
        }
        draftTextFlow.value = template
    }

    fun setModelSpeed(speed: ModelSpeed) {
        prefs.defaultSpeed = speed
        modelSpeedFlow.value = speed
    }

    fun selectMode(mode: AiMode) {
        activeModeFlow.value = mode
        if (!isIncognitoFlow.value) {
            prefs.defaultMode = mode
            val sessionId = activeSessionIdFlow.value ?: return
            viewModelScope.launch {
                dao.updateSessionMode(sessionId, mode.id, System.currentTimeMillis())
            }
        }
    }

    fun toggleIncognito() {
        val next = !isIncognitoFlow.value
        setIncognitoMode(next)
    }

    fun setIncognitoMode(enabled: Boolean) {
        if (isIncognitoFlow.value == enabled) return
        stopGeneration()
        followUpJob?.cancel()
        followUpSuggestionsFlow.value = emptyList()
        clearPendingImage()
        draftTextFlow.value = ""
        incognitoMessagesFlow.value = emptyList()
        geminiRepo.clearIncognitoCache()

        isIncognitoFlow.value = enabled
        if (enabled) {
            activeSessionIdFlow.value = null
            _events.tryEmit("Incognito mode enabled — not saving history")
        } else {
            _events.tryEmit("Incognito chat cleared")
        }
        generationStateFlow.value = GenerationUiState.Idle
    }

    fun startNewChat(mode: AiMode = activeModeFlow.value, keepIncognito: Boolean = isIncognitoFlow.value) {
        stopGeneration()
        followUpJob?.cancel()
        followUpSuggestionsFlow.value = emptyList()
        clearPendingImage()
        draftTextFlow.value = ""
        activeModeFlow.value = mode
        generationStateFlow.value = GenerationUiState.Idle

        if (keepIncognito) {
            isIncognitoFlow.value = true
            incognitoMessagesFlow.value = emptyList()
            geminiRepo.clearIncognitoCache()
            activeSessionIdFlow.value = null
        } else {
            if (isIncognitoFlow.value) {
                incognitoMessagesFlow.value = emptyList()
                geminiRepo.clearIncognitoCache()
            }
            isIncognitoFlow.value = false
            activeSessionIdFlow.value = null
        }
    }

    fun openSession(sessionId: Long) {
        if (!isIncognitoFlow.value && activeSessionIdFlow.value == sessionId) return
        stopGeneration()
        followUpJob?.cancel()
        followUpSuggestionsFlow.value = emptyList()
        clearPendingImage()
        draftTextFlow.value = ""
        generationStateFlow.value = GenerationUiState.Idle

        if (isIncognitoFlow.value) {
            incognitoMessagesFlow.value = emptyList()
            geminiRepo.clearIncognitoCache()
            isIncognitoFlow.value = false
        }

        activeSessionIdFlow.value = sessionId
        viewModelScope.launch {
            val session = dao.getSessionById(sessionId)
            if (session != null) {
                activeModeFlow.value = AiMode.fromId(session.modeId)
            }
        }
    }

    fun attachImage(uri: Uri) {
        val incognito = isIncognitoFlow.value
        viewModelScope.launch {
            isAttachingImageFlow.value = true
            try {
                val previous = pendingImagePathFlow.value
                val savedPath = geminiRepo.saveCompressedAttachment(uri, incognito = incognito)
                pendingImagePathFlow.value = savedPath
                if (previous != null) {
                    geminiRepo.deleteAttachmentFile(previous)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach image", e)
                _events.tryEmit("Couldn’t load that photo. Try another image.")
            } finally {
                isAttachingImageFlow.value = false
            }
        }
    }

    fun clearPendingImage() {
        val current = pendingImagePathFlow.value ?: return
        pendingImagePathFlow.value = null
        geminiRepo.deleteAttachmentFile(current)
    }

    fun applyPromptTemplate(prompt: String, mode: AiMode) {
        activeModeFlow.value = mode
        if (!isIncognitoFlow.value) {
            prefs.defaultMode = mode
        }
        draftTextFlow.value = prompt
    }

    fun sendStarterPrompt(prompt: String, mode: AiMode) {
        if (isGenerating()) return
        activeModeFlow.value = mode
        if (!isIncognitoFlow.value) {
            prefs.defaultMode = mode
        }
        draftTextFlow.value = prompt
        sendCurrentMessage()
    }

    fun sendFollowUpPrompt(prompt: String) {
        if (isGenerating()) return
        draftTextFlow.value = prompt
        sendCurrentMessage()
    }

    fun launchCreateAppOrGame(
        isGame: Boolean,
        projectName: String,
        idea: String,
        languageIds: List<String>,
        playablePreview: Boolean
    ) {
        if (isGenerating()) return
        val cleanedIdea = idea.trim()
        if (cleanedIdea.isEmpty()) return

        val effectiveLangIds = if (languageIds.isNotEmpty()) {
            languageIds.distinct()
        } else if (playablePreview) {
            listOf("html", "css", "javascript")
        } else {
            emptyList()
        }

        if (effectiveLangIds.isNotEmpty()) {
            prefs.selectedLanguageIds = effectiveLangIds
            selectedLanguageIdsFlow.value = effectiveLangIds
        }

        activeModeFlow.value = AiMode.APP_BUILDER
        if (!isIncognitoFlow.value) {
            prefs.defaultMode = AiMode.APP_BUILDER
        }

        val kind = if (isGame) "game" else "app"
        val namedPart = projectName.trim().takeIf { it.isNotEmpty() }?.let { " called \"$it\"" }.orEmpty()
        val langNames = effectiveLangIds.mapNotNull {
            com.example.data.model.SUPPORTED_LANGUAGES_BY_ID[it]?.name
        }
        val stackLine = if (langNames.isNotEmpty()) {
            "Combine these programming languages together: ${langNames.joinToString(", ")}."
        } else {
            "Pick the best combination of programming languages for this $kind."
        }
        val outputLine = if (playablePreview) {
            "Output requirement: Deliver a short 2-3 bullet summary of the features followed by ONE complete, polished, responsive, offline-ready HTML5 app/game inside a single ```html code block (with embedded CSS and JS, zero external CDN dependencies, touch + keyboard controls, restart button, localStorage save where helpful, and a clear <title>${projectName.trim().ifBlank { "App Name" }}</title> tag). Do NOT dump multi-section code explanations — Asklea automatically hides the code behind a direct downloadable App Card with Play, My Apps, Pin Shortcut, .html, PWA .zip, and GitHub APK Build Kit!"
        } else {
            "Output requirement: First deliver a complete, polished, offline-ready single-file HTML5 app/game inside ONE ```html code block (with a clear <title> tag) so the user can launch and download it immediately as an App Card. Then keep any multi-language companion notes concise."
        }

        val craftedPrompt = buildString {
            append("Create a polished, working ").append(kind).append(namedPart).append("!\n\n")
            append("Idea: ").append(cleanedIdea).append("\n\n")
            append(stackLine).append("\n")
            append(outputLine)
        }

        draftTextFlow.value = craftedPrompt
        sendCurrentMessage()
    }

    fun openBuiltApp(app: BuiltAppItem) {
        viewModelScope.launch {
            runCatching { AppPackager.readAppHtml(app.htmlPath) }
                .onSuccess { html -> _runningApp.value = app to html }
                .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Couldn’t open app.") }
        }
    }

    fun openBuiltAppById(appId: Long) {
        if (appId <= 0L) return
        viewModelScope.launch {
            val entity = dao.getBuiltAppById(appId)
            if (entity != null) {
                openBuiltApp(entity.toDomain())
            } else {
                _events.tryEmit("That pinned app was removed from My Apps.")
            }
        }
    }

    fun closeBuiltAppRunner() {
        _runningApp.value = null
    }

    fun openViewCode(title: String, code: String) {
        _viewCodePayload.value = title to code
    }

    fun closeViewCode() {
        _viewCodePayload.value = null
    }

    fun dismissApkKitGuide() {
        _apkKitGuideApp.value = null
    }

    fun exportBuiltApp(app: BuiltAppItem, format: AppExportFormat) {
        if (_isExportingBuiltApp.value) return
        viewModelScope.launch {
            _isExportingBuiltApp.value = true
            try {
                val res = AppPackager.exportAppToDownloads(getApplication(), app, format)
                if (res.success) {
                    _events.tryEmit("Downloaded → ${res.locationLabel}")
                    if (format == AppExportFormat.GITHUB_APK_KIT) {
                        _apkKitGuideApp.value = app
                    }
                } else {
                    _events.tryEmit(res.errorMessage ?: "Download failed.")
                }
            } finally {
                _isExportingBuiltApp.value = false
            }
        }
    }

    fun exportExtractedApp(
        extracted: ExtractedBuiltApp,
        sourceMessageId: Long,
        format: AppExportFormat
    ) {
        viewModelScope.launch {
            val app = ensureBuiltAppSaved(extracted, sourceMessageId) ?: return@launch
            exportBuiltApp(app, format)
        }
    }

    fun pinBuiltAppShortcut(app: BuiltAppItem) {
        val status = AppPackager.pinShortcutToHomeScreen(getApplication(), app)
        _events.tryEmit(status)
    }

    fun pinExtractedAppShortcut(extracted: ExtractedBuiltApp, sourceMessageId: Long) {
        viewModelScope.launch {
            val app = ensureBuiltAppSaved(extracted, sourceMessageId) ?: return@launch
            pinBuiltAppShortcut(app)
        }
    }

    fun openExtractedApp(extracted: ExtractedBuiltApp, sourceMessageId: Long) {
        viewModelScope.launch {
            val app = ensureBuiltAppSaved(extracted, sourceMessageId) ?: return@launch
            _runningApp.value = app to extracted.htmlCode
        }
    }

    fun saveExtractedAppToMyApps(extracted: ExtractedBuiltApp, sourceMessageId: Long) {
        viewModelScope.launch {
            val app = ensureBuiltAppSaved(extracted, sourceMessageId) ?: return@launch
            _events.tryEmit("Saved \"${app.name}\" to My Apps")
        }
    }

    fun renameBuiltApp(appId: Long, newName: String) {
        val cleaned = newName.trim().take(40)
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            dao.renameBuiltApp(appId, cleaned, System.currentTimeMillis())
            _runningApp.value?.let { (cur, html) ->
                if (cur.id == appId) _runningApp.value = cur.copy(name = cleaned) to html
            }
            _events.tryEmit("Renamed to $cleaned")
        }
    }

    fun deleteBuiltApp(app: BuiltAppItem) {
        viewModelScope.launch {
            dao.deleteBuiltApp(app.id)
            AppPackager.deleteAppHtml(app.htmlPath)
            if (_runningApp.value?.first?.id == app.id) _runningApp.value = null
            _events.tryEmit("Deleted ${app.name}")
        }
    }

    private suspend fun ensureBuiltAppSaved(
        extracted: ExtractedBuiltApp,
        sourceMessageId: Long
    ): BuiltAppItem? {
        return runCatching {
            if (sourceMessageId > 0L) {
                dao.getBuiltAppByMessageId(sourceMessageId)?.let { return@runCatching it.toDomain() }
            }
            val (path, bytes) = AppPackager.saveAppHtmlFile(
                context = getApplication(),
                name = extracted.name,
                htmlCode = extracted.htmlCode
            )
            val now = System.currentTimeMillis()
            val entity = BuiltAppEntity(
                name = extracted.name,
                summary = extracted.summary,
                isGame = extracted.isGame,
                languagesSummary = extracted.languagesSummary,
                iconSeed = extracted.iconSeed,
                htmlPath = path,
                byteSize = bytes,
                sourceMessageId = if (sourceMessageId > 0L) sourceMessageId else 0L,
                createdAt = now,
                updatedAt = now
            )
            val id = dao.insertBuiltApp(entity)
            entity.copy(id = id).toDomain()
        }.getOrElse { err ->
            Log.e(TAG, "Failed to save built app", err)
            _events.tryEmit(err.localizedMessage ?: "Couldn’t save app.")
            null
        }
    }

    fun summarizeCurrentChat() {
        if (isGenerating()) return
        val currentMsgs = uiState.value.messages
        if (currentMsgs.isEmpty()) return
        draftTextFlow.value = "Summarize our conversation so far in 4 crisp bullet points with matching emojis, and finish with the best next step! ✨"
        sendCurrentMessage()
    }

    fun sendCurrentMessage() {
        if (isGenerating()) return
        val prompt = draftTextFlow.value.trim()
        val imagePath = pendingImagePathFlow.value
        if (prompt.isEmpty() && imagePath == null) return

        val mode = activeModeFlow.value
        val speed = modelSpeedFlow.value
        val incognito = isIncognitoFlow.value

        draftTextFlow.value = ""
        pendingImagePathFlow.value = null
        followUpJob?.cancel()
        followUpSuggestionsFlow.value = emptyList()

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (incognito) {
                val priorMessages = incognitoMessagesFlow.value
                val userMsg = ChatMessageItem(
                    id = incognitoIdGen.getAndDecrement(),
                    sessionId = -1L,
                    isUser = true,
                    text = prompt,
                    imagePath = imagePath,
                    createdAt = now
                )
                incognitoMessagesFlow.value = priorMessages + userMsg
                launchAssistantResponse(
                    incognito = true,
                    sessionId = -1L,
                    mode = mode,
                    speed = speed,
                    history = priorMessages,
                    promptText = prompt,
                    imagePath = imagePath
                )
            } else {
                val sessionId = activeSessionIdFlow.value ?: run {
                    val title = buildSessionTitle(prompt, imagePath != null)
                    val newId = dao.insertSession(
                        ChatSessionEntity(
                            title = title,
                            modeId = mode.id,
                            previewText = prompt.ifBlank { "Photo analysis" },
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                    activeSessionIdFlow.value = newId
                    newId
                }

                val priorMessages = dao.getMessagesForSession(sessionId).map { it.toDomain() }
                dao.insertMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        isUser = true,
                        text = prompt,
                        imagePath = imagePath,
                        createdAt = now
                    )
                )
                dao.updateSessionPreview(
                    sessionId = sessionId,
                    previewText = prompt.ifBlank { "Photo attached" }.take(120),
                    updatedAt = now
                )

                launchAssistantResponse(
                    incognito = false,
                    sessionId = sessionId,
                    mode = mode,
                    speed = speed,
                    history = priorMessages,
                    promptText = prompt,
                    imagePath = imagePath
                )
            }
        }
    }

    fun editAndResendMessage(messageId: Long, newText: String) {
        val cleaned = newText.trim()
        if (cleaned.isEmpty() || isGenerating()) return

        followUpJob?.cancel()
        followUpSuggestionsFlow.value = emptyList()

        val mode = activeModeFlow.value
        val speed = modelSpeedFlow.value

        viewModelScope.launch {
            if (isIncognitoFlow.value) {
                val current = incognitoMessagesFlow.value
                val idx = current.indexOfFirst { it.id == messageId && it.isUser }
                if (idx == -1) return@launch
                val target = current[idx].copy(text = cleaned)
                val historyBefore = current.take(idx)
                incognitoMessagesFlow.value = historyBefore + target
                launchAssistantResponse(
                    incognito = true,
                    sessionId = -1L,
                    mode = mode,
                    speed = speed,
                    history = historyBefore,
                    promptText = cleaned,
                    imagePath = target.imagePath
                )
            } else {
                val sessionId = activeSessionIdFlow.value ?: return@launch
                val allEntities = dao.getMessagesForSession(sessionId)
                val idx = allEntities.indexOfFirst { it.id == messageId && it.isUser }
                if (idx == -1) return@launch
                val target = allEntities[idx]
                dao.updateMessageText(target.id, cleaned)
                dao.deleteMessagesAfter(sessionId, target.createdAt, target.id)
                dao.updateSessionPreview(sessionId, cleaned.take(120), System.currentTimeMillis())

                val historyBefore = allEntities.take(idx).map { it.toDomain() }
                launchAssistantResponse(
                    incognito = false,
                    sessionId = sessionId,
                    mode = mode,
                    speed = speed,
                    history = historyBefore,
                    promptText = cleaned,
                    imagePath = target.imagePath
                )
            }
        }
    }

    fun regenerateLastResponse() {
        if (isGenerating()) return
        followUpJob?.cancel()
        followUpSuggestionsFlow.value = emptyList()

        viewModelScope.launch {
            if (isIncognitoFlow.value) {
                val allMessages = incognitoMessagesFlow.value
                val lastUserIndex = allMessages.indexOfLast { it.isUser }
                if (lastUserIndex == -1) return@launch
                val lastUserMsg = allMessages[lastUserIndex]
                val historyBefore = allMessages.take(lastUserIndex)
                incognitoMessagesFlow.value = allMessages.take(lastUserIndex + 1)
                launchAssistantResponse(
                    incognito = true,
                    sessionId = -1L,
                    mode = activeModeFlow.value,
                    speed = modelSpeedFlow.value,
                    history = historyBefore,
                    promptText = lastUserMsg.text,
                    imagePath = lastUserMsg.imagePath
                )
            } else {
                val sessionId = activeSessionIdFlow.value ?: return@launch
                val allMessages = dao.getMessagesForSession(sessionId).map { it.toDomain() }
                val lastUserIndex = allMessages.indexOfLast { it.isUser }
                if (lastUserIndex == -1) return@launch

                val lastUserMsg = allMessages[lastUserIndex]
                allMessages.drop(lastUserIndex + 1).forEach { dao.deleteMessage(it.id) }

                val historyBefore = allMessages.take(lastUserIndex)
                launchAssistantResponse(
                    incognito = false,
                    sessionId = sessionId,
                    mode = activeModeFlow.value,
                    speed = modelSpeedFlow.value,
                    history = historyBefore,
                    promptText = lastUserMsg.text,
                    imagePath = lastUserMsg.imagePath
                )
            }
        }
    }

    private suspend fun launchAssistantResponse(
        incognito: Boolean,
        sessionId: Long,
        mode: AiMode,
        speed: ModelSpeed,
        history: List<ChatMessageItem>,
        promptText: String,
        imagePath: String?
    ) {
        val assistantCreatedAt = System.currentTimeMillis()
        val assistantId = if (incognito) {
            val tempId = incognitoIdGen.getAndDecrement()
            incognitoMessagesFlow.value = incognitoMessagesFlow.value + ChatMessageItem(
                id = tempId,
                sessionId = -1L,
                isUser = false,
                text = "",
                isError = false,
                modelLabel = speed.label,
                createdAt = assistantCreatedAt
            )
            tempId
        } else {
            dao.insertMessage(
                ChatMessageEntity(
                    sessionId = sessionId,
                    isUser = false,
                    text = "",
                    isError = false,
                    modelLabel = speed.label,
                    createdAt = assistantCreatedAt
                )
            )
        }

        suspend fun updateAssistantMessage(text: String, isError: Boolean, label: String?) {
            if (incognito) {
                incognitoMessagesFlow.value = incognitoMessagesFlow.value.map { msg ->
                    if (msg.id == assistantId) msg.copy(text = text, isError = isError, modelLabel = label)
                    else msg
                }
            } else {
                dao.updateMessage(
                    messageId = assistantId,
                    text = text,
                    isError = isError,
                    modelLabel = label
                )
            }
        }

        activeGenerationJob = viewModelScope.launch {
            val activeLangs = selectedLanguageIdsFlow.value
            val looksLikeBuild = isAppBuildRequest(promptText, mode)
            _streamingBuildActive.value = looksLikeBuild
            generationStateFlow.value = GenerationUiState.Loading(
                if (looksLikeBuild) "Building your app…" else "Thinking…"
            )
            var latestStreamText = ""
            try {
                val result = geminiRepo.streamReply(
                    mode = mode,
                    speed = speed,
                    selectedLanguageIds = activeLangs,
                    history = history,
                    promptText = promptText,
                    imagePath = imagePath,
                    onStatus = { status ->
                        if (latestStreamText.isEmpty()) {
                            generationStateFlow.value = GenerationUiState.Loading(status)
                        }
                    },
                    onChunk = { accumulated, label ->
                        latestStreamText = accumulated
                        generationStateFlow.value = GenerationUiState.Streaming(assistantId, accumulated)
                        updateAssistantMessage(accumulated, isError = false, label = label)
                    }
                )

                val finalText = result.text.trim()
                if (finalText.isNotEmpty()) {
                    updateAssistantMessage(finalText, isError = false, label = result.modelLabel)
                    if (!incognito) {
                        dao.updateSessionPreview(
                            sessionId = sessionId,
                            previewText = finalText.replace('\n', ' ').take(120),
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                    generationStateFlow.value = GenerationUiState.Idle
                    val extractedApp = extractBuildableAppInfo(
                        markdown = finalText,
                        fallbackTitle = promptText,
                        selectedLanguageIds = activeLangs
                    )
                    if (extractedApp != null) {
                        val savedApp = ensureBuiltAppSaved(
                            extracted = extractedApp,
                            sourceMessageId = if (incognito) 0L else assistantId
                        )
                        if (savedApp != null) {
                            _events.tryEmit("Built & saved \"${savedApp.name}\" to My Apps!")
                            if (autoPreviewEnabledFlow.value && looksLikeBuild) {
                                _runningApp.value = savedApp to extractedApp.htmlCode
                            }
                        }
                    } else if (autoPreviewEnabledFlow.value &&
                        (mode == AiMode.HTML || mode == AiMode.APP_BUILDER)
                    ) {
                        extractAutoPreviewHtml(finalText)?.let { html ->
                            activeHtmlPreviewFlow.value = html
                        }
                    }
                    fetchFollowUps(mode, promptText, finalText, activeLangs)
                } else {
                    val emptyMsg = "Asklea returned an empty response. Please try again."
                    updateAssistantMessage(emptyMsg, isError = true, label = result.modelLabel)
                    generationStateFlow.value = GenerationUiState.Error(emptyMsg)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Generation timed out", e)
                val msg = "The request timed out. Please try again."
                updateAssistantMessage(msg, isError = true, label = null)
                generationStateFlow.value = GenerationUiState.Error(msg)
            } catch (e: CancellationException) {
                if (latestStreamText.isBlank()) {
                    if (incognito) {
                        incognitoMessagesFlow.value = incognitoMessagesFlow.value.filterNot { it.id == assistantId }
                    } else {
                        dao.deleteMessage(assistantId)
                    }
                }
                generationStateFlow.value = GenerationUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini generation failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Something went wrong reaching Gemini."
                updateAssistantMessage(msg, isError = true, label = null)
                generationStateFlow.value = GenerationUiState.Error(msg)
            } finally {
                _streamingBuildActive.value = false
                activeGenerationJob = null
            }
        }
    }

    private fun fetchFollowUps(
        mode: AiMode,
        userPrompt: String,
        assistantReply: String,
        selectedLanguageIds: List<String>
    ) {
        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            val suggestions = geminiRepo.generateFollowUpSuggestions(
                mode = mode,
                lastUserPrompt = userPrompt,
                lastAssistantReply = assistantReply,
                selectedLanguageIds = selectedLanguageIds
            )
            if (suggestions.isNotEmpty() && !isGenerating()) {
                followUpSuggestionsFlow.value = suggestions
            }
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        generationStateFlow.value = GenerationUiState.Idle
    }

    fun togglePinSession(sessionId: Long, currentlyPinned: Boolean) {
        viewModelScope.launch {
            dao.updateSessionPinned(sessionId, !currentlyPinned)
        }
    }

    fun renameSession(sessionId: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            dao.updateSessionTitle(sessionId, cleaned.take(64), System.currentTimeMillis())
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (!isIncognitoFlow.value && activeSessionIdFlow.value == sessionId) {
                stopGeneration()
                activeSessionIdFlow.value = null
                followUpSuggestionsFlow.value = emptyList()
            }
            val paths = dao.getImagePathsForSession(sessionId)
            dao.deleteSession(sessionId)
            paths.forEach { geminiRepo.deleteAttachmentFile(it) }
        }
    }

    fun clearAllSessions() {
        viewModelScope.launch {
            stopGeneration()
            clearPendingImage()
            followUpJob?.cancel()
            followUpSuggestionsFlow.value = emptyList()
            val allPaths = dao.getAllImagePaths()
            dao.deleteAllSessions()
            allPaths.forEach { geminiRepo.deleteAttachmentFile(it) }
            geminiRepo.clearIncognitoCache()
            incognitoMessagesFlow.value = emptyList()
            activeSessionIdFlow.value = null
            draftTextFlow.value = ""
            generationStateFlow.value = GenerationUiState.Idle
        }
    }

    fun saveCustomPrompt(title: String, prompt: String, mode: AiMode) {
        val cleanTitle = title.trim()
        val cleanPrompt = prompt.trim()
        if (cleanTitle.isEmpty() || cleanPrompt.isEmpty()) return
        viewModelScope.launch {
            dao.insertSavedPrompt(
                SavedPromptEntity(
                    title = cleanTitle.take(48),
                    prompt = cleanPrompt,
                    modeId = mode.id,
                    createdAt = System.currentTimeMillis()
                )
            )
            _events.tryEmit("Prompt saved to library")
        }
    }

    fun deleteCustomPrompt(promptId: Long) {
        viewModelScope.launch {
            dao.deleteSavedPrompt(promptId)
        }
    }

    fun buildShareTranscript(): String {
        val state = uiState.value
        val activeTitle = state.sessions.firstOrNull { it.id == state.activeSessionId }?.title
            ?: if (state.isIncognito) "Asklea Incognito Chat" else "Asklea Chat"
        return buildString {
            append("# ").append(activeTitle).append("\n\n")
            state.messages.filter { !it.isError && it.text.isNotBlank() }.forEach { msg ->
                val speaker = if (msg.isUser) "You" else "Asklea (${state.activeMode.label})"
                append("### ").append(speaker).append("\n")
                append(msg.text).append("\n\n")
            }
        }.trim()
    }

    fun computeStats(): ConversationStats {
        val msgs = uiState.value.messages.filter { !it.isError }
        val userCount = msgs.count { it.isUser }
        val assistantCount = msgs.count { !it.isUser }
        val totalWords = msgs.sumOf { msg ->
            msg.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        }
        val codeBlocks = msgs.sumOf { msg -> CODE_FENCE_REGEX.findAll(msg.text).count() }
        return ConversationStats(
            totalMessages = msgs.size,
            userMessages = userCount,
            assistantMessages = assistantCount,
            totalWords = totalWords,
            codeBlockCount = codeBlocks
        )
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        recordingJob?.cancel()
        voiceSampleRecorder.release()
        geminiRepo.clearIncognitoCache()
    }

    private fun isGenerating(): Boolean {
        val state = generationStateFlow.value
        return state is GenerationUiState.Loading || state is GenerationUiState.Streaming
    }

    private fun buildSessionTitle(prompt: String, hasImage: Boolean): String {
        val cleaned = prompt.replace('\n', ' ').trim()
        if (cleaned.isEmpty()) return if (hasImage) "Photo analysis" else "New chat"
        return if (cleaned.length <= 42) cleaned else cleaned.take(40).trimEnd() + "…"
    }

    private fun ChatSessionEntity.toDomain() = ChatSessionItem(
        id = id,
        title = title,
        mode = AiMode.fromId(modeId),
        isPinned = isPinned,
        updatedAt = updatedAt,
        previewText = previewText
    )

    private fun ChatMessageEntity.toDomain() = ChatMessageItem(
        id = id,
        sessionId = sessionId,
        isUser = isUser,
        text = text,
        imagePath = imagePath,
        isError = isError,
        modelLabel = modelLabel,
        createdAt = createdAt
    )

    private fun BuiltAppEntity.toDomain() = BuiltAppItem(
        id = id,
        name = name,
        summary = summary,
        isGame = isGame,
        languagesSummary = languagesSummary,
        iconSeed = iconSeed,
        htmlPath = htmlPath,
        byteSize = byteSize,
        sourceMessageId = sourceMessageId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private data class PrimarySlice(
        val sessionId: Long?,
        val isIncognito: Boolean,
        val mode: AiMode,
        val speed: ModelSpeed,
        val theme: ThemePreference
    )

    private data class SecondarySlice(
        val draft: String,
        val imagePath: String?,
        val attaching: Boolean,
        val query: String,
        val filter: HistoryFilter
    )

    private fun extractAutoPreviewHtml(markdown: String): String? {
        buildCombinedWebPreviewIfMultiBlock(markdown)?.let { return it }
        val singleHtmlRegex = Regex("```html?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val match = singleHtmlRegex.find(markdown) ?: return null
        val body = match.groupValues[1].trim()
        return if (body.contains("<!doctype html", ignoreCase = true) ||
            body.contains("<html", ignoreCase = true)
        ) body else null
    }

    private data class LayoutSlice(
        val layoutPreference: LayoutPreference,
        val isDesktopSidebarOpen: Boolean,
        val activeHtmlPreview: String?,
        val selectedLanguageIds: List<String>,
        val autoPreviewEnabled: Boolean
    )

    private data class TertiarySlice(
        val genState: GenerationUiState,
        val followUps: List<String>,
        val prompts: List<SavedPromptItem>,
        val layout: LayoutSlice
    )
}
