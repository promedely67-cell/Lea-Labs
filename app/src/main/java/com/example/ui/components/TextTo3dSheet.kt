package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.DEFAULT_3D_STARTERS
import com.example.data.model.Export3dFormat
import com.example.data.model.LightingPreset
import com.example.data.model.MATERIAL_COLOR_SWATCHES
import com.example.data.model.MaterialFinish
import com.example.data.model.Model3dCategory
import com.example.data.model.Scene3d
import com.example.data.model.TextTo3dUiState
import com.example.data.three.MeshBuilderAndExporter

private enum class Studio3dTab(val label: String, val icon: ImageVector) {
    BUILD("Build", Icons.Rounded.AutoAwesome),
    MATERIALS("Material", Icons.Rounded.Palette),
    LIGHTING("Light", Icons.Rounded.LightMode),
    EXPORT("Export", Icons.Rounded.Download)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextTo3dSheet(
    uiState: TextTo3dUiState,
    currentScene: Scene3d?,
    isExporting: Boolean,
    lastExportStatus: String?,
    onGenerate: (prompt: String, category: Model3dCategory) -> Unit,
    onEditModel: (instruction: String) -> Unit,
    onImportObj: () -> Unit,
    onUpdateMaterial: (partId: String?, finish: MaterialFinish?, colorHex: String?, roughness: Float?, metalness: Float?, emissive: Float?) -> Unit,
    onExport: (Export3dFormat) -> Unit,
    onShareToChat: (Scene3d) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableStateOf(Studio3dTab.BUILD) }
    var selectedCategory by remember { mutableStateOf(Model3dCategory.VEHICLE) }
    var promptDraft by remember { mutableStateOf("") }
    var editDraft by remember { mutableStateOf("") }
    var selectedPartId by remember(currentScene?.name) { mutableStateOf<String?>(null) }

    // Live viewer & lighting controls (applied instantly without reloading WebView or resetting orbit!)
    var lightingPreset by remember { mutableStateOf(LightingPreset.STUDIO) }
    var lightIntensity by remember { mutableFloatStateOf(LightingPreset.STUDIO.defaultIntensity) }
    var ambientStrength by remember { mutableFloatStateOf(LightingPreset.STUDIO.defaultAmbient) }
    var autoRotate by remember { mutableStateOf(true) }
    var wireframe by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var showShadow by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val isLoading = uiState is TextTo3dUiState.Loading
    val partCount = currentScene?.parts?.size ?: 0
    val triCount = remember(currentScene) {
        currentScene?.let { MeshBuilderAndExporter.countTotalTriangles(it) } ?: 0
    }

