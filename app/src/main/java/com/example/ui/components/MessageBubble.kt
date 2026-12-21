package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.remember
import com.example.R
import com.example.data.model.AppExportFormat
import com.example.data.model.ChatMessageItem
import com.example.data.model.ExtractedBuiltApp
import com.example.data.model.buildCombinedWebPreviewIfMultiBlock
import com.example.data.model.extractBuildableAppInfo
import com.example.data.model.hasCodeFenceStarted

@Composable
fun MessageRow(
    message: ChatMessageItem,
    isStreaming: Boolean,
    loadingStatus: String?,
    isLastAssistant: Boolean,
    canRegenerate: Boolean,
    isSpeakingThis: Boolean,
    isStreamingBuild: Boolean = false,
    onCopyText: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onOpenBuiltApp: (ExtractedBuiltApp, Long) -> Unit = { _, _ -> },
    onPinBuiltApp: (ExtractedBuiltApp, Long) -> Unit = { _, _ -> },
    onDownloadBuiltApp: (ExtractedBuiltApp, Long, AppExportFormat) -> Unit = { _, _, _ -> },
    onOpenMyApps: () -> Unit = {},
    onViewAppCode: (String, String) -> Unit = { _, _ -> },
    onShareText: (String) -> Unit,
    onToggleSpeak: (ChatMessageItem) -> Unit,
    onEditUserMessage: (ChatMessageItem) -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (message.isUser) {
        UserMessageBubble(
            message = message,
            canEdit = canRegenerate && message.text.isNotBlank(),
            onEdit = { onEditUserMessage(message) },
            modifier = modifier
        )
    } else {
        AssistantMessageBlock(
            message = message,
            isStreaming = isStreaming,
            loadingStatus = loadingStatus,
            isLastAssistant = isLastAssistant,
            canRegenerate = canRegenerate,
            isSpeakingThis = isSpeakingThis,
            isStreamingBuild = isStreamingBuild,
            onCopyText = onCopyText,
            onCopyCode = onCopyCode,
            onPreviewHtml = onPreviewHtml,
            onOpenBuiltApp = { app -> onOpenBuiltApp(app, message.id) },
            onPinBuiltApp = { app -> onPinBuiltApp(app, message.id) },
            onDownloadBuiltApp = { app, fmt -> onDownloadBuiltApp(app, message.id, fmt) },
            onOpenMyApps = onOpenMyApps,
            onViewAppCode = onViewAppCode,
            onShareText = onShareText,
            onToggleSpeak = { onToggleSpeak(message) },
            onRegenerate = onRegenerate,
            modifier = modifier
        )
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessageItem,
    canEdit: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        if (!message.imagePath.isNullOrBlank()) {
            LocalFileImage(
                path = message.imagePath,
                contentDescription = stringResource(R.string.cd_attached_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(bottom = if (message.text.isNotBlank()) 6.dp else 0.dp)
                    .widthIn(max = 240.dp)
                    .heightIn(min = 120.dp, max = 220.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(18.dp)
                    )
            )
        }
        if (message.text.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (canEdit) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_message_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 6.dp
                    ),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    message: ChatMessageItem,
    isStreaming: Boolean,
    loadingStatus: String?,
    isLastAssistant: Boolean,
    canRegenerate: Boolean,
    isSpeakingThis: Boolean,
    isStreamingBuild: Boolean,
    onCopyText: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onOpenBuiltApp: (ExtractedBuiltApp) -> Unit,
    onPinBuiltApp: (ExtractedBuiltApp) -> Unit,
    onDownloadBuiltApp: (ExtractedBuiltApp, AppExportFormat) -> Unit,
    onOpenMyApps: () -> Unit,
    onViewAppCode: (String, String) -> Unit,
    onShareText: (String) -> Unit,
    onToggleSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_vela_avatar),
                contentDescription = stringResource(R.string.cd_vela_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
            )
            Text(
                text = "Asklea",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!message.modelLabel.isNullOrBlank() && !message.isError && message.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = message.modelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(start = 38.dp)) {
            when {
                message.isError -> {
                    ErrorResponseCard(
                        message = message.text,
                        onRetry = if (isLastAssistant) onRegenerate else null
                    )
                }

                message.text.isBlank() && loadingStatus != null -> {
                    ThinkingPulseRow(label = loadingStatus)
                }

                else -> {
                    val extractedApp = remember(message.text, isStreaming) {
                        if (!isStreaming) extractBuildableAppInfo(message.text) else null
                    }
                    val hideStreamingCode = isStreaming && (isStreamingBuild || hasCodeFenceStarted(message.text)) &&
                        (isStreamingBuild || message.text.contains("<html", ignoreCase = true) || message.text.contains("<!doctype", ignoreCase = true))

                    if (hideStreamingCode) {
                        BuildingAppCard()
                    } else if (extractedApp != null) {
                        BuiltAppCard(
                            app = extractedApp,
                            onOpenApp = { onOpenBuiltApp(extractedApp) },
                            onOpenMyApps = onOpenMyApps,
                            onPinShortcut = { onPinBuiltApp(extractedApp) },
                            onDownload = { format -> onDownloadBuiltApp(extractedApp, format) },
                            onViewCode = { onViewAppCode(extractedApp.name, extractedApp.htmlCode) }
                        )
                    } else {
                        SelectionContainer {
                            MarkdownText(
                                markdown = message.text,
                                textColor = MaterialTheme.colorScheme.onBackground,
                                onCopyCode = onCopyCode,
                                onPreviewHtml = onPreviewHtml
                            )
                        }
                    }
                    if (isStreaming && !hideStreamingCode) {
                        Spacer(modifier = Modifier.height(6.dp))
                        StreamingCursor()
                    } else if (!isStreaming && message.text.isNotBlank()) {
                        val combinedWebHtml = if (extractedApp == null) {
                            remember(message.text) { buildCombinedWebPreviewIfMultiBlock(message.text) }
                        } else null
                        if (combinedWebHtml != null) {
                            Surface(
                                onClick = { onPreviewHtml(combinedWebHtml) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("preview_combined_web_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_preview_html),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.action_preview_combined),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onCopyText(message.text) },
                                modifier = Modifier.testTag("copy_response_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_message),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleSpeak,
                                modifier = Modifier.testTag("speak_response_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeakingThis) Icons.Rounded.StopCircle
                                    else Icons.Rounded.VolumeUp,
                                    contentDescription = stringResource(
                                        if (isSpeakingThis) R.string.cd_stop_reading
                                        else R.string.cd_read_aloud
                                    ),
                                    tint = if (isSpeakingThis) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onShareText(message.text) },
                                modifier = Modifier.testTag("share_response_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.cd_share_message),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (isLastAssistant && canRegenerate) {
                                IconButton(
                                    onClick = onRegenerate,
                                    modifier = Modifier.testTag("regenerate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_regenerate),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingPulseRow(label: String) {
    val transition = rememberInfiniteTransition(label = "thinking_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StreamingCursor() {
    val transition = rememberInfiniteTransition(label = "cursor_blink")
    val alpha by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )
    Box(
        modifier = Modifier
            .size(width = 8.dp, height = 16.dp)
            .alpha(alpha)
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.primary)
    )
}

@Composable
private fun ErrorResponseCard(
    message: String,
    onRetry: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onRetry,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.testTag("retry_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}
