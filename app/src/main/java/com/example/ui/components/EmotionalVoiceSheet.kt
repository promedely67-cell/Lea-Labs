package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.audio.AudioWavUtil
import com.example.data.model.CustomVoiceProfile
import com.example.data.model.EXPRESSION_INSERT_TAGS
import com.example.data.model.GeneratedVoiceClip
import com.example.data.model.VOICE_STORY_STARTERS
import com.example.data.model.VoiceCloneUiState
import com.example.data.model.VoiceLanguage
import com.example.data.model.VoicePersonality
import com.example.data.model.VoiceStudioUiState
import com.example.data.model.VoiceStylePreset
import java.util.Locale

private enum class VoiceStudioTab(val label: String, val icon: ImageVector) {
    SPEAK("Speak", Icons.Rounded.RecordVoiceOver),
    CLONE("Clone", Icons.Rounded.Mic),
    VOICES("Voices", Icons.Rounded.GraphicEq)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmotionalVoiceSheet(
    studioState: VoiceStudioUiState,
    cloneState: VoiceCloneUiState,
    currentClip: GeneratedVoiceClip?,
    customProfiles: List<CustomVoiceProfile>,
    isClipPlaying: Boolean,
    clipProgress: Float,
    isDeviceSpeaking: Boolean,
    isRecordingSample: Boolean,
    recordingSeconds: Float,
    recordingLevel: Float,
    isExportingAudio: Boolean,
    lastExportStatus: String?,
    onGenerateAiVoice: (
        script: String,
        style: VoiceStylePreset,
        personality: VoicePersonality,
        language: VoiceLanguage,
        customProfile: CustomVoiceProfile?
    ) -> Unit,
    onPlayClip: (clip: GeneratedVoiceClip, pitch: Float, speed: Float) -> Unit,
    onPauseOrStopClip: () -> Unit,
    onExportClip: (GeneratedVoiceClip) -> Unit,
    onShareClip: (GeneratedVoiceClip) -> Unit,
    onSpeakDevicePreview: (text: String, pitch: Float, speed: Float, bcp47: String) -> Unit,
    onStopDevicePreview: () -> Unit,
    onStartRecordSample: (profileName: String) -> Unit,
    onStopRecordSample: () -> Unit,
    onImportAudioSample: (profileName: String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableStateOf(VoiceStudioTab.SPEAK) }
    var script by remember {
        mutableStateOf(VOICE_STORY_STARTERS.first().second)
    }
    var selectedStyle by remember { mutableStateOf(VoiceStylePreset.DRAMATIC) }
    var selectedPersonality by remember { mutableStateOf(VoicePersonality.CHARON) }
    var selectedLanguage by remember { mutableStateOf(VoiceLanguage.EN_US) }
    var activeCustomProfileId by remember { mutableStateOf<String?>(null) }
    var pitch by remember { mutableFloatStateOf(VoiceStylePreset.DRAMATIC.defaultPitch) }
    var speed by remember { mutableFloatStateOf(VoiceStylePreset.DRAMATIC.defaultSpeed) }

    // Clone tab state
    var profileNameDraft by remember { mutableStateOf("") }
    var consentChecked by remember { mutableStateOf(false) }

    val activeCustomProfile = customProfiles.firstOrNull { it.id == activeCustomProfileId }
    val isGenerating = studioState is VoiceStudioUiState.Loading
    val isAnalyzing = cloneState is VoiceCloneUiState.Analyzing

    val waveformBars = remember(currentClip?.filePath) {
        currentClip?.let { AudioWavUtil.extractWaveformBars(it.filePath, 34) } ?: emptyList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .padding(top = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.voice_studio_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.voice_studio_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_voice_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_drawer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3 Studio Tabs: Speak | Clone | Voices
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceStudioTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        onClick = { activeTab = tab },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("voice_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (tab == VoiceStudioTab.VOICES && customProfiles.isNotEmpty()) {
                                    "${tab.label} (${customProfiles.size})"
                                } else tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Main scrollable body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    VoiceStudioTab.SPEAK -> SpeakTabContent(
                        script = script,
                        selectedStyle = selectedStyle,
                        selectedPersonality = selectedPersonality,
                        selectedLanguage = selectedLanguage,
                        customProfiles = customProfiles,
                        activeCustomProfile = activeCustomProfile,
                        pitch = pitch,
                        speed = speed,
                        studioState = studioState,
                        currentClip = currentClip,
                        waveformBars = waveformBars,
                        isClipPlaying = isClipPlaying,
                        clipProgress = clipProgress,
                        isDeviceSpeaking = isDeviceSpeaking,
                        isExportingAudio = isExportingAudio,
                        lastExportStatus = lastExportStatus,
                        onScriptChange = { script = it },
                        onSelectStyle = { style ->
                            selectedStyle = style
                            pitch = activeCustomProfile?.pitch ?: style.defaultPitch
                            speed = activeCustomProfile?.speed ?: style.defaultSpeed
                        },
                        onSelectPersonality = { p ->
                            activeCustomProfileId = null
                            selectedPersonality = p
                        },
                        onSelectCustomProfile = { profile ->
                            activeCustomProfileId = profile.id
                            pitch = profile.pitch
                            speed = profile.speed
                        },
                        onSelectLanguage = { lang ->
                            selectedLanguage = lang
                        },
                        onUseLanguageSample = { lang ->
                            selectedLanguage = lang
                            script = lang.samplePhrase
                        },
                        onPitchChange = { pitch = it },
                        onSpeedChange = { speed = it },
                        onPlayClip = { clip -> onPlayClip(clip, pitch, speed) },
                        onPauseOrStopClip = onPauseOrStopClip,
                        onExportClip = onExportClip,
                        onShareClip = onShareClip,
                        onDevicePreview = {
                            if (isDeviceSpeaking) onStopDevicePreview()
                            else onSpeakDevicePreview(script, pitch, speed, selectedLanguage.bcp47)
                        }
                    )

                    VoiceStudioTab.CLONE -> CloneTabContent(
                        profileName = profileNameDraft,
                        consentChecked = consentChecked,
                        isRecording = isRecordingSample,
                        recordingSeconds = recordingSeconds,
                        recordingLevel = recordingLevel,
                        cloneState = cloneState,
                        onProfileNameChange = { profileNameDraft = it },
                        onConsentChange = { consentChecked = it },
                        onStartRecord = {
                            onStartRecordSample(profileNameDraft.ifBlank { "My Voice" })
                        },
                        onStopRecord = onStopRecordSample,
                        onImportAudio = {
                            onImportAudioSample(profileNameDraft.ifBlank { "Imported Voice" })
                        },
                        onUseCreatedProfile = { profile ->
                            activeCustomProfileId = profile.id
                            pitch = profile.pitch
                            speed = profile.speed
                            activeTab = VoiceStudioTab.SPEAK
                        }
                    )

                    VoiceStudioTab.VOICES -> VoicesLibraryTabContent(
                        customProfiles = customProfiles,
                        activeCustomProfileId = activeCustomProfileId,
                        selectedPersonality = selectedPersonality,
                        onSelectCustomProfile = { profile ->
                            activeCustomProfileId = profile.id
                            pitch = profile.pitch
                            speed = profile.speed
                            activeTab = VoiceStudioTab.SPEAK
                        },
                        onDeleteCustomProfile = { id ->
                            if (activeCustomProfileId == id) activeCustomProfileId = null
                            onDeleteProfile(id)
                        },
                        onSelectPersonality = { p ->
                            activeCustomProfileId = null
                            selectedPersonality = p
                            activeTab = VoiceStudioTab.SPEAK
                        }
                    )
                }
            }

            // Sticky Generate AI Voice bar when on SPEAK tab
            if (activeTab == VoiceStudioTab.SPEAK) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            onGenerateAiVoice(
                                script,
                                selectedStyle,
                                selectedPersonality,
                                selectedLanguage,
                                activeCustomProfile
                            )
                        },
                        enabled = script.isNotBlank() && !isGenerating && !isAnalyzing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("voice_studio_generate_button")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating…", style = MaterialTheme.typography.titleSmall)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.voice_studio_generate_ai),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeakTabContent(
    script: String,
    selectedStyle: VoiceStylePreset,
    selectedPersonality: VoicePersonality,
    selectedLanguage: VoiceLanguage,
    customProfiles: List<CustomVoiceProfile>,
    activeCustomProfile: CustomVoiceProfile?,
    pitch: Float,
    speed: Float,
    studioState: VoiceStudioUiState,
    currentClip: GeneratedVoiceClip?,
    waveformBars: List<Float>,
    isClipPlaying: Boolean,
    clipProgress: Float,
    isDeviceSpeaking: Boolean,
    isExportingAudio: Boolean,
    lastExportStatus: String?,
    onScriptChange: (String) -> Unit,
    onSelectStyle: (VoiceStylePreset) -> Unit,
    onSelectPersonality: (VoicePersonality) -> Unit,
    onSelectCustomProfile: (CustomVoiceProfile) -> Unit,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onUseLanguageSample: (VoiceLanguage) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPlayClip: (GeneratedVoiceClip) -> Unit,
    onPauseOrStopClip: () -> Unit,
    onExportClip: (GeneratedVoiceClip) -> Unit,
    onShareClip: (GeneratedVoiceClip) -> Unit,
    onDevicePreview: () -> Unit
) {
    // Emotion & style selector
    Text("Emotion & Speaking Style", style = MaterialTheme.typography.labelLarge)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(VoiceStylePreset.entries) { preset ->
            val active = preset == selectedStyle
            Surface(
                onClick = { onSelectStyle(preset) },
                shape = RoundedCornerShape(12.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_preset_${preset.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(preset.emoji, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    // Voice personality selector (includes saved cloned voice profiles first!)
    Text("Voice Personality", style = MaterialTheme.typography.labelLarge)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(customProfiles, key = { it.id }) { profile ->
            val active = activeCustomProfile?.id == profile.id
            FilterChip(
                selected = active,
                onClick = { onSelectCustomProfile(profile) },
                label = { Text("⭐ ${profile.name}") },
                modifier = Modifier.testTag("voice_custom_${profile.id}")
            )
        }
        items(VoicePersonality.entries) { p ->
            val active = activeCustomProfile == null && p == selectedPersonality
            FilterChip(
                selected = active,
                onClick = { onSelectPersonality(p) },
                label = { Text("${p.emoji} ${p.label}") },
                modifier = Modifier.testTag("voice_personality_${p.geminiVoiceName.lowercase()}")
            )
        }
    }

    // Language selector
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Language", style = MaterialTheme.typography.labelLarge)
        Text(
            text = "${selectedLanguage.flag} ${selectedLanguage.label}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(VoiceLanguage.entries) { lang ->
            FilterChip(
                selected = lang == selectedLanguage,
                onClick = { onSelectLanguage(lang) },
                label = { Text("${lang.flag} ${lang.label}") },
                modifier = Modifier.testTag("voice_lang_${lang.bcp47}")
            )
        }
    }

    // Script + inline expression tag insert strip
    OutlinedTextField(
        value = script,
        onValueChange = onScriptChange,
        label = { Text("Voiceover Script") },
        placeholder = { Text(stringResource(R.string.voice_studio_text_hint)) },
        minLines = 3,
        maxLines = 5,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_studio_script_input")
    )

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(EXPRESSION_INSERT_TAGS) { (label, tag) ->
            Surface(
                onClick = {
                    val trimmed = script.trimEnd()
                    onScriptChange(if (trimmed.isEmpty()) "$tag " else "$trimmed $tag ")
                },
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "+ $label",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
    }

    // Quick story starters
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(VOICE_STORY_STARTERS) { (label, text) ->
            Surface(
                onClick = { onScriptChange(text) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
        item {
            Surface(
                onClick = { onUseLanguageSample(selectedLanguage) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "${selectedLanguage.flag} Sample line",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }

    // Loading / Error feedback
    if (studioState is VoiceStudioUiState.Loading) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Text(
                    text = studioState.status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    } else if (studioState is VoiceStudioUiState.Error) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = studioState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
    }

    // Generated AI Audio Player + Export Card
    if (currentClip != null) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            if (isClipPlaying) onPauseOrStopClip() else onPlayClip(currentClip)
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(42.dp)
                            .testTag("voice_clip_play_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isClipPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isClipPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${currentClip.styleLabel} · ${currentClip.voiceName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val durSec = String.format(Locale.US, "%.1fs", currentClip.durationMs / 1000f)
                        val kb = maxOf(1, currentClip.byteSize / 1024)
                        Text(
                            text = "${currentClip.languageCode} · $durSec · ${kb} KB WAV",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Visual waveform bars
                val activeColor = MaterialTheme.colorScheme.primary
                val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    if (waveformBars.isEmpty()) return@Canvas
                    val step = size.width / waveformBars.size
                    val barW = (step * 0.58f).coerceAtLeast(3f)
                    waveformBars.forEachIndexed { i, amp ->
                        val frac = i.toFloat() / waveformBars.size
                        val h = (amp * size.height).coerceAtLeast(4f)
                        val x = i * step + (step - barW) * 0.5f
                        val y = (size.height - h) * 0.5f
                        drawRoundRect(
                            color = if (frac <= clipProgress && (isClipPlaying || clipProgress > 0f)) activeColor else inactiveColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onExportClip(currentClip) },
                        enabled = !isExportingAudio,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_export_wav_button")
                    ) {
                        if (isExportingAudio) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export .WAV")
                    }
                    OutlinedButton(
                        onClick = { onShareClip(currentClip) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_share_wav_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Audio")
                    }
                }

                if (!lastExportStatus.isNullOrBlank()) {
                    Text(
                        text = lastExportStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    // Pitch & Speed sliders (live playback controls!)
    VoiceSliderRow(
        label = stringResource(R.string.voice_studio_pitch),
        value = pitch,
        range = 0.70f..1.40f,
        onValueChange = onPitchChange
    )
    VoiceSliderRow(
        label = stringResource(R.string.voice_studio_speed),
        value = speed,
        range = 0.65f..1.55f,
        onValueChange = onSpeedChange
    )

    // Instant offline device TTS preview option
    OutlinedButton(
        onClick = onDevicePreview,
        enabled = isDeviceSpeaking || script.isNotBlank(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_device_preview_button")
    ) {
        Icon(
            imageVector = if (isDeviceSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            if (isDeviceSpeaking) "Stop Device Preview"
            else "Instant Device Voice Preview (Offline)"
        )
    }
}

@Composable
private fun CloneTabContent(
    profileName: String,
    consentChecked: Boolean,
    isRecording: Boolean,
    recordingSeconds: Float,
    recordingLevel: Float,
    cloneState: VoiceCloneUiState,
    onProfileNameChange: (String) -> Unit,
    onConsentChange: (Boolean) -> Unit,
    onStartRecord: () -> Unit,
    onStopRecord: () -> Unit,
    onImportAudio: () -> Unit,
    onUseCreatedProfile: (CustomVoiceProfile) -> Unit
) {
    val isAnalyzing = cloneState is VoiceCloneUiState.Analyzing

    Text("Create Personalized Voice Profile", style = MaterialTheme.typography.titleSmall)
    Text(
        text = "Record 3–15 seconds or import a short audio clip of a speaker's voice. Gemini analyzes the vocal tone, pitch, warmth, and cadence to build a reusable voice profile.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    OutlinedTextField(
        value = profileName,
        onValueChange = onProfileNameChange,
        label = { Text("Voice Profile Name") },
        placeholder = { Text("e.g. My Narrator Voice") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_clone_name_input")
    )

    // Mandatory Explicit Speaker Permission Gate
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (consentChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (consentChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = consentChecked,
                onCheckedChange = onConsentChange,
                modifier = Modifier.testTag("voice_clone_consent_checkbox")
            )
            Text(
                text = "I confirm I am the speaker or have the speaker's explicit permission to analyze this voice sample.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }

    if (isRecording) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● Recording sample…",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fs / 15s", recordingSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                LinearProgressIndicator(
                    progress = { recordingLevel.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Button(
                    onClick = onStopRecord,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_clone_stop_record_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop & Analyze Sample")
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onStartRecord,
                enabled = consentChecked && !isAnalyzing,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("voice_clone_record_button")
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Record Sample")
            }
            OutlinedButton(
                onClick = onImportAudio,
                enabled = consentChecked && !isAnalyzing,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("voice_clone_import_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import Audio")
            }
        }
    }

    when (cloneState) {
        is VoiceCloneUiState.Analyzing -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Text(cloneState.status, style = MaterialTheme.typography.bodySmall)
            }
        }
        is VoiceCloneUiState.Created -> {
            val p = cloneState.profile
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Profile Created: ${p.name}",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(p.summary, style = MaterialTheme.typography.bodySmall)
                    val pitchLabel = if (p.detectedPitchHz > 0) " · ~${p.detectedPitchHz} Hz" else ""
                    Text(
                        text = "Matched AI Voice: ${p.baseVoiceName}$pitchLabel · Pitch ${String.format(Locale.US, "%.2fx", p.pitch)} · Speed ${String.format(Locale.US, "%.2fx", p.speed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Button(
                        onClick = { onUseCreatedProfile(p) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Use This Voice Now")
                    }
                }
            }
        }
        is VoiceCloneUiState.Error -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = cloneState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        VoiceCloneUiState.Idle -> Unit
    }

    // Honest transparency notice
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.voice_studio_clone_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VoicesLibraryTabContent(
    customProfiles: List<CustomVoiceProfile>,
    activeCustomProfileId: String?,
    selectedPersonality: VoicePersonality,
    onSelectCustomProfile: (CustomVoiceProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onSelectPersonality: (VoicePersonality) -> Unit
) {
    if (customProfiles.isNotEmpty()) {
        Text("Your Saved Voice Profiles", style = MaterialTheme.typography.labelLarge)
        customProfiles.forEach { profile ->
            val active = profile.id == activeCustomProfileId
            Surface(
                onClick = { onSelectCustomProfile(profile) },
                shape = RoundedCornerShape(14.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("⭐ ${profile.name}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Base: ${profile.baseVoiceName}" +
                                (if (profile.detectedPitchHz > 0) " · ~${profile.detectedPitchHz} Hz" else ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (profile.summary.isNotBlank()) {
                            Text(
                                text = profile.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = { onDeleteCustomProfile(profile.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete voice profile",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }

    Text("Built-In Gemini Voice Personalities (10)", style = MaterialTheme.typography.labelLarge)
    VoicePersonality.entries.forEach { p ->
        val active = activeCustomProfileId == null && p == selectedPersonality
        Surface(
            onClick = { onSelectPersonality(p) },
            shape = RoundedCornerShape(12.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(p.emoji, style = MaterialTheme.typography.titleMedium)
                Column(modifier = Modifier.weight(1f)) {
                    Text(p.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = p.vibe,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (active) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = String.format(Locale.US, "%.2fx", value),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
