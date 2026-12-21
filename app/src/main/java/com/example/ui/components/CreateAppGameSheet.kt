package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LANGUAGE_COMBO_PRESETS
import com.example.data.model.SUPPORTED_LANGUAGES_BY_ID

private data class BuilderBlueprint(
    val id: String,
    val title: String,
    val emoji: String,
    val isGame: Boolean,
    val idea: String,
    val languageIds: List<String>,
    val playablePreview: Boolean
)

private val APP_BLUEPRINTS = listOf(
    BuilderBlueprint(
        id = "habit_app",
        title = "Habit Tracker",
        emoji = "✅",
        isGame = false,
        idea = "A sleek daily habit tracker with streak counters, progress rings, add/delete habits, and dark/light theme.",
        languageIds = listOf("html", "css", "javascript"),
        playablePreview = true
    ),
    BuilderBlueprint(
        id = "android_budget",
        title = "Expense App",
        emoji = "💸",
        isGame = false,
        idea = "A mobile expense & budget tracker with categories, monthly chart, local SQL storage, and add-entry form.",
        languageIds = listOf("kotlin", "xml", "sql"),
        playablePreview = false
    ),
    BuilderBlueprint(
        id = "ai_notes",
        title = "Smart Notes",
        emoji = "📝",
        isGame = false,
        idea = "A fast notes app with tags, instant search, Markdown preview, and a Python backend API connected to SQL.",
        languageIds = listOf("tsx", "css", "python", "sql"),
        playablePreview = false
    ),
    BuilderBlueprint(
        id = "pomodoro_web",
        title = "Focus Timer",
        emoji = "⏱️",
        isGame = false,
        idea = "An aesthetic Pomodoro focus timer with animated countdown ring, break modes, task checklist, and session counter.",
        languageIds = listOf("html", "css", "javascript"),
        playablePreview = true
    )
)

private val GAME_BLUEPRINTS = listOf(
    BuilderBlueprint(
        id = "space_shooter",
        title = "Space Shooter",
        emoji = "🚀",
        isGame = true,
        idea = "A neon arcade space shooter with moving starfield, waves of enemies, lasers, power-ups, score, lives, and mobile touch controls.",
        languageIds = listOf("html", "css", "javascript"),
        playablePreview = true
    ),
    BuilderBlueprint(
        id = "snake_remix",
        title = "Turbo Snake",
        emoji = "🐍",
        isGame = true,
        idea = "A glowing modern Snake game with smooth grid movement, combo fruits, speed boost, high score, and swipe/arrow controls.",
        languageIds = listOf("html", "css", "javascript"),
        playablePreview = true
    ),
    BuilderBlueprint(
        id = "cpp_dungeon",
        title = "C++ RPG Engine",
        emoji = "⚔️",
        isGame = true,
        idea = "A fast 2D roguelike dungeon game combining a C++ core combat engine with Lua level scripts and Python map generator.",
        languageIds = listOf("cpp", "lua", "python"),
        playablePreview = false
    ),
    BuilderBlueprint(
        id = "memory_quiz",
        title = "Memory Match",
        emoji = "🃏",
        isGame = true,
        idea = "A polished animated card-matching memory game with difficulty levels, move counter, timer, and win celebration.",
        languageIds = listOf("html", "css", "javascript"),
        playablePreview = true
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAppGameSheet(
    selectedLanguageIds: List<String>,
    onToggleLanguage: (String) -> Unit,
    onSelectCombo: (List<String>) -> Unit,
    onOpenAllLanguages: () -> Unit,
    onBuild: (
        isGame: Boolean,
        projectName: String,
        idea: String,
        languageIds: List<String>,
        playablePreview: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isGame by remember { mutableStateOf(false) }
    var projectName by remember { mutableStateOf("") }
    var ideaText by remember { mutableStateOf("") }
    var playablePreview by remember { mutableStateOf(true) }

    val blueprints = if (isGame) GAME_BLUEPRINTS else APP_BLUEPRINTS

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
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
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isGame) Icons.Rounded.SportsEsports else Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.create_app_game_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.create_app_game_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_create_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_drawer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Scrollable Studio Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // App vs Game selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TypeToggleCard(
                        title = stringResource(R.string.create_type_app),
                        icon = Icons.Rounded.PhoneAndroid,
                        selected = !isGame,
                        onClick = { isGame = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_type_app_button")
                    )
                    TypeToggleCard(
                        title = stringResource(R.string.create_type_game),
                        icon = Icons.Rounded.SportsEsports,
                        selected = isGame,
                        onClick = { isGame = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_type_game_button")
                    )
                }

                // Quick blueprints
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.create_templates_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(blueprints, key = { it.id }) { bp ->
                            Surface(
                                onClick = {
                                    projectName = bp.title
                                    ideaText = bp.idea
                                    playablePreview = bp.playablePreview
                                    onSelectCombo(bp.languageIds)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("blueprint_${bp.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = bp.emoji, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = bp.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Optional Project Name + Idea Input
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    placeholder = { Text(stringResource(R.string.create_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_project_name_input")
                )

                OutlinedTextField(
                    value = ideaText,
                    onValueChange = { ideaText = it },
                    placeholder = {
                        Text(
                            stringResource(
                                if (isGame) R.string.create_idea_game_hint
                                else R.string.create_idea_app_hint
                            )
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_project_idea_input")
                )

                // Output Mode (Playable Live Preview vs Multi-Language Full Project)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.create_output_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutputOptionCard(
                            label = stringResource(R.string.create_output_playable),
                            subtitle = "Run live in Canvas",
                            icon = Icons.Rounded.PlayArrow,
                            selected = playablePreview,
                            onClick = { playablePreview = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("output_playable_button")
                        )
                        OutputOptionCard(
                            label = stringResource(R.string.create_output_project),
                            subtitle = "Full multi-lang code",
                            icon = Icons.Rounded.ViewQuilt,
                            selected = !playablePreview,
                            onClick = { playablePreview = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("output_project_button")
                        )
                    }
                }

                // Combined Languages (from all 40)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selectedLanguageIds.isEmpty()) {
                                stringResource(R.string.create_stack_label).uppercase()
                            } else {
                                "${stringResource(R.string.create_stack_label).uppercase()} (${selectedLanguageIds.size})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onOpenAllLanguages,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_pick_40_languages_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.create_pick_from_40),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    if (selectedLanguageIds.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(selectedLanguageIds, key = { it }) { id ->
                                val lang = SUPPORTED_LANGUAGES_BY_ID[id] ?: return@items
                                Surface(
                                    onClick = { onToggleLanguage(id) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = lang.shortLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_remove_language),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LANGUAGE_COMBO_PRESETS, key = { "preset_${it.id}" }) { preset ->
                            Surface(
                                onClick = { onSelectCombo(preset.languageIds) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = preset.emoji, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Footer CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        onBuild(isGame, projectName, ideaText, selectedLanguageIds, playablePreview)
                        onDismiss()
                    },
                    enabled = ideaText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("create_submit_build_button")
                ) {
                    Icon(
                        imageVector = if (isGame) Icons.Rounded.SportsEsports else Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isGame) R.string.create_action_game
                            else R.string.create_action_app
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun TypeToggleCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OutputOptionCard(
    label: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
