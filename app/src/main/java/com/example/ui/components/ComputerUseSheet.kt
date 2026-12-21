package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.COMPUTER_USE_STARTERS
import com.example.data.model.ComputerActionPlan
import com.example.data.model.ComputerActionStep
import com.example.data.model.ComputerGeneratedArtifact
import com.example.data.model.ComputerStepStatus
import com.example.data.model.ComputerUseUiState
import com.example.data.workspace.WorkspaceEntry
import com.example.ui.theme.CodeHeaderDark
import com.example.ui.theme.CodeHeaderLight
import com.example.ui.theme.CodeSurfaceDark
import com.example.ui.theme.CodeSurfaceLight
import com.example.ui.theme.CodeTextDark
import com.example.ui.theme.CodeTextLight
import com.example.ui.theme.MonoFontFamily

private val TARGET_OS_LIST = listOf("Browser", "Android", "Windows", "macOS", "Linux")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComputerUseSheet(
    screenshotPath: String?,
    planState: ComputerUseUiState,
    workspaceEntries: List<WorkspaceEntry>,
    stepStatuses: Map<Int, ComputerStepStatus>,
    lastArtifactEntry: WorkspaceEntry?,
    onPickScreenshot: () -> Unit,
    onCaptureScreenPhoto: () -> Unit,
    onClearScreenshot: () -> Unit,
    onGeneratePlan: (goal: String, targetOs: String) -> Unit,
    onSaveArtifact: (ComputerGeneratedArtifact, onSaved: ((WorkspaceEntry) -> Unit)?) -> Unit,
    onExecuteStep: (ComputerActionStep, ComputerActionPlan) -> Unit,
    onUpdateStepStatus: (stepIndex: Int, ComputerStepStatus) -> Unit,
    onRunSafeSteps: (ComputerActionPlan) -> Unit,
    onOpenUrl: (String) -> Unit,
    onPreviewHtmlCode: (String) -> Unit,
    onPreviewWorkspaceHtml: (String) -> Unit,
    onOpenWorkspaceInBrowser: (String) -> Unit,
    onShareWorkspaceFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onSaveWorkspaceFile: (folder: String, fileName: String, content: String) -> Unit,
    onReadWorkspaceFile: (relativePath: String, onLoaded: (String) -> Unit) -> Unit,
    onMoveWorkspaceFile: (relativePath: String, targetFolder: String) -> Unit,
    onDeleteWorkspaceEntry: (relativePath: String) -> Unit,
    onExportWorkspaceFile: (relativePath: String) -> Unit,
    onCopyScript: (String) -> Unit,
    onSaveScriptToWorkspace: (language: String, script: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) }
    var goal by remember { mutableStateOf("") }
    var targetOs by remember { mutableStateOf("Browser") }
    var approvalRequest by remember { mutableStateOf<Pair<ComputerActionStep, ComputerActionPlan>?>(null) }

    val isLoading = planState is ComputerUseUiState.Loading
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(top = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.computer_use_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.computer_use_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_computer_use_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_drawer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val tabs = listOf(
                stringResource(R.string.computer_use_tab_agent) to Icons.Rounded.Computer,
                "${stringResource(R.string.computer_use_tab_workspace)} (${workspaceEntries.count { !it.isDirectory }})" to Icons.Rounded.Folder,
                stringResource(R.string.computer_use_tab_script) to Icons.Rounded.Code
            )
            PrimaryTabRow(selectedTabIndex = activeTab) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("computer_use_tab_$idx")
                    )
                }
            }

            // Tab Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> AgentTabContent(
                        goal = goal,
                        onGoalChange = { goal = it },
                        targetOs = targetOs,
                        onSelectTargetOs = { targetOs = it },
                        screenshotPath = screenshotPath,
                        isLoading = isLoading,
                        planState = planState,
                        stepStatuses = stepStatuses,
                        lastArtifactEntry = lastArtifactEntry,
                        onPickScreenshot = onPickScreenshot,
                        onCaptureScreenPhoto = onCaptureScreenPhoto,
                        onClearScreenshot = onClearScreenshot,
                        onSaveArtifact = onSaveArtifact,
                        onPreviewHtmlCode = onPreviewHtmlCode,
                        onOpenWorkspaceInBrowser = onOpenWorkspaceInBrowser,
                        onOpenUrl = onOpenUrl,
                        onRunSafeSteps = onRunSafeSteps,
                        onStepActionClick = { step, plan ->
                            if (step.needsApproval) {
                                approvalRequest = step to plan
                            } else {
                                onExecuteStep(step, plan)
                            }
                        }
                    )

                    1 -> ComputerUseWorkspaceTab(
                        entries = workspaceEntries,
                        onCreateFolder = onCreateFolder,
                        onSaveFile = onSaveWorkspaceFile,
                        onReadFile = onReadWorkspaceFile,
                        onMoveFile = onMoveWorkspaceFile,
                        onDeleteEntry = onDeleteWorkspaceEntry,
                        onExportFile = onExportWorkspaceFile,
                        onPreviewHtml = onPreviewWorkspaceHtml,
                        onOpenInBrowser = onOpenWorkspaceInBrowser,
                        onShareFile = onShareWorkspaceFile
                    )

                    2 -> ScriptTabContent(
                        planState = planState,
                        isDark = isDark,
                        onCopyScript = onCopyScript,
                        onSaveScript = onSaveScriptToWorkspace,
                        onOpenWorkspace = { activeTab = 1 }
                    )
                }
            }

            if (activeTab == 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { onGeneratePlan(goal, targetOs) },
                        enabled = !isLoading && goal.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("computer_use_submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Computer,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.computer_use_generate),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }

    // Mandatory Permission Approval Gate for every sensitive action
    approvalRequest?.let { (step, plan) ->
        AlertDialog(
            onDismissRequest = { approvalRequest = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.computer_use_approval_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${step.action} · ${step.target}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = step.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (step.sensitivityReason.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = step.sensitivityReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        approvalRequest = null
                        onExecuteStep(step, plan)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("computer_use_allow_once_button")
                ) {
                    Text(stringResource(R.string.computer_use_allow_once))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        approvalRequest = null
                        onUpdateStepStatus(step.index, ComputerStepStatus.SKIPPED)
                    },
                    modifier = Modifier.testTag("computer_use_skip_button")
                ) {
                    Text(stringResource(R.string.computer_use_skip))
                }
            }
        )
    }
}

