package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SportsEsports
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.StudioBuildStep
import com.example.data.UnlimitRepository
import com.example.data.local.StudioProjectEntity
import com.example.data.local.StudioSnapshotEntity
import com.example.studio.AndroidProjectZipExporter
import com.example.studio.StudioProjectImporter
import com.example.ui.StudioViewModel
import com.example.ui.theme.CodeBlockBackground
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonSurfaceVariant
import com.example.ui.theme.DimRose
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.ErrorAmberRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.SmokyGlassSurface
import com.example.ui.theme.UserCrimsonBubble
import com.example.ui.theme.WarmWhite
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StudioPane {
    PLAY,
    CODE,
    EXPORT
}

private enum class CodeFlavor(val label: String) {
    HTML("HTML5 / JS"),
    COMPOSE("Android Compose")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppStudioScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val resolvedHtml by viewModel.resolvedHtml.collectAsStateWithLifecycle()
    val snapshots by viewModel.activeSnapshots.collectAsStateWithLifecycle()
    val promptText by viewModel.promptText.collectAsStateWithLifecycle()
    val stepByStepMode by viewModel.stepByStepMode.collectAsStateWithLifecycle()
    val pendingAssets by viewModel.pendingAssetPaths.collectAsStateWithLifecycle()
    val plannedSteps by viewModel.plannedSteps.collectAsStateWithLifecycle()
    val planSummary by viewModel.planSummary.collectAsStateWithLifecycle()
    val isPlanning by viewModel.isPlanning.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingProject.collectAsStateWithLifecycle()
    val generatedChars by viewModel.generatedCharCount.collectAsStateWithLifecycle()
    val isGeneratingCompose by viewModel.isGeneratingCompose.collectAsStateWithLifecycle()
    val studioError by viewModel.studioError.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var activePane by remember { mutableStateOf(StudioPane.PLAY) }
    var reloadSignal by remember { mutableIntStateOf(0) }
    var keyboardTriggerSignal by remember { mutableIntStateOf(0) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showSnapshotsSheet by remember { mutableStateOf(false) }
    var isPlanExpanded by remember { mutableStateOf(true) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    val isPlayActive = activeProject != null && (activePane == StudioPane.PLAY || isFullscreen)
    DisposableEffect(isPlayActive) {
        viewModel.setPlayViewportActive(isPlayActive)
        onDispose {
            viewModel.setPlayViewportActive(false)
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFromUri(context, uri)
            activePane = StudioPane.PLAY
        }
    }

    val spritePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachSpriteFromUri(uri)
        }
    }