    val payloadJson = remember(
        currentScene,
        lightingPreset,
        lightIntensity,
        ambientStrength,
        wireframe,
        autoRotate,
        showGrid,
        showShadow,
        selectedPartId
    ) {
        Viewer3dHtmlBuilder.buildScenePayloadJson(
            scene = currentScene,
            lighting = lightingPreset,
            lightIntensity = lightIntensity,
            ambientStrength = ambientStrength,
            wireframe = wireframe,
            autoRotate = autoRotate,
            showGrid = showGrid,
            showShadow = showShadow,
            selectedPartId = selectedPartId
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ViewInAr,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.studio_3d_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (currentScene != null) {
                                "${currentScene.name} · ${if (partCount > 0) "$partCount parts · " else ""}$triCount tris"
                            } else {
                                stringResource(R.string.studio_3d_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("studio_3d_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_drawer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive 3D Viewport
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Offline3dWebView(
                        payloadJson = payloadJson,
                        onWebViewReady = { webViewRef = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                    )

                    // Empty overlay prompt hint when no scene yet
                    if (currentScene == null && !isLoading) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewInAr,
                                contentDescription = null,
                                tint = if (lightingPreset.isDarkBg) Color.White.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = stringResource(R.string.studio_3d_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (lightingPreset.isDarkBg) Color.White.copy(alpha = 0.8f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Loading overlay
                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = (uiState as TextTo3dUiState.Loading).status,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Floating top-right viewport controls
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ViewportToggleIcon(
                            icon = Icons.Rounded.RotateRight,
                            contentDescription = "Toggle auto-rotate",
                            active = autoRotate,
                            onClick = { autoRotate = !autoRotate },
                            testTag = "studio_3d_autorotate_button"
                        )
                        ViewportToggleIcon(
                            icon = Icons.Rounded.Grid4x4,
                            contentDescription = "Toggle wireframe",
                            active = wireframe,
                            onClick = { wireframe = !wireframe },
                            testTag = "studio_3d_wireframe_button"
                        )
                        ViewportToggleIcon(
                            icon = Icons.Rounded.GridOn,
                            contentDescription = "Toggle grid",
                            active = showGrid,
                            onClick = { showGrid = !showGrid },
                            testTag = "studio_3d_grid_button"
                        )
                        ViewportToggleIcon(
                            icon = Icons.Rounded.CenterFocusStrong,
                            contentDescription = "Reset camera",
                            active = false,
                            onClick = {
                                webViewRef?.evaluateJavascript("window.velaResetCamera && window.velaResetCamera();", null)
                            },
                            testTag = "studio_3d_reset_button"
                        )
                    }

                    // Compact zoom controls bottom-right
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ViewportToggleIcon(
                            icon = Icons.Rounded.ZoomOut,
                            contentDescription = "Zoom out",
                            active = false,
                            onClick = {
                                webViewRef?.evaluateJavascript("window.velaZoom && window.velaZoom(0.9);", null)
                            },
                            testTag = "studio_3d_zoom_out_button"
                        )
                        ViewportToggleIcon(
                            icon = Icons.Rounded.ZoomIn,
                            contentDescription = "Zoom in",
                            active = false,
                            onClick = {
                                webViewRef?.evaluateJavascript("window.velaZoom && window.velaZoom(-0.9);", null)
                            },
                            testTag = "studio_3d_zoom_in_button"
                        )
                    }
                }
            }

            if (uiState is TextTo3dUiState.Error) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Studio tabs: Build | Material | Light | Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Studio3dTab.entries.forEach { tab ->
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
                            .testTag("studio_3d_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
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
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Tab Content Area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    Studio3dTab.BUILD -> BuildTabContent(
                        selectedCategory = selectedCategory,
                        promptDraft = promptDraft,
                        editDraft = editDraft,
                        currentScene = currentScene,
                        isLoading = isLoading,
                        onSelectCategory = { selectedCategory = it },
                        onPromptChange = { promptDraft = it },
                        onEditDraftChange = { editDraft = it },
                        onSelectStarter = { starter ->
                            selectedCategory = starter.category
                            promptDraft = starter.prompt
                        },
                        onGenerate = {
                            if (promptDraft.isNotBlank()) {
                                onGenerate(promptDraft, selectedCategory)
                            }
                        },
                        onEditModel = {
                            if (editDraft.isNotBlank()) {
                                onEditModel(editDraft)
                                editDraft = ""
                            }
                        },
                        onImportObj = onImportObj
                    )

                    Studio3dTab.MATERIALS -> MaterialsTabContent(
                        currentScene = currentScene,
                        selectedPartId = selectedPartId,
                        onSelectPart = { selectedPartId = it },
                        onUpdateMaterial = onUpdateMaterial
                    )

                    Studio3dTab.LIGHTING -> LightingTabContent(
                        lightingPreset = lightingPreset,
                        lightIntensity = lightIntensity,
                        ambientStrength = ambientStrength,
                        showShadow = showShadow,
                        showGrid = showGrid,
                        onSelectPreset = { preset ->
                            lightingPreset = preset
                            lightIntensity = preset.defaultIntensity
                            ambientStrength = preset.defaultAmbient
                        },
                        onIntensityChange = { lightIntensity = it },
                        onAmbientChange = { ambientStrength = it },
                        onToggleShadow = { showShadow = it },
                        onToggleGrid = { showGrid = it }
                    )

                    Studio3dTab.EXPORT -> ExportTabContent(
                        currentScene = currentScene,
                        isExporting = isExporting,
                        lastExportStatus = lastExportStatus,
                        onExport = onExport,
                        onImportObj = onImportObj,
                        onShareToChat = onShareToChat
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewportToggleIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary
        else Color.Black.copy(alpha = 0.50f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BuildTabContent(
    selectedCategory: Model3dCategory,
    promptDraft: String,
    editDraft: String,
    currentScene: Scene3d?,
    isLoading: Boolean,
    onSelectCategory: (Model3dCategory) -> Unit,
    onPromptChange: (String) -> Unit,
    onEditDraftChange: (String) -> Unit,
    onSelectStarter: (com.example.data.model.Starter3dIdea) -> Unit,
    onGenerate: () -> Unit,
    onEditModel: () -> Unit,
    onImportObj: () -> Unit
) {
    Text(
        text = stringResource(R.string.studio_3d_category_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Model3dCategory.entries) { cat ->
            FilterChip(
                selected = cat == selectedCategory,
                onClick = { onSelectCategory(cat) },
                label = { Text("${cat.emoji} ${cat.label}") },
                modifier = Modifier.testTag("studio_3d_cat_${cat.id}")
            )
        }
    }

    OutlinedTextField(
        value = promptDraft,
        onValueChange = onPromptChange,
        label = { Text(stringResource(R.string.studio_3d_prompt_label)) },
        placeholder = { Text(stringResource(R.string.studio_3d_prompt_hint)) },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_3d_prompt_input")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onGenerate,
            enabled = promptDraft.isNotBlank() && !isLoading,
            modifier = Modifier
                .weight(1f)
                .testTag("studio_3d_generate_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.studio_3d_generate_btn))
        }
        OutlinedButton(
            onClick = onImportObj,
            enabled = !isLoading,
            modifier = Modifier.testTag("studio_3d_import_obj_button")
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.studio_3d_import_obj))
        }
    }

    if (currentScene != null) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.studio_3d_edit_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = onEditDraftChange,
                    placeholder = { Text(stringResource(R.string.studio_3d_edit_hint)) },
                    minLines = 1,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_3d_edit_input")
                )
                Button(
                    onClick = onEditModel,
                    enabled = editDraft.isNotBlank() && !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_3d_apply_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.studio_3d_apply_edit_btn))
                }
            }
        }
    }

    Text(
        text = stringResource(R.string.studio_3d_starters_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(DEFAULT_3D_STARTERS) { idea ->
            Surface(
                onClick = { onSelectStarter(idea) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "${idea.category.emoji} ${idea.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun MaterialsTabContent(
    currentScene: Scene3d?,
    selectedPartId: String?,
    onSelectPart: (String?) -> Unit,
    onUpdateMaterial: (String?, MaterialFinish?, String?, Float?, Float?, Float?) -> Unit
) {
    if (currentScene == null) {
        Text(
            text = stringResource(R.string.studio_3d_need_model_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val activePart = currentScene.parts.firstOrNull { it.id == selectedPartId }
    val activeFinish = activePart?.material ?: currentScene.parts.firstOrNull()?.material
        ?: currentScene.importedMesh?.material ?: MaterialFinish.GLOSSY
    val activeHex = activePart?.colorHex ?: currentScene.parts.firstOrNull()?.colorHex
        ?: currentScene.importedMesh?.colorHex ?: "#00E5FF"
    val activeRough = activePart?.roughness ?: currentScene.parts.firstOrNull()?.roughness
        ?: currentScene.importedMesh?.roughness ?: activeFinish.defaultRoughness
    val activeMetal = activePart?.metalness ?: currentScene.parts.firstOrNull()?.metalness
        ?: currentScene.importedMesh?.metalness ?: activeFinish.defaultMetalness
    val activeEmissive = activePart?.emissiveIntensity ?: currentScene.parts.firstOrNull()?.emissiveIntensity
        ?: currentScene.importedMesh?.emissiveIntensity ?: activeFinish.defaultEmissive

    if (currentScene.parts.isNotEmpty()) {
        Text(
            text = stringResource(R.string.studio_3d_target_part),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedPartId == null,
                    onClick = { onSelectPart(null) },
                    label = { Text("All Parts") }
                )
            }
            items(currentScene.parts, key = { it.id }) { part ->
                FilterChip(
                    selected = selectedPartId == part.id,
                    onClick = { onSelectPart(part.id) },
                    label = { Text(part.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    }

    Text(
        text = stringResource(R.string.studio_3d_finish_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(MaterialFinish.entries) { finish ->
            FilterChip(
                selected = finish == activeFinish,
                onClick = {
                    onUpdateMaterial(
                        selectedPartId,
                        finish,
                        null,
                        finish.defaultRoughness,
                        finish.defaultMetalness,
                        finish.defaultEmissive
                    )
                },
                label = { Text(finish.label) },
                modifier = Modifier.testTag("studio_3d_mat_${finish.id}")
            )
        }
    }

    Text(
        text = stringResource(R.string.studio_3d_color_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(MATERIAL_COLOR_SWATCHES) { hex ->
            val swatchColor = remember(hex) {
                runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(Color.Cyan)
            }
            val isSelected = hex.equals(activeHex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable {
                        onUpdateMaterial(selectedPartId, null, hex, null, null, null)
                    }
            )
        }
    }

    LabeledSlider(
        label = "Roughness",
        value = activeRough,
        onValueChange = { onUpdateMaterial(selectedPartId, null, null, it, null, null) }
    )
    LabeledSlider(
        label = "Metalness",
        value = activeMetal,
        onValueChange = { onUpdateMaterial(selectedPartId, null, null, null, it, null) }
    )
    LabeledSlider(
        label = "Neon Glow",
        value = activeEmissive,
        onValueChange = { onUpdateMaterial(selectedPartId, null, null, null, null, it) }
    )
}

@Composable
private fun LightingTabContent(
    lightingPreset: LightingPreset,
    lightIntensity: Float,
    ambientStrength: Float,
    showShadow: Boolean,
    showGrid: Boolean,
    onSelectPreset: (LightingPreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onAmbientChange: (Float) -> Unit,
    onToggleShadow: (Boolean) -> Unit,
    onToggleGrid: (Boolean) -> Unit
) {
    Text(
        text = stringResource(R.string.studio_3d_lighting_presets),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(LightingPreset.entries) { preset ->
            FilterChip(
                selected = preset == lightingPreset,
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("studio_3d_light_${preset.id}")
            )
        }
    }

    LabeledSlider(
        label = "Key Light Intensity",
        value = lightIntensity,
        range = 0.2f..1.8f,
        onValueChange = onIntensityChange
    )
    LabeledSlider(
        label = "Ambient Fill",
        value = ambientStrength,
        range = 0.05f..0.75f,
        onValueChange = onAmbientChange
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Floor Contact Shadow", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = showShadow, onCheckedChange = onToggleShadow)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Perspective Floor Grid", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = showGrid, onCheckedChange = onToggleGrid)
    }
}

@Composable
private fun ExportTabContent(
    currentScene: Scene3d?,
    isExporting: Boolean,
    lastExportStatus: String?,
    onExport: (Export3dFormat) -> Unit,
    onImportObj: () -> Unit,
    onShareToChat: (Scene3d) -> Unit
) {
    if (currentScene == null) {
        Text(
            text = stringResource(R.string.studio_3d_need_model_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(onClick = onImportObj, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Import Existing .OBJ File")
        }
        return
    }

    Text(
        text = stringResource(R.string.studio_3d_export_title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )

    Export3dFormat.entries.forEach { format ->
        Surface(
            onClick = { if (!isExporting) onExport(format) },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_3d_export_${format.ext}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Export .${format.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = format.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isExporting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Export ${format.label}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (!lastExportStatus.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = lastExportStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }
    }

    OutlinedButton(
        onClick = { onShareToChat(currentScene) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_3d_send_chat_button")
    ) {
        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.studio_3d_send_chat_btn))
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = String.format(java.util.Locale.US, "%.2f", value),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun Offline3dWebView(
    payloadJson: String,
    onWebViewReady: (WebView) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialHtml = remember {
        Viewer3dHtmlBuilder.buildHtml(payloadJson)
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase()
                        return scheme != "about" && scheme != "data"
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        (view?.tag as? String)?.let { latest ->
                            view.evaluateJavascript(
                                "window.velaApplyState && window.velaApplyState($latest);",
                                null
                            )
                        }
                    }
                }
                tag = payloadJson
                loadDataWithBaseURL(null, initialHtml, "text/html", "UTF-8", null)
                onWebViewReady(this)
            }
        },
        update = { webView ->
            if (webView.tag != payloadJson) {
                webView.tag = payloadJson
                webView.evaluateJavascript(
                    "window.velaApplyState && window.velaApplyState($payloadJson);",
                    null
                )
            }
        }
    )
}
