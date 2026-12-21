package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AiMode
import com.example.data.model.AiStudioToolId
import com.example.data.model.AppExportFormat
import com.example.data.model.ChatMessageItem
import com.example.data.model.ComputerActionPlan
import com.example.data.model.ComputerActionStep
import com.example.data.model.ComputerStepStatus
import com.example.data.model.ConversationStats
import com.example.data.model.ExtractedBuiltApp
import com.example.data.model.GenerationUiState
import com.example.data.model.LayoutPreference
import com.example.data.model.ModelSpeed
import com.example.data.model.PromptStarter
import com.example.data.saveImageFileToGallery
import com.example.ui.components.AiToolsHubSheet
import com.example.ui.components.ApkKitGuideDialog
import com.example.ui.components.ComposerBar
import com.example.ui.components.ComputerUseSheet
import com.example.ui.components.CreateAppGameSheet
import com.example.ui.components.DesktopMiniRail
import com.example.ui.components.EmotionalVoiceSheet
import com.example.ui.components.FullScreenAppRunnerDialog
import com.example.ui.components.HistoryPanel
import com.example.ui.components.HtmlPreviewSheet
import com.example.ui.components.HtmlPreviewSplitPane
import com.example.ui.components.LanguagesSheet
import com.example.ui.components.MessageRow
import com.example.ui.components.ModesBottomSheet
import com.example.ui.components.MyAppsSheet
import com.example.ui.components.PromptLibrarySheet
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.SurgicalImageEditSheet
import com.example.ui.components.TextTo3dSheet
import com.example.ui.components.ViewCodeSheet
import com.example.ui.components.WelcomeCanvas
import com.example.ui.theme.VelaTheme
import com.example.ui.viewmodel.ChatUiState
import com.example.ui.viewmodel.ChatViewModel
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VelaApp(
    viewModel: ChatViewModel,
    launchAppId: Long? = null,
    onConsumeLaunchAppId: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val builtApps by viewModel.builtApps.collectAsStateWithLifecycle()
    val runningApp by viewModel.runningApp.collectAsStateWithLifecycle()
    val apkKitGuideApp by viewModel.apkKitGuideApp.collectAsStateWithLifecycle()
    val viewCodePayload by viewModel.viewCodePayload.collectAsStateWithLifecycle()
    val streamingBuildActive by viewModel.streamingBuildActive.collectAsStateWithLifecycle()
    val surgicalEditSourcePath by viewModel.surgicalEditSourcePath.collectAsStateWithLifecycle()
    val surgicalEditState by viewModel.surgicalEditState.collectAsStateWithLifecycle()
    val computerUseScreenshotPath by viewModel.computerUseScreenshotPath.collectAsStateWithLifecycle()
    val computerUseState by viewModel.computerUseState.collectAsStateWithLifecycle()
    val workspaceEntries by viewModel.workspaceEntries.collectAsStateWithLifecycle()
    val computerStepStatuses by viewModel.computerStepStatuses.collectAsStateWithLifecycle()
    val lastArtifactEntry by viewModel.lastArtifactEntry.collectAsStateWithLifecycle()
    val textTo3dState by viewModel.textTo3dState.collectAsStateWithLifecycle()
    val currentScene3d by viewModel.currentScene3d.collectAsStateWithLifecycle()
    val isExporting3d by viewModel.isExporting3d.collectAsStateWithLifecycle()
    val last3dExportStatus by viewModel.last3dExportStatus.collectAsStateWithLifecycle()
    val voiceStudioState by viewModel.voiceStudioState.collectAsStateWithLifecycle()
    val voiceCloneState by viewModel.voiceCloneState.collectAsStateWithLifecycle()
    val currentVoiceClip by viewModel.currentVoiceClip.collectAsStateWithLifecycle()
    val customVoiceProfiles by viewModel.customVoiceProfiles.collectAsStateWithLifecycle()
    val isRecordingSample by viewModel.isRecordingSample.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
    val recordingLevel by viewModel.recordingLevel.collectAsStateWithLifecycle()
    val isExportingAudio by viewModel.isExportingAudio.collectAsStateWithLifecycle()
    val lastAudioExportStatus by viewModel.lastAudioExportStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var showModesSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPromptLibrary by remember { mutableStateOf(false) }
    var showLanguagesSheet by remember { mutableStateOf(false) }
    var showCreateStudioSheet by remember { mutableStateOf(false) }
    var showMyAppsSheet by remember { mutableStateOf(false) }
    var showAiStudioHub by remember { mutableStateOf(false) }
    var showTextTo3dSheet by remember { mutableStateOf(false) }
    var showSurgicalEditSheet by remember { mutableStateOf(false) }
    var showComputerUseSheet by remember { mutableStateOf(false) }
    var showVoiceStudioSheet by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageItem?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var statsDialog by remember { mutableStateOf<ConversationStats?>(null) }

    LaunchedEffect(launchAppId) {
        if (launchAppId != null && launchAppId > 0L) {
            viewModel.openBuiltAppById(launchAppId)
            onConsumeLaunchAppId()
        }
    }

    // Sync Activity orientation when the user toggles Auto / Mobile / PC View manually.
    LaunchedEffect(state.layoutPreference, activity) {
        val targetOrientation = when (state.layoutPreference) {
            LayoutPreference.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            LayoutPreference.MOBILE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            LayoutPreference.DESKTOP -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        if (activity != null && activity.requestedOrientation != targetOrientation) {
            activity.requestedOrientation = targetOrientation
        }
    }

    // Text-to-Speech engine for Read Aloud & Emotional Voice Studio (main-thread-safe callbacks)
    var speakingMessageId by remember { mutableStateOf<Long?>(null) }
    var isVoiceStudioSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engineRef: TextToSpeech? = null
        engineRef = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineRef?.language = Locale.getDefault()
                mainHandler.post { ttsReady = true }
            }
        }
        engineRef.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    speakingMessageId = null
                    isVoiceStudioSpeaking = false
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    speakingMessageId = null
                    isVoiceStudioSpeaking = false
                }
            }
        })
        engineRef
    }
    DisposableEffect(tts) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            tts.stop()
            tts.shutdown()
        }
    }

    // MediaPlayer for Gemini AI TTS generated WAV clips (with real speed/pitch & waveform progress)
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isClipPlaying by remember { mutableStateOf(false) }
    var clipProgress by remember { mutableStateOf(0f) }
    val stopVoicePlayer: () -> Unit = {
        runCatching { activePlayer?.stop() }
        runCatching { activePlayer?.release() }
        activePlayer = null
        isClipPlaying = false
        clipProgress = 0f
    }
    LaunchedEffect(isClipPlaying, activePlayer) {
        while (isClipPlaying && activePlayer != null) {
            val mp = activePlayer
            if (mp != null) {
                runCatching {
                    val dur = mp.duration.coerceAtLeast(1)
                    clipProgress = (mp.currentPosition.toFloat() / dur).coerceIn(0f, 1f)
                }
            }
            kotlinx.coroutines.delay(90L)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            stopVoicePlayer()
        }
    }

    val voiceAvailable = remember(context) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImage(uri)
        }
    }

    val surgicalEditPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setSurgicalEditSourceUri(uri)
        }
    }

    val computerScreenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setComputerUseScreenshotUri(uri)
        }
    }

    val objImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importObjUri(uri)
        }
    }

    var pendingVoiceProfileName by remember { mutableStateOf("My Voice") }
    val audioImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importVoiceSampleUri(uri, pendingVoiceProfileName)
        }
    }

    val micDeniedLabel = stringResource(R.string.snackbar_mic_denied)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startRecordingVoiceSample(pendingVoiceProfileName)
        } else {
            viewModel.notifyMessage(micDeniedLabel)
        }
    }

    val onStartConsentedRecording: (String) -> Unit = { profileName ->
        pendingVoiceProfileName = profileName
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startRecordingVoiceSample(profileName)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val cameraDeniedLabel = stringResource(R.string.snackbar_camera_denied)
    val cameraUnavailableLabel = stringResource(R.string.snackbar_camera_unavailable)
    val imageSavedLabel = stringResource(R.string.snackbar_image_saved)
    val imageSaveFailedLabel = stringResource(R.string.snackbar_image_save_failed)

    var captureForComputerUse by remember { mutableStateOf(false) }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            if (captureForComputerUse) {
                viewModel.setComputerUseScreenshotBitmap(bitmap)
            } else {
                viewModel.attachCameraBitmap(bitmap)
            }
        }
        captureForComputerUse = false
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching { cameraPreviewLauncher.launch(null) }.onFailure {
                captureForComputerUse = false
                viewModel.notifyMessage(cameraUnavailableLabel)
            }
        } else {
            captureForComputerUse = false
            viewModel.notifyMessage(cameraDeniedLabel)
        }
    }

    val onLaunchCameraVision: () -> Unit = {
        captureForComputerUse = false
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            runCatching { cameraPreviewLauncher.launch(null) }.onFailure {
                viewModel.notifyMessage(cameraUnavailableLabel)
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val onCaptureComputerScreenPhoto: () -> Unit = {
        captureForComputerUse = true
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            runCatching { cameraPreviewLauncher.launch(null) }.onFailure {
                captureForComputerUse = false
                viewModel.notifyMessage(cameraUnavailableLabel)
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.appendDictatedText(spoken)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val copyCopiedLabel = stringResource(R.string.snackbar_copied)
    val codeCopiedLabel = stringResource(R.string.snackbar_code_copied)
    val voiceUnavailableLabel = stringResource(R.string.snackbar_voice_unavailable)
    val ttsUnavailableLabel = stringResource(R.string.snackbar_tts_unavailable)

    val onCopyToClipboard: (String, String) -> Unit = { text, toast ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Asklea", text))
        scope.launch { snackbarHostState.showSnackbar(toast) }
    }

    val onSharePlainText: (String) -> Unit = { text ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Share via"))
        }
    }

    val onToggleSpeak: (ChatMessageItem) -> Unit = { message ->
        if (speakingMessageId == message.id) {
            tts.stop()
            speakingMessageId = null
        } else if (ttsReady) {
            tts.stop()
            val cleaned = message.text
                .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
                .replace(Regex("[*#>`_]"), "")
                .trim()
            if (cleaned.isNotEmpty()) {
                isVoiceStudioSpeaking = false
                tts.language = Locale.getDefault()
                tts.setPitch(1.0f)
                tts.setSpeechRate(1.0f)
                speakingMessageId = message.id
                tts.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "msg_${message.id}")
            }
        } else {
            scope.launch { snackbarHostState.showSnackbar(ttsUnavailableLabel) }
        }
    }

    VelaTheme(themePreference = state.themePreference) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = maxWidth
            val isDesktop = when (state.layoutPreference) {
                LayoutPreference.DESKTOP -> true
                LayoutPreference.MOBILE -> false
                LayoutPreference.AUTO -> availableWidth >= 600.dp
            }
            val htmlPreviewCode = state.activeHtmlPreview
            val hasWideSplitRoom = availableWidth >= 960.dp
            val showExpandedSidebar = isDesktop && state.isDesktopSidebarOpen &&
                (htmlPreviewCode == null || hasWideSplitRoom)
            val sidebarWidthDp = if (availableWidth >= 1000.dp) 292 else 256
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            if (!isDesktop && drawerState.isOpen) {
                BackHandler {
                    scope.launch { drawerState.close() }
                }
            }
            if (isDesktop && htmlPreviewCode != null) {
                BackHandler {
                    viewModel.closeHtmlPreview()
                }
            }

            val mainWorkspace: @Composable (Modifier) -> Unit = { workspaceModifier ->
                ChatWorkspace(
                    state = state,
                    isDesktop = isDesktop,
                    showMenuButton = !isDesktop,
                    voiceAvailable = voiceAvailable,
                    speakingMessageId = speakingMessageId,
                    snackbarHostState = snackbarHostState,
                    onOpenMenu = { scope.launch { drawerState.open() } },
                    onOpenModes = { showModesSheet = true },
                    onCycleLayout = { viewModel.cycleLayoutPreference() },
                    onToggleIncognito = {
                        tts.stop()
                        speakingMessageId = null
                        viewModel.toggleIncognito()
                    },
                    onOpenSettings = { showSettingsSheet = true },
                    onOpenPromptLibrary = { showPromptLibrary = true },
                    onOpenLanguages = { showLanguagesSheet = true },
                    onOpenCreateStudio = { showCreateStudioSheet = true },
                    onOpenMyApps = { showMyAppsSheet = true },
                    streamingBuildActive = streamingBuildActive,
                    onOpenAiStudio = { showAiStudioHub = true },
                    onOpenTextTo3d = { showTextTo3dSheet = true },
                    onOpenVoiceStudio = { showVoiceStudioSheet = true },
                    onOpenComputerUse = {
                        viewModel.refreshWorkspace()
                        showComputerUseSheet = true
                    },
                    onRemoveLanguage = { viewModel.toggleLanguage(it) },
                    onNewChat = {
                        tts.stop()
                        speakingMessageId = null
                        isVoiceStudioSpeaking = false
                        viewModel.startNewChat()
                    },
                    onRenameActiveChat = {
                        val currentTitle = state.sessions
                            .firstOrNull { it.id == state.activeSessionId }?.title.orEmpty()
                        renameDraft = currentTitle
                        showRenameDialog = true
                    },
                    onShareTranscript = {
                        val transcript = viewModel.buildShareTranscript()
                        if (transcript.isNotBlank()) onSharePlainText(transcript)
                    },
                    onSummarizeChat = { viewModel.summarizeCurrentChat() },
                    onShowStats = { statsDialog = viewModel.computeStats() },
                    onSelectMode = { viewModel.selectMode(it) },
                    onSelectStarter = { viewModel.sendStarterPrompt(it.prompt, it.mode) },
                    onSendFollowUp = { viewModel.sendFollowUpPrompt(it) },
                    onDraftChange = { viewModel.updateDraft(it) },
                    onPickImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onCameraVision = onLaunchCameraVision,
                    onRemoveImage = { viewModel.clearPendingImage() },
                    onVoiceInput = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Asklea")
                        }
                        runCatching { voiceLauncher.launch(intent) }.onFailure {
                            viewModel.notifyMessage(voiceUnavailableLabel)
                        }
                    },
                    onCycleSpeed = {
                        val entries = ModelSpeed.entries
                        val next = entries[(entries.indexOf(state.modelSpeed) + 1) % entries.size]
                        viewModel.setModelSpeed(next)
                    },
                    onSend = { viewModel.sendCurrentMessage() },
                    onStop = { viewModel.stopGeneration() },
                    onCopyText = { onCopyToClipboard(it, copyCopiedLabel) },
                    onCopyCode = { onCopyToClipboard(it, codeCopiedLabel) },
                    onPreviewHtml = { viewModel.openHtmlPreview(it) },
                    onOpenBuiltApp = { extracted, msgId -> viewModel.openExtractedApp(extracted, msgId) },
                    onPinBuiltApp = { extracted, msgId -> viewModel.pinExtractedAppShortcut(extracted, msgId) },
                    onDownloadBuiltApp = { extracted, msgId, fmt -> viewModel.exportExtractedApp(extracted, msgId, fmt) },
                    onViewAppCode = { title, code -> viewModel.openViewCode(title, code) },
                    onShareMessage = onSharePlainText,
                    onToggleSpeak = onToggleSpeak,
                    onEditUserMessage = { msg ->
                        editingMessage = msg
                        editDraft = msg.text
                    },
                    onRegenerate = { viewModel.regenerateLastResponse() },
                    modifier = workspaceModifier
                )
            }

            if (isDesktop) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    // Collapsible left history sidebar / mini icon rail
                    AnimatedContent(
                        targetState = showExpandedSidebar,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "desktop_sidebar_transition"
                    ) { expanded ->
                        if (expanded) {
                            HistoryPanel(
                                sessions = state.sessions,
                                activeSessionId = state.activeSessionId,
                                isIncognito = state.isIncognito,
                                searchQuery = state.searchQuery,
                                activeFilter = state.historyFilter,
                                showCloseButton = false,
                                showCollapseButton = true,
                                panelWidthDp = sidebarWidthDp,
                                onSearchChange = { viewModel.updateSearchQuery(it) },
                                onSelectFilter = { viewModel.setHistoryFilter(it) },
                                onNewChat = { viewModel.startNewChat(keepIncognito = false) },
                                onStartIncognito = { viewModel.setIncognitoMode(true) },
                                onOpenCreateStudio = { showCreateStudioSheet = true },
                                onOpenMyApps = { showMyAppsSheet = true },
                                builtAppCount = builtApps.size,
                                onOpenAiStudio = { showAiStudioHub = true },
                                onOpenPromptLibrary = { showPromptLibrary = true },
                                onOpenSession = { viewModel.openSession(it) },
                                onTogglePin = { id, pinned -> viewModel.togglePinSession(id, pinned) },
                                onRenameSession = { id, title -> viewModel.renameSession(id, title) },
                                onDeleteSession = { viewModel.deleteSession(it) },
                                onOpenSettings = { showSettingsSheet = true },
                                onCloseDrawer = {},
                                onCollapseSidebar = { viewModel.setDesktopSidebarOpen(false) }
                            )
                        } else {
                            DesktopMiniRail(
                                isIncognito = state.isIncognito,
                                onExpandSidebar = {
                                    if (htmlPreviewCode != null && !hasWideSplitRoom) {
                                        viewModel.closeHtmlPreview()
                                    }
                                    viewModel.setDesktopSidebarOpen(true)
                                },
                                onNewChat = { viewModel.startNewChat(keepIncognito = false) },
                                onStartIncognito = { viewModel.setIncognitoMode(true) },
                                onOpenCreateStudio = { showCreateStudioSheet = true },
                                onOpenMyApps = { showMyAppsSheet = true },
                                onOpenAiStudio = { showAiStudioHub = true },
                                onOpenPromptLibrary = { showPromptLibrary = true },
                                onOpenSettings = { showSettingsSheet = true }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )

                    // Center chat workspace
                    mainWorkspace(Modifier.weight(1f).fillMaxHeight())

                    // Side-by-side Live HTML Preview Split Pane (Canvas)
                    AnimatedVisibility(
                        visible = htmlPreviewCode != null,
                        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End)
                    ) {
                        if (htmlPreviewCode != null) {
                            Row(modifier = Modifier.fillMaxHeight()) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                                HtmlPreviewSplitPane(
                                    htmlCode = htmlPreviewCode,
                                    onCopyHtml = { onCopyToClipboard(it, codeCopiedLabel) },
                                    onDismiss = { viewModel.closeHtmlPreview() },
                                    modifier = Modifier.width(
                                        (if (availableWidth >= 1040.dp) availableWidth * 0.42f else availableWidth * 0.44f)
                                            .coerceAtLeast(300.dp)
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        HistoryPanel(
                            sessions = state.sessions,
                            activeSessionId = state.activeSessionId,
                            isIncognito = state.isIncognito,
                            searchQuery = state.searchQuery,
                            activeFilter = state.historyFilter,
                            showCloseButton = true,
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onSelectFilter = { viewModel.setHistoryFilter(it) },
                            onNewChat = {
                                viewModel.startNewChat(keepIncognito = false)
                                scope.launch { drawerState.close() }
                            },
                            onStartIncognito = {
                                viewModel.setIncognitoMode(true)
                                scope.launch { drawerState.close() }
                            },
                            onOpenCreateStudio = {
                                scope.launch { drawerState.close() }
                                showCreateStudioSheet = true
                            },
                            onOpenMyApps = {
                                scope.launch { drawerState.close() }
                                showMyAppsSheet = true
                            },
                            builtAppCount = builtApps.size,
                            onOpenAiStudio = {
                                scope.launch { drawerState.close() }
                                showAiStudioHub = true
                            },
                            onOpenPromptLibrary = {
                                scope.launch { drawerState.close() }
                                showPromptLibrary = true
                            },
                            onOpenSession = { id ->
                                viewModel.openSession(id)
                                scope.launch { drawerState.close() }
                            },
                            onTogglePin = { id, pinned -> viewModel.togglePinSession(id, pinned) },
                            onRenameSession = { id, title -> viewModel.renameSession(id, title) },
                            onDeleteSession = { viewModel.deleteSession(it) },
                            onOpenSettings = {
                                scope.launch { drawerState.close() }
                                showSettingsSheet = true
                            },
                            onCloseDrawer = { scope.launch { drawerState.close() } }
                        )
                    },
                    content = { mainWorkspace(Modifier.fillMaxSize()) }
                )

                // Mobile view keeps modal bottom sheet for HTML Live Preview
                htmlPreviewCode?.let { html ->
                    HtmlPreviewSheet(
                        htmlCode = html,
                        onCopyHtml = { onCopyToClipboard(it, codeCopiedLabel) },
                        onDismiss = { viewModel.closeHtmlPreview() }
                    )
                }
            }
        }

        if (showModesSheet) {
            ModesBottomSheet(
                activeMode = state.activeMode,
                onSelectMode = { viewModel.selectMode(it) },
                onDismiss = { showModesSheet = false }
            )
        }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                themePreference = state.themePreference,
                layoutPreference = state.layoutPreference,
                modelSpeed = state.modelSpeed,
                onSelectTheme = { viewModel.setThemePreference(it) },
                onSelectLayout = { viewModel.setLayoutPreference(it, announce = false) },
                onSelectSpeed = { viewModel.setModelSpeed(it) },
                onClearAllChats = { viewModel.clearAllSessions() },
                onDismiss = { showSettingsSheet = false }
            )
        }

        if (showPromptLibrary) {
            PromptLibrarySheet(
                savedPrompts = state.savedPrompts,
                initialMode = state.activeMode,
                onUsePrompt = { template ->
                    viewModel.applyPromptTemplate(template.prompt, template.mode)
                },
                onSavePrompt = { title, body, mode ->
                    viewModel.saveCustomPrompt(title, body, mode)
                },
                onDeletePrompt = { viewModel.deleteCustomPrompt(it) },
                onDismiss = { showPromptLibrary = false }
            )
        }

        if (showCreateStudioSheet) {
            CreateAppGameSheet(
                selectedLanguageIds = state.selectedLanguageIds,
                onToggleLanguage = { viewModel.toggleLanguage(it) },
                onSelectCombo = { viewModel.setSelectedLanguages(it) },
                onOpenAllLanguages = { showLanguagesSheet = true },
                onBuild = { isGame, projectName, idea, langIds, playablePreview ->
                    viewModel.launchCreateAppOrGame(
                        isGame = isGame,
                        projectName = projectName,
                        idea = idea,
                        languageIds = langIds,
                        playablePreview = playablePreview
                    )
                },
                onDismiss = { showCreateStudioSheet = false }
            )
        }

        if (showAiStudioHub) {
            AiToolsHubSheet(
                autoPreviewEnabled = state.autoPreviewEnabled,
                onToggleAutoPreview = { viewModel.setAutoPreviewEnabled(it) },
                onSelectTool = { tool ->
                    showAiStudioHub = false
                    when (tool) {
                        AiStudioToolId.INSTANT_PREVIEW ->
                            viewModel.setAutoPreviewEnabled(!state.autoPreviewEnabled)
                        AiStudioToolId.SURGICAL_IMAGE_EDIT ->
                            showSurgicalEditSheet = true
                        AiStudioToolId.CAMERA_SCREEN_VISION ->
                            onLaunchCameraVision()
                        AiStudioToolId.AUTONOMOUS_COMPUTER -> {
                            viewModel.refreshWorkspace()
                            showComputerUseSheet = true
                        }
                        AiStudioToolId.EMOTIONAL_VOICE_TTS ->
                            showVoiceStudioSheet = true
                        AiStudioToolId.TEXT_TO_3D ->
                            showTextTo3dSheet = true
                        AiStudioToolId.TEXT_TO_VIDEO_AUDIO,
                        AiStudioToolId.FULL_SONG_SUNO_UDIO ->
                            viewModel.prepareAiStudioPrompt(tool)
                        AiStudioToolId.IMAGE_TO_VIDEO,
                        AiStudioToolId.LIP_SYNC_AVATARS -> {
                            viewModel.prepareAiStudioPrompt(tool)
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    }
                },
                onDismiss = { showAiStudioHub = false }
            )
        }

        if (showSurgicalEditSheet) {
            SurgicalImageEditSheet(
                sourceImagePath = surgicalEditSourcePath,
                editState = surgicalEditState,
                onPickSourcePhoto = {
                    surgicalEditPhotoLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onClearSourcePhoto = { viewModel.clearSurgicalEditSource() },
                onApplyEdit = { instruction -> viewModel.runSurgicalImageEdit(instruction) },
                onSaveResultToGallery = { path ->
                    scope.launch {
                        val saved = saveImageFileToGallery(context, path)
                        snackbarHostState.showSnackbar(
                            if (saved) imageSavedLabel else imageSaveFailedLabel
                        )
                    }
                },
                onDismiss = { showSurgicalEditSheet = false }
            )
        }

        if (showComputerUseSheet) {
            val openSafeBrowserUrl: (String) -> Unit = { rawUrl ->
                val trimmed = rawUrl.trim()
                val valid = trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true)
                if (!valid) {
                    viewModel.notifyMessage("Blocked unsafe URL scheme.")
                } else {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.onFailure {
                        viewModel.notifyMessage("No browser app found to open that link.")
                    }
                }
            }

            val openWorkspaceInBrowser: (String) -> Unit = { relPath ->
                val intent = viewModel.openWorkspaceEntryInBrowserIntent(relPath)
                if (intent != null) {
                    runCatching { context.startActivity(intent) }.onFailure {
                        viewModel.notifyMessage("No browser found. Opening in Live Preview instead.")
                        viewModel.openWorkspaceHtmlInPreview(relPath) {
                            showComputerUseSheet = false
                        }
                    }
                } else {
                    viewModel.notifyMessage("Couldn’t open that file in browser.")
                }
            }

            val executeComputerStep: (ComputerActionStep, ComputerActionPlan) -> Unit = { step, plan ->
                val act = step.action.uppercase()
                when {
                    act.contains("CREATE_FILE") || act.contains("EDIT_FILE") || act.contains("SAVE") -> {
                        val artifact = plan.generatedArtifact
                        if (artifact != null) {
                            viewModel.saveGeneratedArtifact(artifact)
                            viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                        } else {
                            viewModel.notifyMessage("Use the Workspace tab to create or edit that file.")
                            viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                        }
                    }
                    act.contains("ORGANIZE") || act.contains("FOLDER") || act.contains("MKDIR") -> {
                        val folder = step.target.trim().ifEmpty { "projects" }
                        viewModel.createWorkspaceFolder(folder)
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                    }
                    act.contains("SEARCH") -> {
                        val query = Uri.encode(step.target.ifBlank { step.details })
                        openSafeBrowserUrl("https://www.google.com/search?q=$query")
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                    }
                    act.contains("OPEN_BROWSER") || act.contains("NAVIGATE") -> {
                        val saved = lastArtifactEntry
                        when {
                            saved != null && saved.isHtml && !step.target.startsWith("http", true) -> {
                                openWorkspaceInBrowser(saved.relativePath)
                            }
                            step.target.startsWith("http://", true) || step.target.startsWith("https://", true) -> {
                                openSafeBrowserUrl(step.target)
                            }
                            plan.suggestedUrl.isNotBlank() -> {
                                openSafeBrowserUrl(plan.suggestedUrl)
                            }
                            plan.generatedArtifact != null -> {
                                viewModel.saveGeneratedArtifact(plan.generatedArtifact) { entry ->
                                    if (entry.isHtml) openWorkspaceInBrowser(entry.relativePath)
                                }
                            }
                            else -> viewModel.notifyMessage("No URL or HTML file ready to open.")
                        }
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                    }
                    act.contains("SEND") || act.contains("EMAIL") || act.contains("MESSAGE") -> {
                        onSharePlainText("${step.target}\n\n${step.details}")
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                    }
                    act.contains("DELETE") -> {
                        val match = workspaceEntries.firstOrNull {
                            it.relativePath.equals(step.target.trim(), ignoreCase = true) ||
                                it.name.equals(step.target.trim(), ignoreCase = true)
                        }
                        if (match != null) {
                            viewModel.deleteWorkspaceEntry(match.relativePath)
                        } else {
                            viewModel.notifyMessage("File not in Asklea Workspace — review in Script or Workspace tab.")
                        }
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                    }
                    act.contains("PURCHASE") || act.contains("BUY") || act.contains("CHECKOUT") -> {
                        if (plan.suggestedUrl.isNotBlank()) {
                            openSafeBrowserUrl(plan.suggestedUrl)
                        } else {
                            viewModel.notifyMessage("Approved to continue manually — Asklea never makes purchases automatically.")
                        }
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                    }
                    else -> {
                        viewModel.notifyMessage("Step ready in Script tab for desktop apps.")
                        viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.MANUAL_SCRIPT)
                    }
                }
            }

            ComputerUseSheet(
                screenshotPath = computerUseScreenshotPath,
                planState = computerUseState,
                workspaceEntries = workspaceEntries,
                stepStatuses = computerStepStatuses,
                lastArtifactEntry = lastArtifactEntry,
                onPickScreenshot = {
                    computerScreenshotLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onCaptureScreenPhoto = onCaptureComputerScreenPhoto,
                onClearScreenshot = { viewModel.clearComputerUseScreenshot() },
                onGeneratePlan = { goal, os -> viewModel.runComputerUsePlan(goal, os) },
                onSaveArtifact = { artifact, onSaved ->
                    viewModel.saveGeneratedArtifact(artifact, onSaved)
                },
                onExecuteStep = executeComputerStep,
                onUpdateStepStatus = { index, status ->
                    viewModel.updateComputerStepStatus(index, status)
                },
                onRunSafeSteps = { plan ->
                    val safeSteps = plan.steps.filter { it.executableOnDevice && !it.needsApproval }
                    val artifact = plan.generatedArtifact
                    val runRemaining: (String?) -> Unit = { savedRelPath ->
                        safeSteps.forEach { step ->
                            val act = step.action.uppercase()
                            when {
                                act.contains("CREATE_FILE") || act.contains("EDIT_FILE") || act.contains("SAVE") -> {
                                    viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                                }
                                act.contains("OPEN_BROWSER") || act.contains("NAVIGATE") -> {
                                    when {
                                        savedRelPath != null && !step.target.startsWith("http", true) -> {
                                            if (savedRelPath.endsWith(".html", true) || savedRelPath.endsWith(".htm", true)) {
                                                openWorkspaceInBrowser(savedRelPath)
                                            }
                                            viewModel.updateComputerStepStatus(step.index, ComputerStepStatus.DONE)
                                        }
                                        else -> executeComputerStep(step, plan)
                                    }
                                }
                                else -> executeComputerStep(step, plan)
                            }
                        }
                        val needsApprovalCount = plan.steps.count { it.needsApproval }
                        if (needsApprovalCount > 0) {
                            viewModel.notifyMessage("$needsApprovalCount sensitive step(s) paused awaiting your approval.")
                        }
                    }
                    if (artifact != null) {
                        viewModel.saveGeneratedArtifact(artifact) { entry ->
                            runRemaining(entry.relativePath)
                        }
                    } else {
                        runRemaining(lastArtifactEntry?.relativePath)
                    }
                },
                onOpenUrl = openSafeBrowserUrl,
                onPreviewHtmlCode = { html ->
                    showComputerUseSheet = false
                    viewModel.openHtmlPreview(html)
                },
                onPreviewWorkspaceHtml = { relPath ->
                    viewModel.openWorkspaceHtmlInPreview(relPath) {
                        showComputerUseSheet = false
                    }
                },
                onOpenWorkspaceInBrowser = openWorkspaceInBrowser,
                onShareWorkspaceFile = { relPath ->
                    val intent = viewModel.shareWorkspaceEntryIntent(relPath)
                    if (intent != null) {
                        runCatching { context.startActivity(Intent.createChooser(intent, "Share file")) }
                    }
                },
                onCreateFolder = { viewModel.createWorkspaceFolder(it) },
                onSaveWorkspaceFile = { folder, name, content ->
                    viewModel.saveWorkspaceFile(folder, name, content)
                },
                onReadWorkspaceFile = { relPath, onLoaded ->
                    viewModel.readWorkspaceFile(relPath, onLoaded)
                },
                onMoveWorkspaceFile = { relPath, dest ->
                    viewModel.moveWorkspaceFile(relPath, dest)
                },
                onDeleteWorkspaceEntry = { viewModel.deleteWorkspaceEntry(it) },
                onExportWorkspaceFile = { viewModel.exportWorkspaceFile(it) },
                onCopyScript = { onCopyToClipboard(it, codeCopiedLabel) },
                onSaveScriptToWorkspace = { lang, script ->
                    viewModel.saveAutomationScriptToWorkspace(lang, script)
                },
                onDismiss = { showComputerUseSheet = false }
            )
        }

        if (showVoiceStudioSheet) {
            EmotionalVoiceSheet(
                studioState = voiceStudioState,
                cloneState = voiceCloneState,
                currentClip = currentVoiceClip,
                customProfiles = customVoiceProfiles,
                isClipPlaying = isClipPlaying,
                clipProgress = clipProgress,
                isDeviceSpeaking = isVoiceStudioSpeaking,
                isRecordingSample = isRecordingSample,
                recordingSeconds = recordingSeconds,
                recordingLevel = recordingLevel,
                isExportingAudio = isExportingAudio,
                lastExportStatus = lastAudioExportStatus,
                onGenerateAiVoice = { script, style, personality, language, customProfile ->
                    stopVoicePlayer()
                    tts.stop()
                    isVoiceStudioSpeaking = false
                    viewModel.generateAiVoiceover(script, style, personality, language, customProfile)
                },
                onPlayClip = { clip, pitch, speed ->
                    stopVoicePlayer()
                    tts.stop()
                    isVoiceStudioSpeaking = false
                    runCatching {
                        val mp = MediaPlayer().apply {
                            setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                            setDataSource(clip.filePath)
                            prepare()
                            runCatching {
                                playbackParams = PlaybackParams()
                                    .setPitch(pitch.coerceIn(0.65f, 1.45f))
                                    .setSpeed(speed.coerceIn(0.65f, 1.55f))
                            }
                            setOnCompletionListener {
                                mainHandler.post {
                                    isClipPlaying = false
                                    clipProgress = 1f
                                    runCatching { it.release() }
                                    if (activePlayer === it) activePlayer = null
                                }
                            }
                            start()
                        }
                        activePlayer = mp
                        isClipPlaying = true
                        clipProgress = 0f
                    }.onFailure { err ->
                        viewModel.notifyMessage(err.localizedMessage ?: "Unable to play audio clip.")
                    }
                },
                onPauseOrStopClip = stopVoicePlayer,
                onExportClip = { clip ->
                    viewModel.exportVoiceClip(clip)
                },
                onShareClip = { clip ->
                    viewModel.exportVoiceClip(clip, shareAfterExport = true) { uri ->
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "audio/wav"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share voiceover"))
                        }
                    }
                },
                onSpeakDevicePreview = { text, pitch, speed, bcp47 ->
                    if (ttsReady) {
                        stopVoicePlayer()
                        tts.stop()
                        speakingMessageId = null
                        runCatching { tts.language = Locale.forLanguageTag(bcp47) }
                        tts.setPitch(pitch)
                        tts.setSpeechRate(speed)
                        isVoiceStudioSpeaking = true
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vela_voice_studio")
                    } else {
                        scope.launch { snackbarHostState.showSnackbar(ttsUnavailableLabel) }
                    }
                },
                onStopDevicePreview = {
                    tts.stop()
                    isVoiceStudioSpeaking = false
                },
                onStartRecordSample = { profileName ->
                    stopVoicePlayer()
                    tts.stop()
                    isVoiceStudioSpeaking = false
                    onStartConsentedRecording(profileName)
                },
                onStopRecordSample = { viewModel.stopRecordingVoiceSample() },
                onImportAudioSample = { profileName ->
                    pendingVoiceProfileName = profileName
                    audioImportLauncher.launch(arrayOf("audio/*"))
                },
                onDeleteProfile = { viewModel.deleteVoiceProfile(it) },
                onDismiss = {
                    viewModel.stopRecordingVoiceSample()
                    stopVoicePlayer()
                    tts.stop()
                    isVoiceStudioSpeaking = false
                    showVoiceStudioSheet = false
                }
            )
        }

        if (showTextTo3dSheet) {
            TextTo3dSheet(
                uiState = textTo3dState,
                currentScene = currentScene3d,
                isExporting = isExporting3d,
                lastExportStatus = last3dExportStatus,
                onGenerate = { prompt, category -> viewModel.generate3dModel(prompt, category) },
                onEditModel = { instruction -> viewModel.editCurrent3dModel(instruction) },
                onImportObj = {
                    objImportLauncher.launch(arrayOf("*/*"))
                },
                onUpdateMaterial = { partId, finish, colorHex, roughness, metalness, emissive ->
                    viewModel.update3dMaterial(partId, finish, colorHex, roughness, metalness, emissive)
                },
                onExport = { format -> viewModel.export3dModel(format) },
                onShareToChat = { scene ->
                    showTextTo3dSheet = false
                    viewModel.send3dSummaryToChat(scene)
                },
                onDismiss = { showTextTo3dSheet = false }
            )
        }

        if (showLanguagesSheet) {
            LanguagesSheet(
                selectedLanguageIds = state.selectedLanguageIds,
                onToggleLanguage = { viewModel.toggleLanguage(it) },
                onSelectCombo = { viewModel.setSelectedLanguages(it) },
                onClearSelection = { viewModel.clearSelectedLanguages() },
                onDismiss = { showLanguagesSheet = false }
            )
        }

        if (showMyAppsSheet) {
            MyAppsSheet(
                apps = builtApps,
                onOpenApp = { app ->
                    showMyAppsSheet = false
                    viewModel.openBuiltApp(app)
                },
                onPinShortcut = { app -> viewModel.pinBuiltAppShortcut(app) },
                onExportApp = { app, format -> viewModel.exportBuiltApp(app, format) },
                onRenameApp = { id, newName -> viewModel.renameBuiltApp(id, newName) },
                onDeleteApp = { app -> viewModel.deleteBuiltApp(app) },
                onCreateNewApp = {
                    showMyAppsSheet = false
                    showCreateStudioSheet = true
                },
                onDismiss = { showMyAppsSheet = false }
            )
        }

        runningApp?.let { (app, html) ->
            FullScreenAppRunnerDialog(
                app = app,
                htmlCode = html,
                onPinShortcut = { viewModel.pinBuiltAppShortcut(it) },
                onExportApp = { target, format -> viewModel.exportBuiltApp(target, format) },
                onDismiss = { viewModel.closeBuiltAppRunner() }
            )
        }

        viewCodePayload?.let { (title, code) ->
            ViewCodeSheet(
                title = title,
                code = code,
                onCopyCode = { onCopyToClipboard(it, codeCopiedLabel) },
                onDismiss = { viewModel.closeViewCode() }
            )
        }

        apkKitGuideApp?.let { app ->
            ApkKitGuideDialog(
                app = app,
                onDismiss = { viewModel.dismissApkKitGuide() }
            )
        }

        editingMessage?.let { target ->
            AlertDialog(
                onDismissRequest = { editingMessage = null },
                title = { Text(text = stringResource(R.string.edit_message_title)) },
                text = {
                    OutlinedTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        minLines = 2,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_message_input")
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.editAndResendMessage(target.id, editDraft)
                            editingMessage = null
                        },
                        enabled = editDraft.isNotBlank(),
                        modifier = Modifier.testTag("confirm_edit_message_button")
                    ) {
                        Text(text = stringResource(R.string.action_resend))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingMessage = null }) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        if (showRenameDialog && state.activeSessionId != null) {
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                title = { Text(text = stringResource(R.string.rename_chat_title)) },
                text = {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        placeholder = { Text(stringResource(R.string.rename_chat_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            state.activeSessionId?.let { id ->
                                viewModel.renameSession(id, renameDraft)
                            }
                            showRenameDialog = false
                        },
                        enabled = renameDraft.isNotBlank()
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        statsDialog?.let { stats ->
            AlertDialog(
                onDismissRequest = { statsDialog = null },
                title = { Text(text = stringResource(R.string.stats_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatRow("Total messages", stats.totalMessages.toString())
                        StatRow("Your prompts", stats.userMessages.toString())
                        StatRow("Asklea replies", stats.assistantMessages.toString())
                        StatRow("Total words", stats.totalWords.toString())
                        StatRow("Code blocks", stats.codeBlockCount.toString())
                    }
                },
                confirmButton = {
                    TextButton(onClick = { statsDialog = null }) {
                        Text(text = stringResource(R.string.action_done))
                    }
                }
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ChatWorkspace(
    state: ChatUiState,
    isDesktop: Boolean,
    showMenuButton: Boolean,
    voiceAvailable: Boolean,
    speakingMessageId: Long?,
    snackbarHostState: SnackbarHostState,
    onOpenMenu: () -> Unit,
    onOpenModes: () -> Unit,
    onCycleLayout: () -> Unit,
    onToggleIncognito: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPromptLibrary: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenCreateStudio: () -> Unit,
    onOpenMyApps: () -> Unit,
    streamingBuildActive: Boolean,
    onOpenAiStudio: () -> Unit,
    onOpenTextTo3d: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenComputerUse: () -> Unit,
    onRemoveLanguage: (String) -> Unit,
    onNewChat: () -> Unit,
    onRenameActiveChat: () -> Unit,
    onShareTranscript: () -> Unit,
    onSummarizeChat: () -> Unit,
    onShowStats: () -> Unit,
    onSelectMode: (AiMode) -> Unit,
    onSelectStarter: (PromptStarter) -> Unit,
    onSendFollowUp: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onCameraVision: () -> Unit,
    onRemoveImage: () -> Unit,
    onVoiceInput: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onCopyText: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onOpenBuiltApp: (ExtractedBuiltApp, Long) -> Unit,
    onPinBuiltApp: (ExtractedBuiltApp, Long) -> Unit,
    onDownloadBuiltApp: (ExtractedBuiltApp, Long, AppExportFormat) -> Unit,
    onViewAppCode: (String, String) -> Unit,
    onShareMessage: (String) -> Unit,
    onToggleSpeak: (ChatMessageItem) -> Unit,
    onEditUserMessage: (ChatMessageItem) -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isGenerating = state.generationState is GenerationUiState.Loading ||
        state.generationState is GenerationUiState.Streaming
    val streamingId = (state.generationState as? GenerationUiState.Streaming)?.messageId
    val loadingStatus = (state.generationState as? GenerationUiState.Loading)?.statusText

    val showJumpToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 2 && lastVisible < total - 2
        }
    }

    LaunchedEffect(state.messages.size, state.generationState) {
        if (state.messages.isNotEmpty() && !showJumpToBottom) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 86.dp)
            )
        },
        topBar = {
            Column {
                VelaTopBar(
                    activeMode = state.activeMode,
                    layoutPreference = state.layoutPreference,
                    isDesktop = isDesktop,
                    isIncognito = state.isIncognito,
                    showMenuButton = showMenuButton,
                    hasMessages = state.messages.isNotEmpty(),
                    canRename = !state.isIncognito && state.activeSessionId != null,
                    onOpenMenu = onOpenMenu,
                    onOpenModes = onOpenModes,
                    onCycleLayout = onCycleLayout,
                    onToggleIncognito = onToggleIncognito,
                    onNewChat = onNewChat,
                    onRenameActiveChat = onRenameActiveChat,
                    onShareTranscript = onShareTranscript,
                    onSummarizeChat = onSummarizeChat,
                    onShowStats = onShowStats,
                    onOpenPromptLibrary = onOpenPromptLibrary,
                    onOpenLanguages = onOpenLanguages,
                    onOpenCreateStudio = onOpenCreateStudio,
                    onOpenMyApps = onOpenMyApps,
                    onOpenAiStudio = onOpenAiStudio,
                    onOpenTextTo3d = onOpenTextTo3d,
                    onOpenVoiceStudio = onOpenVoiceStudio,
                    onOpenComputerUse = onOpenComputerUse,
                    onOpenSettings = onOpenSettings
                )
                AnimatedVisibility(visible = state.isIncognito) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.incognito_banner_title)} · ${stringResource(R.string.incognito_banner_body)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        TextButton(
                            onClick = onToggleIncognito,
                            modifier = Modifier.testTag("exit_incognito_button")
                        ) {
                            Text(
                                text = stringResource(R.string.incognito_exit),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (state.messages.isEmpty()) {
                    WelcomeCanvas(
                        activeMode = state.activeMode,
                        isIncognito = state.isIncognito,
                        isDesktop = isDesktop,
                        selectedLanguageCount = state.selectedLanguageIds.size,
                        onSelectMode = onSelectMode,
                        onSelectStarter = onSelectStarter,
                        onOpenPromptLibrary = onOpenPromptLibrary,
                        onOpenLanguages = onOpenLanguages,
                        onOpenCreateStudio = onOpenCreateStudio,
                        onOpenAiStudio = onOpenAiStudio
                    )
                } else {
                    val lastAssistantIndex = state.messages.indexOfLast { !it.isUser }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 780.dp),
                        contentPadding = PaddingValues(
                            start = 18.dp,
                            end = 18.dp,
                            top = 12.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        itemsIndexed(
                            items = state.messages,
                            key = { _, item -> item.id }
                        ) { index, message ->
                            val isLastAssistant = index == lastAssistantIndex
                            val isStreamingMsg = message.id == streamingId
                            val msgLoading = if (isLastAssistant && message.text.isBlank() && loadingStatus != null) {
                                loadingStatus
                            } else {
                                null
                            }
                            MessageRow(
                                message = message,
                                isStreaming = isStreamingMsg,
                                loadingStatus = msgLoading,
                                isLastAssistant = isLastAssistant,
                                canRegenerate = !isGenerating,
                                isSpeakingThis = speakingMessageId == message.id,
                                isStreamingBuild = isStreamingMsg && streamingBuildActive,
                                onCopyText = onCopyText,
                                onCopyCode = onCopyCode,
                                onPreviewHtml = onPreviewHtml,
                                onOpenBuiltApp = onOpenBuiltApp,
                                onPinBuiltApp = onPinBuiltApp,
                                onDownloadBuiltApp = onDownloadBuiltApp,
                                onOpenMyApps = onOpenMyApps,
                                onViewAppCode = onViewAppCode,
                                onShareText = onShareMessage,
                                onToggleSpeak = onToggleSpeak,
                                onEditUserMessage = onEditUserMessage,
                                onRegenerate = onRegenerate
                            )
                        }

                        if (!isGenerating && state.followUpSuggestions.isNotEmpty()) {
                            item(key = "follow_up_suggestions") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 38.dp, top = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.followups_label).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.followUpSuggestions) { suggestion ->
                                            Surface(
                                                onClick = { onSendFollowUp(suggestion) },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("followup_chip")
                                            ) {
                                                Text(
                                                    text = suggestion,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(
                                                        horizontal = 12.dp,
                                                        vertical = 8.dp
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showJumpToBottom,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                scope.launch {
                                    if (state.messages.isNotEmpty()) {
                                        listState.animateScrollToItem(state.messages.lastIndex)
                                    }
                                }
                            },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("scroll_bottom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = stringResource(R.string.cd_scroll_bottom),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            ComposerBar(
                draftText = state.draftText,
                pendingImagePath = state.pendingImagePath,
                isAttachingImage = state.isAttachingImage,
                isGenerating = isGenerating,
                isIncognito = state.isIncognito,
                modelSpeed = state.modelSpeed,
                selectedLanguageIds = state.selectedLanguageIds,
                voiceAvailable = voiceAvailable,
                onDraftChange = onDraftChange,
                onPickImage = onPickImage,
                onCameraVision = onCameraVision,
                onRemoveImage = onRemoveImage,
                onOpenPromptLibrary = onOpenPromptLibrary,
                onOpenLanguages = onOpenLanguages,
                onRemoveLanguage = onRemoveLanguage,
                onVoiceInput = onVoiceInput,
                onCycleSpeed = onCycleSpeed,
                onSend = onSend,
                onStop = onStop
            )
        }
    }
}

@Composable
private fun VelaTopBar(
    activeMode: AiMode,
    layoutPreference: LayoutPreference,
    isDesktop: Boolean,
    isIncognito: Boolean,
    showMenuButton: Boolean,
    hasMessages: Boolean,
    canRename: Boolean,
    onOpenMenu: () -> Unit,
    onOpenModes: () -> Unit,
    onCycleLayout: () -> Unit,
    onToggleIncognito: () -> Unit,
    onNewChat: () -> Unit,
    onRenameActiveChat: () -> Unit,
    onShareTranscript: () -> Unit,
    onSummarizeChat: () -> Unit,
    onShowStats: () -> Unit,
    onOpenPromptLibrary: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenCreateStudio: () -> Unit,
    onOpenMyApps: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenTextTo3d: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenComputerUse: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var overflowExpanded by remember { mutableStateOf(false) }

    val layoutIcon = when (layoutPreference) {
        LayoutPreference.AUTO -> Icons.Rounded.ScreenRotation
        LayoutPreference.MOBILE -> Icons.Rounded.Smartphone
        LayoutPreference.DESKTOP -> Icons.Rounded.Laptop
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showMenuButton) {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.testTag("open_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.cd_open_history),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Surface(
                    onClick = onOpenModes,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("active_mode_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = activeMode.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeMode.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // One-tap Auto / Mobile / PC View switcher
                if (isDesktop) {
                    Surface(
                        onClick = onCycleLayout,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(end = 4.dp)
                            .testTag("top_layout_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = layoutIcon,
                                contentDescription = stringResource(R.string.cd_switch_layout),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = layoutPreference.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onCycleLayout,
                        modifier = Modifier.testTag("top_layout_toggle_button")
                    ) {
                        Icon(
                            imageVector = layoutIcon,
                            contentDescription = stringResource(R.string.cd_switch_layout),
                            tint = if (layoutPreference != LayoutPreference.AUTO) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleIncognito,
                    modifier = Modifier.testTag("top_incognito_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_incognito_toggle),
                        tint = if (isIncognito) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }

                if (hasMessages) {
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("top_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = stringResource(R.string.cd_new_chat),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { overflowExpanded = true },
                            modifier = Modifier.testTag("chat_overflow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_chat_actions),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false }
                        ) {
                            if (canRename) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_action_rename)) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                                    onClick = {
                                        overflowExpanded = false
                                        onRenameActiveChat()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_action_summarize)) },
                                leadingIcon = { Icon(Icons.Rounded.Summarize, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onSummarizeChat()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_action_share)) },
                                leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onShareTranscript()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.prompt_library_title)) },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenPromptLibrary()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.create_app_game_title)) },
                                leadingIcon = { Icon(Icons.Rounded.RocketLaunch, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenCreateStudio()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.my_apps_title)) },
                                leadingIcon = { Icon(Icons.Rounded.Apps, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenMyApps()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ai_studio_title)) },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenAiStudio()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.studio_3d_title)) },
                                leadingIcon = { Icon(Icons.Rounded.ViewInAr, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenTextTo3d()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.voice_studio_title)) },
                                leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenVoiceStudio()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.computer_use_title)) },
                                leadingIcon = { Icon(Icons.Rounded.Computer, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenComputerUse()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.languages_title)) },
                                leadingIcon = { Icon(Icons.Rounded.Code, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenLanguages()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_action_stats)) },
                                leadingIcon = { Icon(Icons.Rounded.Analytics, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onShowStats()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_title)) },
                                leadingIcon = { Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp)) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSettings()
                                }
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("top_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}
