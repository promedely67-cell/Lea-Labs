package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.workspace.WorkspaceEntry
import com.example.ui.theme.MonoFontFamily

@Composable
fun ComputerUseWorkspaceTab(
    entries: List<WorkspaceEntry>,
    onCreateFolder: (String) -> Unit,
    onSaveFile: (folder: String, fileName: String, content: String) -> Unit,
    onReadFile: (relativePath: String, onLoaded: (String) -> Unit) -> Unit,
    onMoveFile: (relativePath: String, targetFolder: String) -> Unit,
    onDeleteEntry: (relativePath: String) -> Unit,
    onExportFile: (relativePath: String) -> Unit,
    onPreviewHtml: (relativePath: String) -> Unit,
    onOpenInBrowser: (relativePath: String) -> Unit,
    onShareFile: (relativePath: String) -> Unit
) {
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    var showFileEditor by remember { mutableStateOf(false) }
    var editFolder by remember { mutableStateOf("websites") }
    var editFileName by remember { mutableStateOf("index.html") }
    var editContent by remember { mutableStateOf("") }

    var moveTarget by remember { mutableStateOf<WorkspaceEntry?>(null) }
    var moveFolderInput by remember { mutableStateOf("") }

    var pendingDelete by remember { mutableStateOf<WorkspaceEntry?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quick create actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    newFolderName = ""
                    showNewFolderDialog = true
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("workspace_new_folder_button")
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    editFolder = "websites"
                    editFileName = "page.html"
                    editContent = "<!doctype html>\n<html lang=\"en\">\n<head>\n  <meta charset=\"UTF-8\" />\n  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\" />\n  <title>Asklea Page</title>\n</head>\n<body style=\"font-family:system-ui;padding:24px\">\n  <h1>Hello from Asklea Workspace</h1>\n  <p>Edit this file anytime and tap Preview or Open in Browser.</p>\n</body>\n</html>"
                    showFileEditor = true
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("workspace_new_file_button")
            ) {
                Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New File", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (entries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = stringResource(R.string.computer_use_empty_workspace),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val folders = entries.filter { it.isDirectory }
            val files = entries.filter { !it.isDirectory }

            if (folders.isNotEmpty()) {
                Text(
                    text = "Folders (${folders.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                folders.forEach { folder ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = folder.relativePath,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { pendingDelete = folder }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete folder",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (files.isNotEmpty()) {
                Text(
                    text = "Files (${files.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                files.forEach { entry ->
                    WorkspaceFileCard(
                        entry = entry,
                        onEdit = {
                            onReadFile(entry.relativePath) { loaded ->
                                editFolder = entry.folder
                                editFileName = entry.name
                                editContent = loaded
                                showFileEditor = true
                            }
                        },
                        onPreview = { onPreviewHtml(entry.relativePath) },
                        onOpenInBrowser = { onOpenInBrowser(entry.relativePath) },
                        onMove = {
                            moveTarget = entry
                            moveFolderInput = entry.folder
                        },
                        onExport = { onExportFile(entry.relativePath) },
                        onShare = { onShareFile(entry.relativePath) },
                        onDelete = { pendingDelete = entry }
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Workspace Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g. websites, docs, code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFolder(newFolderName)
                        showNewFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showFileEditor) {
        AlertDialog(
            onDismissRequest = { showFileEditor = false },
            title = { Text("Create / Edit File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editFolder,
                        onValueChange = { editFolder = it },
                        label = { Text("Folder (optional)") },
                        placeholder = { Text("websites") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editFileName,
                        onValueChange = { editFileName = it },
                        label = { Text("File name") },
                        placeholder = { Text("index.html") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editContent,
                        onValueChange = { editContent = it },
                        label = { Text("Content") },
                        minLines = 6,
                        maxLines = 12,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveFile(editFolder, editFileName, editContent)
                        showFileEditor = false
                    },
                    enabled = editFileName.isNotBlank()
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showFileEditor = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    moveTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Move ${entry.name}") },
            text = {
                OutlinedTextField(
                    value = moveFolderInput,
                    onValueChange = { moveFolderInput = it },
                    label = { Text("Destination folder") },
                    placeholder = { Text("docs, code, websites (empty = root)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveFile(entry.relativePath, moveFolderInput)
                        moveTarget = null
                    }
                ) {
                    Text("Move")
                }
            },
            dismissButton = {
                TextButton(onClick = { moveTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.computer_use_approval_title)) },
            text = {
                Text(
                    text = "Permanently delete \"${entry.relativePath}\" from Asklea Workspace? " +
                        if (entry.isDirectory) "All files inside this folder will be removed." else "This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(entry.relativePath)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("workspace_confirm_delete_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun WorkspaceFileCard(
    entry: WorkspaceEntry,
    onEdit: () -> Unit,
    onPreview: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onMove: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when {
        entry.isHtml -> Icons.Rounded.Language
        entry.extension in setOf("py", "js", "ts", "sh", "ps1", "cpp", "c", "kt", "java", "css", "json") -> Icons.Rounded.Code
        else -> Icons.Rounded.Description
    }
    val sizeLabel = if (entry.sizeBytes >= 1024) "${entry.sizeBytes / 1024} KB" else "${entry.sizeBytes} B"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.relativePath} · $sizeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (entry.isHtml) {
                    IconButton(onClick = onPreview) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = "Live Preview", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onOpenInBrowser) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in Browser", modifier = Modifier.size(19.dp))
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit file", modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onMove) {
                    Icon(Icons.Rounded.DriveFileMove, contentDescription = "Move file", modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onExport) {
                    Icon(Icons.Rounded.Download, contentDescription = "Export to Downloads", modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share file", modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete file",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