@Composable
private fun AgentTabContent(
    goal: String,
    onGoalChange: (String) -> Unit,
    targetOs: String,
    onSelectTargetOs: (String) -> Unit,
    screenshotPath: String?,
    isLoading: Boolean,
    planState: ComputerUseUiState,
    stepStatuses: Map<Int, ComputerStepStatus>,
    lastArtifactEntry: WorkspaceEntry?,
    onPickScreenshot: () -> Unit,
    onCaptureScreenPhoto: () -> Unit,
    onClearScreenshot: () -> Unit,
    onSaveArtifact: (ComputerGeneratedArtifact, onSaved: ((WorkspaceEntry) -> Unit)?) -> Unit,
    onPreviewHtmlCode: (String) -> Unit,
    onOpenWorkspaceInBrowser: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onRunSafeSteps: (ComputerActionPlan) -> Unit,
    onStepActionClick: (ComputerActionStep, ComputerActionPlan) -> Unit
) {
    // Safety policy badge
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.computer_use_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }

    // Target platform chips
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(TARGET_OS_LIST) { os ->
            val active = os == targetOs
            Surface(
                onClick = { onSelectTargetOs(os) },
                shape = RoundedCornerShape(10.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = os,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    // Starter workflow ideas
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(COMPUTER_USE_STARTERS) { starter ->
            Surface(
                onClick = {
                    onGoalChange(starter.goal)
                    onSelectTargetOs(starter.targetOs)
                },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = starter.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }

    OutlinedTextField(
        value = goal,
        onValueChange = onGoalChange,
        placeholder = { Text(stringResource(R.string.computer_use_goal_hint)) },
        minLines = 2,
        maxLines = 4,
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("computer_use_goal_input")
    )

    // Screenshot / Camera Vision row
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onPickScreenshot,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (screenshotPath == null) "Screenshot" else "Attached")
        }
        OutlinedButton(
            onClick = onCaptureScreenPhoto,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Snap")
        }
        if (screenshotPath != null && !isLoading) {
            Surface(
                onClick = onClearScreenshot,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Remove",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }

    when (planState) {
        is ComputerUseUiState.Idle -> Unit

        is ComputerUseUiState.Loading -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                Spacer(Modifier.width(10.dp))
                Text("Planning safe workflow & building files…", style = MaterialTheme.typography.bodyMedium)
            }
        }

        is ComputerUseUiState.Error -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = planState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        is ComputerUseUiState.Success -> {
            val plan = planState.plan
            val riskColor = when (plan.riskLevel.uppercase()) {
                "HIGH" -> MaterialTheme.colorScheme.errorContainer
                "MEDIUM" -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            val riskTextColor = when (plan.riskLevel.uppercase()) {
                "HIGH" -> MaterialTheme.colorScheme.onErrorContainer
                "MEDIUM" -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = plan.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(shape = RoundedCornerShape(8.dp), color = riskColor) {
                    Text(
                        text = "${plan.riskLevel.uppercase()} RISK",
                        style = MaterialTheme.typography.labelSmall,
                        color = riskTextColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (plan.screenAnalysis.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Screen Understanding",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = plan.screenAnalysis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            plan.generatedArtifact?.let { artifact ->
                val isHtml = artifact.fileName.endsWith(".html", true) || artifact.fileName.endsWith(".htm", true)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ready File: ${if (artifact.folder.isNotBlank()) "${artifact.folder}/" else ""}${artifact.fileName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onSaveArtifact(artifact, null) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("computer_use_save_artifact_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.computer_use_save_file))
                            }
                            if (isHtml) {
                                OutlinedButton(
                                    onClick = { onPreviewHtmlCode(artifact.content) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Preview")
                                }
                            }
                        }
                        if (lastArtifactEntry != null && lastArtifactEntry.isHtml) {
                            OutlinedButton(
                                onClick = { onOpenWorkspaceInBrowser(lastArtifactEntry.relativePath) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("computer_use_open_browser_button")
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.computer_use_open_browser))
                            }
                        }
                    }
                }
            }

            if (plan.suggestedUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { onOpenUrl(plan.suggestedUrl) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Open ${plan.suggestedUrl}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = { onRunSafeSteps(plan) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("computer_use_run_safe_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.computer_use_run_safe))
            }

            plan.steps.forEach { step ->
                val status = stepStatuses[step.index] ?: when {
                    step.needsApproval -> ComputerStepStatus.AWAITING_APPROVAL
                    !step.executableOnDevice -> ComputerStepStatus.MANUAL_SCRIPT
                    else -> ComputerStepStatus.PENDING
                }
                StepCard(
                    step = step,
                    status = status,
                    onActionClick = { onStepActionClick(step, plan) }
                )
            }
        }
    }
}

@Composable
private fun StepCard(
    step: ComputerActionStep,
    status: ComputerStepStatus,
    onActionClick: () -> Unit
) {
    val badgeText = when (status) {
        ComputerStepStatus.DONE -> "DONE"
        ComputerStepStatus.SKIPPED -> "SKIPPED"
        ComputerStepStatus.AWAITING_APPROVAL -> "NEEDS APPROVAL"
        ComputerStepStatus.MANUAL_SCRIPT -> "DESKTOP SCRIPT"
        ComputerStepStatus.PENDING -> "READY"
    }
    val badgeBg = when (status) {
        ComputerStepStatus.DONE -> MaterialTheme.colorScheme.primaryContainer
        ComputerStepStatus.AWAITING_APPROVAL -> MaterialTheme.colorScheme.errorContainer
        ComputerStepStatus.SKIPPED -> MaterialTheme.colorScheme.surfaceContainerHigh
        ComputerStepStatus.MANUAL_SCRIPT -> MaterialTheme.colorScheme.secondaryContainer
        ComputerStepStatus.PENDING -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeFg = when (status) {
        ComputerStepStatus.DONE -> MaterialTheme.colorScheme.onPrimaryContainer
        ComputerStepStatus.AWAITING_APPROVAL -> MaterialTheme.colorScheme.onErrorContainer
        ComputerStepStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
        ComputerStepStatus.MANUAL_SCRIPT -> MaterialTheme.colorScheme.onSecondaryContainer
        ComputerStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (step.needsApproval && status != ComputerStepStatus.DONE && status != ComputerStepStatus.SKIPPED) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${step.index}. ${step.action} · ${step.target}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = step.details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (step.executableOnDevice || step.needsApproval) {
                if (status != ComputerStepStatus.DONE && status != ComputerStepStatus.SKIPPED) {
                    OutlinedButton(
                        onClick = onActionClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("computer_use_step_btn_${step.index}")
                    ) {
                        Icon(
                            imageVector = if (step.needsApproval) Icons.Rounded.Security else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (step.needsApproval) "Review & Allow" else "Run Step")
                    }
                } else if (status == ComputerStepStatus.DONE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScriptTabContent(
    planState: ComputerUseUiState,
    isDark: Boolean,
    onCopyScript: (String) -> Unit,
    onSaveScript: (language: String, script: String) -> Unit,
    onOpenWorkspace: () -> Unit
) {
    val plan = (planState as? ComputerUseUiState.Success)?.plan
    if (plan == null || plan.automationScript.isBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Generate a workflow in the Agent tab to get a runnable Playwright, PyAutoGUI, Bash, or PowerShell script for desktop apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(18.dp)
            )
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { onCopyScript(plan.automationScript) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy")
        }
        OutlinedButton(
            onClick = {
                onSaveScript(plan.scriptLanguage, plan.automationScript)
                onOpenWorkspace()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save to scripts/")
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) CodeSurfaceDark else CodeSurfaceLight
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDark) CodeHeaderDark else CodeHeaderLight)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${plan.scriptLanguage.uppercase()} · ${plan.targetOs} Script",
                    style = MaterialTheme.typography.labelSmall,
                    color = (if (isDark) CodeTextDark else CodeTextLight).copy(alpha = 0.85f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = plan.automationScript,
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = if (isDark) CodeTextDark else CodeTextLight
                )
            }
        }
    }
}
