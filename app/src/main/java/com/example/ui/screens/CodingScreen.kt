package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SonicViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicBorder
import com.example.ui.theme.SonicCoral
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.SonicObsidian
import com.example.ui.theme.SonicSurface
import com.example.ui.theme.SonicSurfaceElevated

@Composable
fun CodingScreen(
    viewModel: SonicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
    val files by viewModel.projectFiles.collectAsStateWithLifecycle()
    val codingOutput by viewModel.codingOutput.collectAsStateWithLifecycle()
    val isBusy by viewModel.isCodingBusy.collectAsStateWithLifecycle()

    var selectedFileId by remember { mutableStateOf<Long?>(null) }
    var editorText by remember { mutableStateOf("") }
    var aiPrompt by remember { mutableStateOf("") }
    var gradleLog by remember { mutableStateOf("") }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(files) {
        if (files.isNotEmpty() && files.none { it.id == selectedFileId }) {
            selectedFileId = files.first().id
            editorText = files.first().content
        } else if (files.isEmpty()) {
            selectedFileId = null
            editorText = ""
        }
    }

    val selectedFile = remember(files, selectedFileId) {
        files.firstOrNull { it.id == selectedFileId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(SonicObsidian)
            .widthIn(max = 820.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Coding Engine", style = MaterialTheme.typography.headlineMedium, color = SonicEmerald)
                    Text(
                        "Kotlin, Java, Python, Web & Android workspace • External builds via Android Studio / Termux",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showNewProjectDialog = true },
                    modifier = Modifier.testTag("new_project_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New project", tint = SonicEmerald)
                }
            }
        }

        // Projects strip
        item {
            HudCard(borderColor = SonicEmerald.copy(alpha = 0.45f)) {
                SectionHeader(
                    title = "Workspace Projects",
                    subtitle = "Stored locally in Room database",
                    icon = Icons.Rounded.FolderOpen,
                    tint = SonicEmerald
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(projects, key = { it.id }) { proj ->
                        val active = proj.id == activeProjectId
                        FilterChip(
                            selected = active,
                            onClick = { viewModel.selectProject(proj.id) },
                            label = { Text("${proj.name} (${proj.templateType})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SonicEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = SonicEmerald
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = SonicBorder,
                                selectedBorderColor = SonicEmerald
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Files (${files.size})", style = MaterialTheme.typography.labelMedium, color = SonicCyan)
                    OutlinedButton(onClick = { showNewFileDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New File")
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    items(files, key = { it.id }) { file ->
                        val selected = file.id == selectedFileId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) SonicSurfaceElevated else SonicObsidian,
                            border = BorderStroke(1.dp, if (selected) SonicCyan else SonicBorder),
                            modifier = Modifier.clickable {
                                selectedFileId = file.id
                                editorText = file.content
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    file.path,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) SonicCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Code Editor
        item {
            HudCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = SonicCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedFile?.path ?: "Select a file",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedFile != null) {
                        IconButton(onClick = {
                            viewModel.saveCodeFileContent(selectedFile.id, editorText)
                        }) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save file", tint = SonicEmerald)
                        }
                        IconButton(onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText(selectedFile.path, editorText))
                            Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy file", tint = SonicCyan)
                        }
                        IconButton(onClick = {
                            viewModel.deleteCodeFile(selectedFile.id)
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = SonicCoral)
                        }
                    }
                }
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    minLines = 8,
                    maxLines = 16,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .testTag("code_editor_field")
                )
            }
        }

        // AI Coding Prompt & Quick Tools
        item {
            HudCard {
                SectionHeader(
                    title = "Gemini Code Assistant",
                    subtitle = "Generate, explain, refactor, or scaffold complete projects",
                    icon = Icons.Rounded.Build,
                    tint = SonicCyan
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = aiPrompt,
                    onValueChange = { aiPrompt = it },
                    label = { Text("Describe code to generate or problem to solve") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.runCodingTask(
                                "Generate",
                                "Task: ${aiPrompt.ifBlank { "Improve and document this file." }}\n\nActive file (${selectedFile?.path ?: "snippet"}):\n$editorText"
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = SonicEmerald, contentColor = SonicObsidian),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("generate_code_button")
                    ) { Text("Generate") }
                    OutlinedButton(
                        onClick = {
                            viewModel.runCodingTask(
                                "Explain",
                                "Explain this code clearly line-by-line and note any edge cases:\n\n$editorText"
                            )
                        },
                        enabled = !isBusy && editorText.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) { Text("Explain") }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.runCodingTask(
                                "Debug",
                                "Review this code for bugs, security risks, and improvements. Return fixed code:\n\n$editorText"
                            )
                        },
                        enabled = !isBusy && editorText.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Debug / Fix")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.runCodingTask(
                                "Build Guide",
                                "Provide step-by-step Android Studio & Termux Gradle APK build instructions (./gradlew assembleDebug) for the active project structure."
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("APK Guide")
                    }
                }
            }
        }

        // Gradle / Compiler Error Log Analyzer
        item {
            HudCard(borderColor = SonicAmber.copy(alpha = 0.45f)) {
                SectionHeader(
                    title = "Terminal & Gradle Error Analyzer",
                    subtitle = "Paste compiler output to get exact root-cause fixes. Builds run externally in Android Studio / Termux.",
                    icon = Icons.Rounded.Terminal,
                    tint = SonicAmber
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = gradleLog,
                    onValueChange = { gradleLog = it },
                    label = { Text("Paste Gradle / Kotlin / Python error log") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.runCodingTask(
                            "Analyze Error",
                            "Analyze this build/compiler error log. Identify exact root cause, affected file/line, and provide concrete fix commands or code patches:\n\n$gradleLog"
                        )
                    },
                    enabled = !isBusy && gradleLog.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SonicAmber, contentColor = SonicObsidian)
                ) {
                    Text("Diagnose Error Log")
                }
            }
        }

        // AI Output Panel
        if (isBusy || codingOutput.isNotBlank()) {
            item {
                HudCard(borderColor = SonicCyan.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI Output", style = MaterialTheme.typography.titleSmall, color = SonicCyan, modifier = Modifier.weight(1f))
                        if (codingOutput.isNotBlank()) {
                            IconButton(onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("SONIC Code", codingOutput))
                                Toast.makeText(context, "Output copied", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output", tint = SonicCyan)
                            }
                        }
                    }
                    if (isBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SonicCyan, strokeWidth = 2.dp)
                            Text("Analyzing with Gemini...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SonicObsidian,
                            border = BorderStroke(1.dp, SonicBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = codingOutput,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("Kotlin Android") }
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            containerColor = SonicSurface,
            title = { Text("Create Workspace Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Project name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Kotlin Android", "Python Script", "Web App", "Blank")) { t ->
                            FilterChip(
                                selected = template == t,
                                onClick = { template = t },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createProject(name, template)
                        showNewProjectDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showNewProjectDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewFileDialog) {
        var filePath by remember { mutableStateOf("") }
        var lang by remember { mutableStateOf("kotlin") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = SonicSurface,
            title = { Text("Add Code File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = filePath,
                        onValueChange = { filePath = it },
                        label = { Text("Filename (e.g. Helper.kt, app.py, index.html)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("kotlin", "java", "python", "javascript", "html", "css")) { l ->
                            FilterChip(
                                selected = lang == l,
                                onClick = { lang = l },
                                label = { Text(l) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCodeFile(filePath, lang)
                        showNewFileDialog = false
                    },
                    enabled = filePath.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }
}
