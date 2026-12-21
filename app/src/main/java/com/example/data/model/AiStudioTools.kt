package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.ui.graphics.vector.ImageVector

enum class AiToolGroup(val label: String) {
    LIVE("Built-In Live Tools"),
    STUDIO("Creative Prompt & Script Studios")
}

enum class AiStudioToolId(
    val title: String,
    val subtitle: String,
    val badge: String,
    val group: AiToolGroup,
    val icon: ImageVector,
    val requiresImagePrompt: Boolean = false
) {
    INSTANT_PREVIEW(
        title = "Instant App & Game Previews",
        subtitle = "Auto-open newly built apps, games & 3D scenes right in Canvas",
        badge = "LIVE",
        group = AiToolGroup.LIVE,
        icon = Icons.Rounded.PlayCircle
    ),
    TEXT_TO_3D(
        title = "Text-to-3D Models",
        subtitle = "Generate, edit, customize materials/lighting & export GLB, OBJ, STL",
        badge = "3D",
        group = AiToolGroup.LIVE,
        icon = Icons.Rounded.ViewInAr
    ),
    SURGICAL_IMAGE_EDIT(
        title = "Surgical Image Editing",
        subtitle = "Precision photo edits & generation via Nano Banana 2.1",
        badge = "AI EDIT",
        group = AiToolGroup.LIVE,
        icon = Icons.Rounded.AutoFixHigh
    ),
    CAMERA_SCREEN_VISION(
        title = "Live Camera & Screen Vision",
        subtitle = "Snap a photo or pick a screenshot for instant Gemini analysis",
        badge = "VISION",
        group = AiToolGroup.LIVE,
        icon = Icons.Rounded.CameraAlt
    ),
    AUTONOMOUS_COMPUTER(
        title = "Autonomous Computer Use",
        subtitle = "Create & open HTML sites, files, web search & approval-gated agent",
        badge = "AGENT",
        group = AiToolGroup.LIVE,
        icon = Icons.Rounded.Computer
    ),
    EMOTIONAL_VOICE_TTS(
        title = "Voice Cloning & Emotional TTS",
        subtitle = "AI voices, whisper/laugh/sad/dramatic styles, 12 langs & WAV export",
        badge = "VOICE",
        group = AiToolGroup.LIVE,
        icon = Icons.Rounded.RecordVoiceOver
    ),
    TEXT_TO_VIDEO_AUDIO(
        title = "Text-to-Video with Audio",
        subtitle = "Gemini crafts shot-by-shot Veo/Sora prompts, SFX & dialogue cues",
        badge = "SCRIPT",
        group = AiToolGroup.STUDIO,
        icon = Icons.Rounded.MovieCreation
    ),
    IMAGE_TO_VIDEO(
        title = "Image-to-Video Animation",
        subtitle = "Pick a photo for Gemini motion-keyframe, pan & audio direction",
        badge = "SCRIPT",
        group = AiToolGroup.STUDIO,
        icon = Icons.Rounded.GraphicEq,
        requiresImagePrompt = true
    ),
    LIP_SYNC_AVATARS(
        title = "Lip-Sync & AI Avatars",
        subtitle = "Portrait-aware dialogue timing, expressions & avatar prompts",
        badge = "SCRIPT",
        group = AiToolGroup.STUDIO,
        icon = Icons.Rounded.SmartToy,
        requiresImagePrompt = true
    ),
    FULL_SONG_SUNO_UDIO(
        title = "Full Song Generation (Suno & Udio)",
        subtitle = "Structured lyrics, BPM & ready-to-paste Suno/Udio style tags",
        badge = "SONG",
        group = AiToolGroup.STUDIO,
        icon = Icons.Rounded.MusicNote
    )
}

enum class VoiceEmotionPreset(
    val id: String,
    val label: String,
    val emoji: String,
    val pitch: Float,
    val speechRate: Float
) {
    WARM("warm", "Warm", "😊", 1.04f, 0.96f),
    EXCITED("excited", "Excited", "🔥", 1.22f, 1.15f),
    CALM("calm", "Calm", "🌙", 0.90f, 0.82f),
    DRAMATIC("dramatic", "Dramatic", "🎭", 0.84f, 0.86f),
    STORYTELLER("storyteller", "Storyteller", "📖", 0.98f, 0.90f),
    NEWS("news", "News Anchor", "🎙️", 1.00f, 1.08f)
}

enum class ComputerStepStatus {
    PENDING,
    AWAITING_APPROVAL,
    DONE,
    SKIPPED,
    MANUAL_SCRIPT
}

data class ComputerGeneratedArtifact(
    val fileName: String,
    val folder: String,
    val content: String
)

data class ComputerActionStep(
    val index: Int,
    val action: String,
    val target: String,
    val details: String,
    val needsApproval: Boolean,
    val sensitivityReason: String = "",
    val executableOnDevice: Boolean = false
)

data class ComputerActionPlan(
    val summary: String,
    val targetOs: String,
    val safetyNote: String,
    val screenAnalysis: String = "",
    val riskLevel: String = "LOW",
    val suggestedUrl: String = "",
    val generatedArtifact: ComputerGeneratedArtifact? = null,
    val steps: List<ComputerActionStep>,
    val scriptLanguage: String,
    val automationScript: String
)

data class ComputerUseStarter(
    val label: String,
    val goal: String,
    val targetOs: String
)

val COMPUTER_USE_STARTERS: List<ComputerUseStarter> = listOf(
    ComputerUseStarter(
        label = "🌐 HTML website & browser",
        goal = "Create a modern responsive HTML portfolio website with dark mode toggle, save it to websites/portfolio.html, and open it in my browser.",
        targetOs = "Browser"
    ),
    ComputerUseStarter(
        label = "📄 Create project doc",
        goal = "Create a clean Markdown project roadmap document with milestones and checklist, and save it to docs/roadmap.md.",
        targetOs = "Android"
    ),
    ComputerUseStarter(
        label = "🔍 Search web info",
        goal = "Search Google for the latest C++23 features and summarize the top resources in a browser tab.",
        targetOs = "Browser"
    ),
    ComputerUseStarter(
        label = "📂 Organize workspace",
        goal = "Organize my project into websites, code, docs, and scripts folders and write a starter README explaining each folder.",
        targetOs = "Android"
    ),
    ComputerUseStarter(
        label = "💻 Coding app workflow",
        goal = "Open VS Code, create a Python FastAPI starter folder, switch to terminal, run the server, and verify localhost:8000 in the browser.",
        targetOs = "Windows"
    ),
    ComputerUseStarter(
        label = "🔒 Email draft (asks first)",
        goal = "Draft a polite follow-up email to my team about tomorrow's demo and ask my permission before sending the message.",
        targetOs = "Browser"
    )
)

sealed interface SurgicalImageEditUiState {
    data object Idle : SurgicalImageEditUiState
    data object Loading : SurgicalImageEditUiState
    data class Success(val resultPath: String) : SurgicalImageEditUiState
    data class Error(val message: String) : SurgicalImageEditUiState
}

sealed interface ComputerUseUiState {
    data object Idle : ComputerUseUiState
    data object Loading : ComputerUseUiState
    data class Success(val plan: ComputerActionPlan) : ComputerUseUiState
    data class Error(val message: String) : ComputerUseUiState
}