    val createHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val project = activeProject
        if (uri != null && project != null) {
            viewModel.exportHtmlToUri(context, uri, project)
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val project = activeProject
        if (uri != null && project != null) {
            viewModel.exportAndroidZipToUri(context, uri, project)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            StudioTopBar(
                activeProject = activeProject,
                activePane = activePane,
                onBack = onBack,
                onSelectPane = { activePane = it },
                onOpenKeyboard = { keyboardTriggerSignal++ },
                onFullscreen = { isFullscreen = true },
                onOpenImport = { showImportDialog = true },
                onNewProject = {
                    viewModel.startNewProject()
                    activePane = StudioPane.PLAY
                }
            )
        },
        bottomBar = {
            if (activeProject == null || activePane == StudioPane.PLAY) {
                StudioPromptBar(
                    text = promptText,
                    hasActiveProject = activeProject != null,
                    stepByStepMode = stepByStepMode,
                    assetCount = viewModel.activeAssetCount(),
                    snapshotCount = snapshots.size,
                    isBusy = isGenerating || isPlanning,
                    isPlanning = isPlanning,
                    generatedChars = generatedChars,
                    onTextChange = viewModel::onPromptChange,
                    onToggleStepMode = viewModel::toggleStepByStepMode,
                    onAttachSprite = {
                        spritePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onShowSnapshots = { showSnapshotsSheet = true },
                    onSubmit = { viewModel.submitStudioPrompt() }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                val bannerText = studioError ?: statusMessage
                val isErr = studioError != null
                AnimatedVisibility(visible = bannerText != null) {
                    bannerText?.let { msg ->
                        StudioBanner(
                            message = msg,
                            isError = isErr,
                            onDismiss = viewModel::dismissBanner
                        )
                    }
                }

                if (plannedSteps.isNotEmpty() && activePane == StudioPane.PLAY) {
                    StepPlanCard(
                        steps = plannedSteps,
                        summary = planSummary,
                        isExpanded = isPlanExpanded,
                        isBusy = isGenerating || isPlanning,
                        generatedChars = generatedChars,
                        onToggleExpand = { isPlanExpanded = !isPlanExpanded },
                        onRunNextStep = viewModel::executeNextStep,
                        onRunAllSteps = viewModel::executeAllRemainingSteps,
                        onEditStep = { idx -> editingStepIndex = idx },
                        onSkipStep = viewModel::skipStep,
                        onClearPlan = viewModel::clearPlan
                    )
                }

                if (activeProject == null) {
                    StudioLandingContent(
                        projects = projects,
                        pendingAssets = pendingAssets,
                        isGenerating = isGenerating,
                        isPlanning = isPlanning,
                        generatedChars = generatedChars,
                        onOpenImport = { showImportDialog = true },
                        onRemovePendingAsset = viewModel::removePendingAsset,
                        onSelectProject = { id ->
                            viewModel.selectProject(id)
                            activePane = StudioPane.PLAY
                        },
                        onDeleteProject = viewModel::deleteProject,
                        onPickTemplate = { templatePrompt ->
                            viewModel.applyTemplatePrompt(templatePrompt)
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    val project = activeProject!!
                    val effectiveHtml = resolvedHtml.ifBlank { project.htmlCode }

                    when (activePane) {
                        StudioPane.PLAY -> {
                            StudioLiveWebView(
                                html = effectiveHtml,
                                signature = "${project.id}_${project.updatedAt}_${effectiveHtml.hashCode()}_$reloadSignal",
                                keyboardTriggerSignal = keyboardTriggerSignal,
                                isOverlayBusy = isGenerating || isPlanning,
                                overlayLabel = if (isPlanning) "Plan wird erstellt…" else "Schritt wird eingebaut…",
                                onLocalWebClipboardWrite = { text ->
                                    viewModel.saveCopiedText("${project.title} (App)", text, showToast = false)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                        StudioPane.CODE -> {
                            StudioCodePane(
                                project = project,
                                isGeneratingCompose = isGeneratingCompose,
                                onGenerateCompose = viewModel::generateComposeSource,
                                onCopyCode = { label, code ->
                                    viewModel.saveCopiedText(label, code)
                                },
                                onApplyHtmlEdit = { updatedHtml ->
                                    viewModel.applyManualHtmlEdit(updatedHtml)
                                    reloadSignal++
                                    activePane = StudioPane.PLAY
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        StudioPane.EXPORT -> {
                            StudioExportPane(
                                project = project,
                                onExportAndroidZip = {
                                    val slug = AndroidProjectZipExporter.sanitizeFileName(project.title)
                                    createZipLauncher.launch("${slug}_android_project.zip")
                                },
                                onShareAndroidZip = { viewModel.shareAndroidZip(context, project) },
                                onExportHtml = {
                                    val slug = AndroidProjectZipExporter.sanitizeFileName(project.title)
                                    createHtmlLauncher.launch("${slug}.html")
                                },
                                onShareHtml = { viewModel.shareHtml(context, project) },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val projectForFullscreen = activeProject
    if (isFullscreen && projectForFullscreen != null) {
        FullscreenPlayDialog(
            html = resolvedHtml.ifBlank { projectForFullscreen.htmlCode },
            signatureBase = "${projectForFullscreen.id}_${projectForFullscreen.updatedAt}",
            onLocalWebClipboardWrite = { text ->
                viewModel.saveCopiedText("${projectForFullscreen.title} (App)", text, showToast = false)
            },
            onDismiss = { isFullscreen = false }
        )
    }

    if (showSnapshotsSheet && activeProject != null) {
        ModalBottomSheet(
            onDismissRequest = { showSnapshotsSheet = false },
            containerColor = Color(0xFA140B0E),
            contentColor = WarmWhite
        ) {
            SnapshotsSheetContent(
                snapshots = snapshots,
                onRestore = { snapshot ->
                    viewModel.restoreSnapshot(snapshot)
                    reloadSignal++
                    showSnapshotsSheet = false
                }
            )
        }
    }

    editingStepIndex?.let { idx ->
        val step = plannedSteps.getOrNull(idx)
        if (step != null) {
            EditStepDialog(
                stepNumber = idx + 1,
                step = step,
                onDismiss = { editingStepIndex = null },
                onSave = { updatedInstruction ->
                    viewModel.updateStepInstruction(idx, updatedInstruction)
                    editingStepIndex = null
                }
            )
        }
    }

    if (showImportDialog) {
        ImportGameDialog(
            onReadClipboard = viewModel::readSystemClipboardText,
            onDismiss = { showImportDialog = false },
            onPickFile = {
                showImportDialog = false
                importFileLauncher.launch(arrayOf("*/*"))
            },
            onImportUrl = { title, url ->
                showImportDialog = false
                viewModel.importFromWebsiteUrl(url, customTitle = title)
                activePane = StudioPane.PLAY
            }
        )
    }
}

@Composable
private fun StudioTopBar(
    activeProject: StudioProjectEntity?,
    activePane: StudioPane,
    onBack: () -> Unit,
    onSelectPane: (StudioPane) -> Unit,
    onOpenKeyboard: () -> Unit,
    onFullscreen: () -> Unit,
    onOpenImport: () -> Unit,
    onNewProject: () -> Unit
) {
    Surface(
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, CrimsonBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("studio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Zurück zum Chat",
                    tint = WarmWhite
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = activeProject != null, onClick = onNewProject)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = activeProject?.title ?: "App- & Spiele-Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (activeProject != null) "Tippen für Projektliste" else "Schritt für Schritt bauen",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmberCoral,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (activeProject != null) {
                IconButton(
                    onClick = { onSelectPane(StudioPane.PLAY) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_tab_play")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Live testen und spielen",
                        tint = if (activePane == StudioPane.PLAY) ElectricCrimson else MutedSilver
                    )
                }

                IconButton(
                    onClick = { onSelectPane(StudioPane.CODE) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_tab_code")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = "Quellcode bearbeiten",
                        tint = if (activePane == StudioPane.CODE) ElectricCrimson else MutedSilver
                    )
                }

                IconButton(
                    onClick = { onSelectPane(StudioPane.EXPORT) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_tab_export")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = "APK-Projekt und Export",
                        tint = if (activePane == StudioPane.EXPORT) ElectricCrimson else MutedSilver
                    )
                }

                if (activePane == StudioPane.PLAY) {
                    IconButton(
                        onClick = onOpenKeyboard,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_keyboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = "Tastatur öffnen",
                            tint = EmberCoral
                        )
                    }
                }

                IconButton(
                    onClick = onFullscreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = "Vollbild-Spielmodus",
                        tint = WarmWhite
                    )
                }
            } else {
                TextButton(
                    onClick = onOpenImport,
                    modifier = Modifier.testTag("studio_import_topbar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = null,
                        tint = ElectricCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importieren", color = WarmWhite)
                }
            }
        }
    }
}

@Composable
private fun StepPlanCard(
    steps: List<StudioBuildStep>,
    summary: String?,
    isExpanded: Boolean,
    isBusy: Boolean,
    generatedChars: Int,
    onToggleExpand: () -> Unit,
    onRunNextStep: () -> Unit,
    onRunAllSteps: () -> Unit,
    onEditStep: (Int) -> Unit,
    onSkipStep: (Int) -> Unit,
    onClearPlan: () -> Unit
) {
    val doneCount = steps.count { it.status == "DONE" }
    val hasPending = steps.any { it.status == "PENDING" || it.status == "FAILED" }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, ElectricCrimson.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Checklist,
                    contentDescription = null,
                    tint = ElectricCrimson,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bauplan ($doneCount/${steps.size} Schritte)",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmWhite
                    )
                    if (!summary.isNullOrBlank()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasPending && !isBusy) {
                    TextButton(
                        onClick = onRunNextStep,
                        modifier = Modifier.testTag("run_next_step_button")
                    ) {
                        Text("Weiter", color = ElectricCrimson)
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Plan einklappen" else "Plan aufklappen",
                    tint = MutedSilver
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    steps.forEachIndexed { index, step ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (step.status == "IN_PROGRESS") UserCrimsonBubble else Color(0x88090608),
                            border = BorderStroke(
                                1.dp,
                                if (step.status == "IN_PROGRESS") ElectricCrimson else CrimsonBorder.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when (step.status) {
                                    "DONE" -> Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Erledigt",
                                        tint = ElectricCrimson,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    "IN_PROGRESS" -> CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = ElectricCrimson
                                    )
                                    "FAILED" -> Icon(
                                        Icons.Rounded.ErrorOutline,
                                        contentDescription = "Fehlgeschlagen",
                                        tint = ErrorAmberRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    else -> Text(
                                        text = "${index + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmberCoral
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WarmWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (step.status == "IN_PROGRESS" && generatedChars > 0) {
                                            "Code wird gebaut ($generatedChars Zeichen)…"
                                        } else {
                                            step.instruction
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSilver,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isBusy && step.status != "DONE") {
                                    IconButton(
                                        onClick = { onEditStep(index) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Schritt anpassen",
                                            tint = MutedSilver,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSkipStep(index) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.SkipNext,
                                            contentDescription = "Schritt überspringen",
                                            tint = DimRose,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasPending) {
                            Button(
                                onClick = onRunNextStep,
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCrimson,
                                    contentColor = WarmWhite
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Nächsten Schritt", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onRunAllSteps,
                                enabled = !isBusy,
                                border = BorderStroke(1.dp, CrimsonBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Alle bauen", style = MaterialTheme.typography.labelMedium, color = WarmWhite)
                            }
                        } else {
                            TextButton(onClick = onClearPlan) {
                                Text("Plan abschließen", color = EmberCoral)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioLandingContent(
    projects: List<StudioProjectEntity>,
    pendingAssets: List<String>,
    isGenerating: Boolean,
    isPlanning: Boolean,
    generatedChars: Int,
    onOpenImport: () -> Unit,
    onRemovePendingAsset: (Int) -> Unit,
    onSelectProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onPickTemplate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "import_game_banner") {
            Surface(
                onClick = onOpenImport,
                shape = RoundedCornerShape(18.dp),
                color = UserCrimsonBubble,
                border = BorderStroke(1.2.dp, ElectricCrimson),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_import_card_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonSurfaceVariant,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FileOpen,
                                contentDescription = null,
                                tint = ElectricCrimson
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Spiel oder Website URL importieren",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmWhite
                        )
                        Text(
                            text = "Website URL eingeben oder .html / .zip Datei wählen – oder unten direkt selbst bauen",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmberCoral
                        )
                    }
                }
            }
        }

        if (isPlanning || isGenerating) {
            item(key = "generating_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SmokyGlassSurface,
                    border = BorderStroke(1.2.dp, ElectricCrimson),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ElectricCrimson,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = if (isPlanning) {
                                    "Schritt-für-Schritt-Plan wird erstellt…"
                                } else {
                                    "KI programmiert dein Spiel / deine App…"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmWhite
                            )
                            if (generatedChars > 0) {
                                Text(
                                    text = "$generatedChars Zeichen Code gestreamt",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmberCoral
                                )
                            }
                        }
                    }
                }
            }
        }

        if (pendingAssets.isNotEmpty()) {
            item(key = "pending_assets") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(pendingAssets) { index, _ ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = UserCrimsonBubble,
                            border = BorderStroke(1.dp, ElectricCrimson)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, tint = WarmWhite, modifier = Modifier.size(16.dp))
                                Text("Sprite #${index + 1}", style = MaterialTheme.typography.labelSmall, color = WarmWhite)
                                IconButton(onClick = { onRemovePendingAsset(index) }, modifier = Modifier.size(20.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Entfernen", tint = MutedSilver, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "templates_header") {
            Text(
                text = "SELBST BAUEN – SCHNELLSTART-IDEEN",
                style = MaterialTheme.typography.labelSmall,
                color = DimRose
            )
        }

        item(key = "templates_row") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    StudioIdeaChip(
                        title = "Crimson Space Shooter",
                        subtitle = "Touch-Steuerung, Gegner & Highscore",
                        isGame = true,
                        onClick = {
                            onPickTemplate(
                                "Baue ein schnelles Neon-Space-Shooter-Spiel im roten Kraftfeld-Design mit Touch-Steuerung, Laser-Schüssen, Gegnerwellen und Highscore."
                            )
                        }
                    )
                }
                item {
                    StudioIdeaChip(
                        title = "Forcefield Snake",
                        subtitle = "Retro-Snake mit Wischsteuerung",
                        isGame = true,
                        onClick = {
                            onPickTemplate(
                                "Erstelle ein flüssiges Snake-Spiel mit großen Touch-Richtungstasten, Wischgesten, Speed-Powerups und Highscore."
                            )
                        }
                    )
                }
                item {
                    StudioIdeaChip(
                        title = "2048 Cyber-Puzzle",
                        subtitle = "Zahlen-Puzzle mit Animation",
                        isGame = true,
                        onClick = {
                            onPickTemplate(
                                "Programmiere ein 2048-Zahlenpuzzle mit Wischsteuerung für Handys, Punktestand, Bestscore und Neustart."
                            )
                        }
                    )
                }
                item {
                    StudioIdeaChip(
                        title = "Fokus-Timer Pro",
                        subtitle = "Interaktive Mini-App",
                        isGame = false,
                        onClick = {
                            onPickTemplate(
                                "Erstelle eine Pomodoro-Fokus-Timer-Mini-App mit Start/Pause/Reset, Runden-Zähler und Aufgabenliste."
                            )
                        }
                    )
                }
            }
        }

        if (projects.isNotEmpty()) {
            item(key = "saved_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "DEINE PROJEKTE (${projects.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = DimRose
                )
            }

            items(projects, key = { it.id }) { project ->
                Surface(
                    onClick = { onSelectProject(project.id) },
                    shape = RoundedCornerShape(18.dp),
                    color = SmokyGlassSurface,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_project_card_${project.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (project.kind == "GAME") {
                                        Icons.Rounded.SportsEsports
                                    } else {
                                        Icons.Rounded.Apps
                                    },
                                    contentDescription = null,
                                    tint = ElectricCrimson
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = project.description.ifBlank { project.lastPrompt },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onDeleteProject(project.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Projekt löschen",
                                tint = MutedSilver
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioIdeaChip(
    title: String,
    subtitle: String,
    isGame: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, CrimsonBorder),
        modifier = Modifier.width(185.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = if (isGame) Icons.Rounded.SportsEsports else Icons.Rounded.Apps,
                contentDescription = null,
                tint = ElectricCrimson,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = WarmWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private class LocalWebClipboardBridge(
    private val onWrite: (String) -> Unit
) {
    @JavascriptInterface
    fun writeText(text: String?) {
        val clean = text?.trim() ?: return
        if (clean.isNotEmpty()) {
            onWrite(clean)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface", "ClickableViewAccessibility")
@Composable
private fun StudioLiveWebView(
    html: String,
    signature: String,
    keyboardTriggerSignal: Int = 0,
    isOverlayBusy: Boolean,
    overlayLabel: String,
    onLocalWebClipboardWrite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnLocalClipboardWrite by rememberUpdatedState(onLocalWebClipboardWrite)
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(0.dp),
        color = Color(0xFF090608),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            var webViewRef by remember { mutableStateOf<WebView?>(null) }

            LaunchedEffect(keyboardTriggerSignal) {
                if (keyboardTriggerSignal > 0) {
                    webViewRef?.let { wv ->
                        wv.isFocusable = true
                        wv.isFocusableInTouchMode = true
                        wv.requestFocus()
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showSoftInput(wv, InputMethodManager.SHOW_IMPLICIT)
                    }
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.destroy()
                    webViewRef = null
                }
            }

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        setBackgroundColor(AndroidColor.parseColor("#090608"))
                        isFocusable = true
                        isFocusableInTouchMode = true
                        setOnTouchListener { view, event ->
                            if (event.action == MotionEvent.ACTION_DOWN && !view.hasFocus()) {
                                view.requestFocus()
                            }
                            false
                        }
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val scheme = request?.url?.scheme?.lowercase() ?: return true
                                return scheme != "http" && scheme != "https"
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (url == "https://unlimitai.local/") {
                                    view?.evaluateJavascript(
                                        """
                                        (function() {
                                            if (window.__unlimitClipBound || !window.UnlimitClipboard) return;
                                            window.__unlimitClipBound = true;
                                            try {
                                                if (!navigator.clipboard) navigator.clipboard = {};
                                                var origWrite = navigator.clipboard.writeText ? navigator.clipboard.writeText.bind(navigator.clipboard) : null;
                                                navigator.clipboard.writeText = function(text) {
                                                    try { window.UnlimitClipboard.writeText(String(text || '')); } catch (e) {}
                                                    if (origWrite) {
                                                        return origWrite(text).catch(function() { return Promise.resolve(); });
                                                    }
                                                    return Promise.resolve();
                                                };
                                            } catch (e) {}
                                            document.addEventListener('copy', function() {
                                                try {
                                                    var sel = window.getSelection ? String(window.getSelection()) : '';
                                                    if (sel && sel.trim()) window.UnlimitClipboard.writeText(sel.trim());
                                                } catch (e) {}
                                            });
                                        })();
                                        """.trimIndent(),
                                        null
                                    )
                                }
                            }
                        }
                        webChromeClient = WebChromeClient()
                        webViewRef = this
                    }
                },
                update = { webView ->
                    if (webView.tag != signature) {
                        webView.tag = signature
                        val liveUrl = StudioProjectImporter.extractLiveUrl(html)
                        if (liveUrl != null) {
                            webView.removeJavascriptInterface("UnlimitClipboard")
                            webView.loadUrl(liveUrl)
                        } else {
                            val baseUrl = StudioProjectImporter.extractBaseUrl(html)
                                ?: "https://unlimitai.local/"
                            if (baseUrl == "https://unlimitai.local/") {
                                webView.addJavascriptInterface(
                                    LocalWebClipboardBridge { text ->
                                        latestOnLocalClipboardWrite(text)
                                    },
                                    "UnlimitClipboard"
                                )
                            } else {
                                webView.removeJavascriptInterface("UnlimitClipboard")
                            }
                            webView.loadDataWithBaseURL(
                                baseUrl,
                                html,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("studio_live_webview")
            )

            if (isOverlayBusy) {
                Surface(
                    color = Color(0xCC090608),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ElectricCrimson)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = overlayLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmWhite
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenPlayDialog(
    html: String,
    signatureBase: String,
    onLocalWebClipboardWrite: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reloadCount by remember { mutableIntStateOf(0) }
    var fsKeyboardTrigger by remember { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF090608))
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            StudioLiveWebView(
                html = html,
                signature = "${signatureBase}_fs_$reloadCount",
                keyboardTriggerSignal = fsKeyboardTrigger,
                isOverlayBusy = false,
                overlayLabel = "",
                onLocalWebClipboardWrite = onLocalWebClipboardWrite,
                modifier = Modifier.fillMaxSize()
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { fsKeyboardTrigger++ },
                    shape = CircleShape,
                    color = Color(0xCC140B0E),
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = "Tastatur öffnen",
                            tint = EmberCoral,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    onClick = { reloadCount++ },
                    shape = CircleShape,
                    color = Color(0xCC140B0E),
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Neu starten",
                            tint = WarmWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = Color(0xCC140B0E),
                    border = BorderStroke(1.dp, ElectricCrimson),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("exit_fullscreen_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = "Vollbild verlassen",
                            tint = ElectricCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioCodePane(
    project: StudioProjectEntity,
    isGeneratingCompose: Boolean,
    onGenerateCompose: () -> Unit,
    onCopyCode: (label: String, code: String) -> Unit,
    onApplyHtmlEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var flavor by remember { mutableStateOf(CodeFlavor.HTML) }
    var isEditingHtml by remember { mutableStateOf(false) }
    var editableHtml by remember(project.id, project.htmlCode) { mutableStateOf(project.htmlCode) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(modifier = modifier.navigationBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CodeFlavor.entries.forEach { option ->
                val selected = flavor == option
                Surface(
                    onClick = {
                        flavor = option
                        if (option != CodeFlavor.HTML) isEditingHtml = false
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) UserCrimsonBubble else SmokyGlassSurface,
                    border = BorderStroke(1.dp, if (selected) ElectricCrimson else CrimsonBorder)
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (flavor == CodeFlavor.HTML) {
                Surface(
                    onClick = { isEditingHtml = !isEditingHtml },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isEditingHtml) ElectricCrimson else SmokyGlassSurface,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.testTag("toggle_code_editor_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = WarmWhite,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isEditingHtml) "Ansicht" else "Bearbeiten",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmWhite
                        )
                    }
                }
            }

            val activeCode = if (flavor == CodeFlavor.HTML) project.htmlCode else project.composeCode
            if (!activeCode.isNullOrBlank()) {
                IconButton(
                    onClick = {
                        val copyLabel = if (flavor == CodeFlavor.HTML) {
                            "${project.title} (HTML)"
                        } else {
                            "${project.title} (Compose)"
                        }
                        onCopyCode(copyLabel, activeCode)
                        copied = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Code kopieren",
                        tint = if (copied) ElectricCrimson else WarmWhite
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (flavor == CodeFlavor.COMPOSE && project.composeCode.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SmokyGlassSurface,
                border = BorderStroke(1.dp, CrimsonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = ElectricCrimson,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "Nativen Android Jetpack Compose Code generieren",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmWhite
                    )
                    Text(
                        text = "Wandelt dein Projekt in eine eigenständige Kotlin-Compose-Datei um.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )
                    Button(
                        onClick = onGenerateCompose,
                        enabled = !isGeneratingCompose,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCrimson,
                            contentColor = WarmWhite
                        ),
                        modifier = Modifier.testTag("generate_compose_button")
                    ) {
                        if (isGeneratingCompose) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = WarmWhite
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kotlin wird generiert…")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Compose-Code erzeugen")
                        }
                    }
                }
            }
        } else if (flavor == CodeFlavor.HTML && isEditingHtml) {
            OutlinedTextField(
                value = editableHtml,
                onValueChange = { editableHtml = it },
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = WarmWhite
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCrimson,
                    unfocusedBorderColor = CrimsonBorder,
                    focusedContainerColor = CodeBlockBackground,
                    unfocusedContainerColor = CodeBlockBackground,
                    cursorColor = ElectricCrimson
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("live_html_editor")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onApplyHtmlEdit(editableHtml) },
                enabled = editableHtml.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCrimson,
                    contentColor = WarmWhite
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_code_edit_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Übernehmen & Testen")
            }
        } else {
            val shownCode = if (flavor == CodeFlavor.HTML) {
                project.htmlCode
            } else {
                project.composeCode.orEmpty()
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CodeBlockBackground,
                border = BorderStroke(1.dp, CrimsonBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        text = shownCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = WarmWhite,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioExportPane(
    project: StudioProjectEntity,
    onExportAndroidZip: () -> Unit,
    onShareAndroidZip: () -> Unit,
    onExportHtml: () -> Unit,
    onShareHtml: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SmokyGlassSurface,
            border = BorderStroke(1.dp, CrimsonBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = EmberCoral,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Hinweis zu direkten APK-Dateien",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmWhite
                    )
                    Text(
                        text = "Android erlaubt lokal kein Kompilieren von .APK-Dateien auf dem Gerät. Mit dem ZIP-Export erhältst du aber ein komplettes Android-Studio-Projekt inklusive aller Bilder, MainActivity.kt und APK-Bauanleitung.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = UserCrimsonBubble,
            border = BorderStroke(1.2.dp, ElectricCrimson),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = ElectricCrimson,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = "Android APK-Projekt (.zip)",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmWhite
                        )
                        Text(
                            text = "Komplettes Gradle-Projekt für Android Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmberCoral
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportAndroidZip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCrimson,
                            contentColor = WarmWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_android_zip_button")
                    ) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Speichern", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onShareAndroidZip,
                        border = BorderStroke(1.dp, ElectricCrimson),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("share_android_zip_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "ZIP teilen", tint = WarmWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Teilen", color = WarmWhite)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SmokyGlassSurface,
            border = BorderStroke(1.dp, CrimsonBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Eigenständige HTML5-App / Spiel (.html)",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmWhite
                )
                Text(
                    text = "Läuft offline in jedem Browser auf Handy und PC – inklusive aller eingebetteten Sprites.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportHtml,
                        border = BorderStroke(1.dp, ElectricCrimson),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_html_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = EmberCoral, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Speichern", color = WarmWhite)
                    }
                    OutlinedButton(
                        onClick = onShareHtml,
                        border = BorderStroke(1.dp, CrimsonBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("share_html_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "HTML teilen", tint = WarmWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Teilen", color = WarmWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotsSheetContent(
    snapshots: List<StudioSnapshotEntity>,
    onRestore: (StudioSnapshotEntity) -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Versions-Snapshots (${snapshots.size})",
            style = MaterialTheme.typography.titleLarge,
            color = WarmWhite
        )
        Text(
            text = "Vor jeder Änderung wird automatisch ein Sicherungspunkt gespeichert.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSilver
        )
        LazyColumn(
            modifier = Modifier.height(280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(snapshots, key = { it.id }) { snap ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonSurfaceVariant,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = snap.note,
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatter.format(Date(snap.createdAt))} · ${snap.htmlCode.length} Zeichen",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSilver
                            )
                        }
                        TextButton(onClick = { onRestore(snap) }) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = ElectricCrimson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Laden", color = ElectricCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditStepDialog(
    stepNumber: Int,
    step: StudioBuildStep,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var instruction by remember { mutableStateOf(step.instruction) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFA140B0E),
            border = BorderStroke(1.dp, ElectricCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Schritt $stepNumber anpassen",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmWhite
                )
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = EmberCoral
                )
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCrimson,
                        unfocusedBorderColor = CrimsonBorder,
                        focusedTextColor = WarmWhite,
                        unfocusedTextColor = WarmWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Abbrechen", color = MutedSilver)
                    }
                    Button(
                        onClick = { if (instruction.isNotBlank()) onSave(instruction) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson, contentColor = WarmWhite)
                    ) {
                        Text("Speichern")
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportGameDialog(
    onReadClipboard: () -> String?,
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onImportUrl: (title: String?, url: String) -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val sysUrl = UnlimitRepository.extractFirstUrl(onReadClipboard())
        if (!sysUrl.isNullOrBlank() && urlInput.isBlank()) {
            urlInput = sysUrl
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFA140B0E),
            border = BorderStroke(1.2.dp, ElectricCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Spiel oder Website importieren",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmWhite
                )
                Text(
                    text = "Lade eine Spiel-Datei (.html, .zip, .kt, .tsx) oder gib eine Website URL ein, um sie direkt hier zu starten und weiterzubauen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )

                Button(
                    onClick = onPickFile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCrimson,
                        contentColor = WarmWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("import_pick_file_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Datei wählen (.html, .zip, .kt, .tsx)")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = CrimsonBorder)
                    Text("oder Website URL einfügen", style = MaterialTheme.typography.labelSmall, color = DimRose)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = CrimsonBorder)
                }

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Projekt-Titel (optional)", color = MutedSilver) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCrimson,
                        unfocusedBorderColor = CrimsonBorder,
                        focusedTextColor = WarmWhite,
                        unfocusedTextColor = WarmWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Website URL", color = MutedSilver) },
                    placeholder = { Text("https://dein-spiel.de", color = DimRose) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val sysRaw = onReadClipboard()
                                val sysUrl = UnlimitRepository.extractFirstUrl(sysRaw)
                                val candidate = sysUrl ?: sysRaw
                                if (!candidate.isNullOrBlank()) {
                                    urlInput = candidate.trim()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Aus Zwischenablage einfügen",
                                tint = EmberCoral
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCrimson,
                        unfocusedBorderColor = CrimsonBorder,
                        focusedTextColor = WarmWhite,
                        unfocusedTextColor = WarmWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_website_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Abbrechen", color = MutedSilver)
                    }
                    Button(
                        onClick = {
                            if (urlInput.isNotBlank()) {
                                onImportUrl(titleInput.trim().ifBlank { null }, urlInput)
                            }
                        },
                        enabled = urlInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCrimson,
                            contentColor = WarmWhite
                        ),
                        modifier = Modifier.testTag("import_confirm_url_button")
                    ) {
                        Text("Importieren")
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioPromptBar(
    text: String,
    hasActiveProject: Boolean,
    stepByStepMode: Boolean,
    assetCount: Int,
    snapshotCount: Int,
    isBusy: Boolean,
    isPlanning: Boolean,
    generatedChars: Int,
    onTextChange: (String) -> Unit,
    onToggleStepMode: () -> Unit,
    onAttachSprite: () -> Unit,
    onShowSnapshots: () -> Unit,
    onSubmit: () -> Unit
) {
    Surface(
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, CrimsonBorder),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onToggleStepMode,
                    shape = RoundedCornerShape(999.dp),
                    color = if (stepByStepMode) ElectricCrimson else CrimsonSurfaceVariant,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.testTag("step_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Checklist, contentDescription = null, tint = WarmWhite, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (stepByStepMode) "Schritt-für-Schritt an" else "Direkt bauen",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmWhite
                        )
                    }
                }

                Surface(
                    onClick = onAttachSprite,
                    shape = RoundedCornerShape(999.dp),
                    color = if (assetCount > 0) UserCrimsonBubble else CrimsonSurfaceVariant,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.testTag("attach_sprite_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = EmberCoral, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (assetCount > 0) "$assetCount Sprite(s)" else "Bild / Sprite",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmWhite
                        )
                    }
                }

                if (hasActiveProject && snapshotCount > 0) {
                    Surface(
                        onClick = onShowSnapshots,
                        shape = RoundedCornerShape(999.dp),
                        color = CrimsonSurfaceVariant,
                        border = BorderStroke(1.dp, CrimsonBorder),
                        modifier = Modifier.testTag("studio_snapshots_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MutedSilver, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Versionen ($snapshotCount)",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmWhite
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    placeholder = {
                        Text(
                            text = when {
                                isPlanning -> "Plan wird erstellt…"
                                isBusy -> "Code wird gebaut ($generatedChars Zeichen)…"
                                hasActiveProject -> "Was, wie, wo ändern oder erweitern…"
                                else -> "Sag mir was, wie & wo gebaut werden soll…"
                            },
                            color = DimRose
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCrimson,
                        unfocusedBorderColor = CrimsonBorder,
                        focusedContainerColor = Color(0x990C0608),
                        unfocusedContainerColor = Color(0x990C0608),
                        focusedTextColor = WarmWhite,
                        unfocusedTextColor = WarmWhite,
                        cursorColor = ElectricCrimson
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_prompt_input")
                )

                val canSend = !isBusy && text.isNotBlank()
                Surface(
                    onClick = { if (canSend) onSubmit() },
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) ElectricCrimson else CrimsonSurfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("studio_build_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = WarmWhite
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Planen oder bauen",
                                tint = WarmWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isError) Color(0xEE2B0B11) else UserCrimsonBubble,
        border = BorderStroke(1.dp, if (isError) ErrorAmberRed else ElectricCrimson),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Check,
                contentDescription = null,
                tint = if (isError) ErrorAmberRed else ElectricCrimson,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = WarmWhite,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hinweis schließen",
                    tint = MutedSilver
                )
            }
        }
    }
}
