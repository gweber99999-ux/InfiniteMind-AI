package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiAiService
import com.example.ai.StudioBuildStep
import com.example.data.UnlimitRepository
import com.example.data.local.ClipboardEntryEntity
import com.example.data.local.StudioProjectEntity
import com.example.data.local.StudioSnapshotEntity
import com.example.data.local.UnlimitDatabase
import com.example.studio.AndroidProjectZipExporter
import com.example.studio.StudioImportResult
import com.example.studio.StudioProjectImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets

private const val TAG = "StudioViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(
    private val repository: UnlimitRepository,
    private val aiService: GeminiAiService
) : ViewModel() {

    val projects: StateFlow<List<StudioProjectEntity>> = repository.studioProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeProjectId = MutableStateFlow<Long?>(null)
    val activeProjectId: StateFlow<Long?> = _activeProjectId.asStateFlow()

    val activeProject: StateFlow<StudioProjectEntity?> = combine(
        projects,
        _activeProjectId
    ) { list, id ->
        id?.let { target -> list.firstOrNull { it.id == target } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeSnapshots: StateFlow<List<StudioSnapshotEntity>> = _activeProjectId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeStudioSnapshots(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clipboardEntries: StateFlow<List<ClipboardEntryEntity>> = repository.clipboardEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autoClipboardEnabled: StateFlow<Boolean> = repository.autoClipboardEnabled

    private val _resolvedHtml = MutableStateFlow("")
    val resolvedHtml: StateFlow<String> = _resolvedHtml.asStateFlow()

    private val _promptText = MutableStateFlow("")
    val promptText: StateFlow<String> = _promptText.asStateFlow()

    private val _stepByStepMode = MutableStateFlow(true)
    val stepByStepMode: StateFlow<Boolean> = _stepByStepMode.asStateFlow()

    private val _pendingAssetPaths = MutableStateFlow<List<String>>(emptyList())
    val pendingAssetPaths: StateFlow<List<String>> = _pendingAssetPaths.asStateFlow()

    private val _plannedSteps = MutableStateFlow<List<StudioBuildStep>>(emptyList())
    val plannedSteps: StateFlow<List<StudioBuildStep>> = _plannedSteps.asStateFlow()

    private val _planSummary = MutableStateFlow<String?>(null)
    val planSummary: StateFlow<String?> = _planSummary.asStateFlow()

    private val _isPlanning = MutableStateFlow(false)
    val isPlanning: StateFlow<Boolean> = _isPlanning.asStateFlow()

    private val _isGeneratingProject = MutableStateFlow(false)
    val isGeneratingProject: StateFlow<Boolean> = _isGeneratingProject.asStateFlow()

    private val _generatedCharCount = MutableStateFlow(0)
    val generatedCharCount: StateFlow<Int> = _generatedCharCount.asStateFlow()

    private val _isGeneratingCompose = MutableStateFlow(false)
    val isGeneratingCompose: StateFlow<Boolean> = _isGeneratingCompose.asStateFlow()

    private val _studioError = MutableStateFlow<String?>(null)
    val studioError: StateFlow<String?> = _studioError.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isPlayViewportActive = MutableStateFlow(false)
    val isPlayViewportActive: StateFlow<Boolean> = _isPlayViewportActive.asStateFlow()

    fun setPlayViewportActive(active: Boolean) {
        _isPlayViewportActive.value = active
    }

    init {
        viewModelScope.launch {
            activeProject.collect { project ->
                if (project == null) {
                    _resolvedHtml.value = ""
                    _plannedSteps.value = emptyList()
                    _planSummary.value = null
                } else {
                    _resolvedHtml.value = repository.resolveHtmlAssets(
                        project.htmlCode,
                        project.assetPathsJson
                    )
                    _plannedSteps.value = parseBuildSteps(project.buildStepsJson)
                }
            }
        }
    }

    fun onPromptChange(text: String) {
        _promptText.value = text
    }

    fun toggleStepByStepMode() {
        _stepByStepMode.value = !_stepByStepMode.value
    }

    fun startNewProject() {
        _activeProjectId.value = null
        _pendingAssetPaths.value = emptyList()
        _plannedSteps.value = emptyList()
        _planSummary.value = null
        _studioError.value = null
        _statusMessage.value = null
    }

    fun selectProject(projectId: Long) {
        _activeProjectId.value = projectId
        _pendingAssetPaths.value = emptyList()
        _studioError.value = null
        _statusMessage.value = null
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            if (_activeProjectId.value == projectId) {
                _activeProjectId.value = null
            }
            repository.deleteStudioProject(projectId)
        }
    }

    fun applyTemplatePrompt(prompt: String) {
        _promptText.value = prompt
    }

    fun importFromUri(context: Context, uri: Uri, customTitle: String? = null) {
        if (_isGeneratingProject.value || _isPlanning.value) return
        _studioError.value = null
        _statusMessage.value = null
        _generatedCharCount.value = 0

        viewModelScope.launch {
            _isGeneratingProject.value = true
            try {
                val parsed = withContext(Dispatchers.IO) {
                    StudioProjectImporter.parseFromUri(context, uri, customTitle)
                }
                finalizeImportResult(parsed)
            } catch (e: TimeoutCancellationException) {
                _studioError.value = "Zeitüberschreitung beim Umwandeln des importierten Spiels."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "URI import failed", e)
                _studioError.value = e.localizedMessage ?: "Import fehlgeschlagen."
            } finally {
                _isGeneratingProject.value = false
            }
        }
    }

    fun importFromPastedCode(rawCode: String, customTitle: String? = null) {
        if (_isGeneratingProject.value || _isPlanning.value) return
        _studioError.value = null
        _statusMessage.value = null
        _generatedCharCount.value = 0

        viewModelScope.launch {
            _isGeneratingProject.value = true
            try {
                val parsed = withContext(Dispatchers.IO) {
                    StudioProjectImporter.parseFromText(rawCode, fileName = null, customTitle = customTitle)
                }
                finalizeImportResult(parsed)
            } catch (e: TimeoutCancellationException) {
                _studioError.value = "Zeitüberschreitung beim Umwandeln des Codes."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Paste import failed", e)
                _studioError.value = e.localizedMessage ?: "Code-Import fehlgeschlagen."
            } finally {
                _isGeneratingProject.value = false
            }
        }
    }

    fun importFromWebsiteUrl(rawUrl: String, customTitle: String? = null) {
        if (_isGeneratingProject.value || _isPlanning.value) return
        _studioError.value = null
        _statusMessage.value = null
        _generatedCharCount.value = 0

        viewModelScope.launch {
            _isGeneratingProject.value = true
            try {
                val parsed = withContext(Dispatchers.IO) {
                    StudioProjectImporter.importFromUrl(rawUrl, customTitle = customTitle)
                }
                finalizeImportResult(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Website URL import failed", e)
                _studioError.value = e.localizedMessage ?: "Website URL konnte nicht importiert werden."
            } finally {
                _isGeneratingProject.value = false
            }
        }
    }

    private suspend fun finalizeImportResult(result: StudioImportResult) {
        val now = System.currentTimeMillis()
        val entity = when (result) {
            is StudioImportResult.ReadyHtml -> StudioProjectEntity(
                title = result.title,
                description = result.description,
                kind = result.kind,
                controlsHint = "Importiertes Spiel – bereit zum Spielen & Bearbeiten",
                htmlCode = result.htmlCode,
                composeCode = result.composeCode,
                lastPrompt = "Importiert",
                createdAt = now,
                updatedAt = now
            )
            is StudioImportResult.NeedsAiConversion -> {
                val converted = aiService.convertImportedCodeToStudioProject(
                    suggestedTitle = result.suggestedTitle,
                    sourceCodeBundle = result.sourceCodeBundle,
                    onProgressChars = { count -> _generatedCharCount.value = count }
                )
                StudioProjectEntity(
                    title = converted.title,
                    description = converted.description,
                    kind = converted.kind,
                    controlsHint = converted.controlsHint,
                    htmlCode = converted.htmlCode,
                    composeCode = result.originalComposeCode,
                    lastPrompt = "Aus Quellcode importiert",
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
        val savedId = repository.saveStudioProject(entity)
        repository.saveStudioSnapshot(
            projectId = savedId,
            title = entity.title,
            htmlCode = entity.htmlCode,
            note = "Original-Import"
        )
        val liveUrl = StudioProjectImporter.extractLiveUrl(entity.htmlCode)
        repository.saveToClipboard(
            label = entity.title,
            content = liveUrl ?: entity.htmlCode,
            source = "STUDIO"
        )
        _activeProjectId.value = savedId
        _pendingAssetPaths.value = emptyList()
        _plannedSteps.value = emptyList()
        _planSummary.value = null
        _statusMessage.value = "\"${entity.title}\" importiert – in Zwischenablage gespeichert!"
    }

    fun attachSpriteFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val path = repository.importStudioSpriteUri(uri)
                val current = activeProject.value
                if (current != null) {
                    val existingPaths = repository.parseStringListJson(current.assetPathsJson) + path
                    repository.saveStudioProject(
                        current.copy(
                            assetPathsJson = repository.encodeStringListJson(existingPaths),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _statusMessage.value = "Bild als {{ASSET_${existingPaths.size}}} hinzugefügt!"
                } else {
                    val next = _pendingAssetPaths.value + path
                    _pendingAssetPaths.value = next
                    _statusMessage.value = "Bild als {{ASSET_${next.size}}} bereit!"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sprite import failed", e)
                _studioError.value = "Bild konnte nicht geladen werden: ${e.localizedMessage}"
            }
        }
    }

    fun removePendingAsset(index: Int) {
        _pendingAssetPaths.value = _pendingAssetPaths.value.filterIndexed { i, _ -> i != index }
    }

    fun activeAssetCount(): Int {
        val current = activeProject.value
        return if (current != null) {
            repository.parseStringListJson(current.assetPathsJson).size
        } else {
            _pendingAssetPaths.value.size
        }
    }

    fun submitStudioPrompt(overridePrompt: String? = null) {
        if (_isGeneratingProject.value || _isPlanning.value) return
        val cleanPrompt = (overridePrompt ?: _promptText.value).trim()
        if (cleanPrompt.isEmpty()) return

        _studioError.value = null
        _statusMessage.value = null
        if (overridePrompt == null) {
            _promptText.value = ""
        }

        viewModelScope.launch {
            repository.saveToClipboard(
                label = "Studio-Prompt: ${cleanPrompt.take(26)}",
                content = cleanPrompt,
                source = "STUDIO"
            )
        }

        if (_stepByStepMode.value) {
            createStepPlan(cleanPrompt)
        } else {
            buildDirectly(cleanPrompt)
        }
    }

    private fun createStepPlan(cleanPrompt: String) {
        val current = activeProject.value
        val assetCount = activeAssetCount()
        viewModelScope.launch {
            _isPlanning.value = true
            try {
                val plan = aiService.planStudioBuildSteps(
                    prompt = cleanPrompt,
                    existingProject = current,
                    assetCount = assetCount
                )
                _plannedSteps.value = plan.steps
                _planSummary.value = plan.summary.ifBlank { "${plan.projectTitle}: ${plan.steps.size} Bauschritte bereit" }
                if (current != null) {
                    repository.saveStudioProject(
                        current.copy(
                            buildStepsJson = encodeBuildSteps(plan.steps),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _studioError.value = "Planung hat zu lange gedauert. Bitte erneut versuchen."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Step planning failed", e)
                _studioError.value = e.localizedMessage ?: "Planung fehlgeschlagen."
            } finally {
                _isPlanning.value = false
            }
        }
    }

    fun updateStepInstruction(index: Int, newInstruction: String) {
        val updated = _plannedSteps.value.mapIndexed { i, step ->
            if (i == index) step.copy(instruction = newInstruction) else step
        }
        _plannedSteps.value = updated
        persistStepsIfProjectExists(updated)
    }

    fun skipStep(index: Int) {
        val updated = _plannedSteps.value.mapIndexed { i, step ->
            if (i == index && step.status == "PENDING") step.copy(status = "DONE") else step
        }
        _plannedSteps.value = updated
        persistStepsIfProjectExists(updated)
    }

    fun clearPlan() {
        _plannedSteps.value = emptyList()
        _planSummary.value = null
        persistStepsIfProjectExists(emptyList())
    }

    fun executeNextStep() {
        if (_isGeneratingProject.value || _isPlanning.value) return
        val nextIndex = _plannedSteps.value.indexOfFirst { it.status == "PENDING" || it.status == "FAILED" }
        if (nextIndex < 0) return

        viewModelScope.launch {
            runSinglePlannedStep(nextIndex)
        }
    }

    fun executeAllRemainingSteps() {
        if (_isGeneratingProject.value || _isPlanning.value) return
        viewModelScope.launch {
            while (true) {
                val nextIndex = _plannedSteps.value.indexOfFirst {
                    it.status == "PENDING" || it.status == "FAILED"
                }
                if (nextIndex < 0) break
                val ok = runSinglePlannedStep(nextIndex)
                if (!ok) break
            }
        }
    }

    private suspend fun runSinglePlannedStep(index: Int): Boolean {
        val step = _plannedSteps.value.getOrNull(index) ?: return false
        _studioError.value = null
        _generatedCharCount.value = 0

        val markedInProgress = _plannedSteps.value.mapIndexed { i, s ->
            if (i == index) s.copy(status = "IN_PROGRESS") else s
        }
        _plannedSteps.value = markedInProgress

        _isGeneratingProject.value = true
        return try {
            val current = activeProject.value
            if (current != null) {
                repository.saveStudioSnapshot(
                    projectId = current.id,
                    title = current.title,
                    htmlCode = current.htmlCode,
                    note = "Vor Schritt ${index + 1}: ${step.title}"
                )
            }

            val assetPaths = if (current != null) {
                repository.parseStringListJson(current.assetPathsJson)
            } else {
                _pendingAssetPaths.value
            }
            val placeholders = assetPaths.indices.map { "{{ASSET_${it + 1}}}" }

            val stepPrompt = """
                Setze gezielt folgenden Bauschritt um (Schritt ${index + 1}/${_plannedSteps.value.size}):
                Titel: ${step.title}
                Aufgabe: ${step.instruction}
            """.trimIndent()

            val generated = aiService.generateOrUpdateStudioProject(
                prompt = stepPrompt,
                existingProject = current,
                assetPlaceholders = placeholders,
                onProgressChars = { _generatedCharCount.value = it }
            )

            val doneSteps = _plannedSteps.value.mapIndexed { i, s ->
                if (i == index) s.copy(status = "DONE") else s
            }
            _plannedSteps.value = doneSteps

            val now = System.currentTimeMillis()
            val entity = if (current != null) {
                current.copy(
                    title = generated.title,
                    description = generated.description,
                    kind = generated.kind,
                    controlsHint = generated.controlsHint,
                    htmlCode = generated.htmlCode,
                    composeCode = null,
                    lastPrompt = step.title,
                    buildStepsJson = encodeBuildSteps(doneSteps),
                    updatedAt = now
                )
            } else {
                StudioProjectEntity(
                    title = generated.title,
                    description = generated.description,
                    kind = generated.kind,
                    controlsHint = generated.controlsHint,
                    htmlCode = generated.htmlCode,
                    lastPrompt = step.title,
                    assetPathsJson = repository.encodeStringListJson(assetPaths),
                    buildStepsJson = encodeBuildSteps(doneSteps),
                    createdAt = now,
                    updatedAt = now
                )
            }
            val savedId = repository.saveStudioProject(entity)
            repository.saveToClipboard(
                label = "${entity.title} (${step.title})",
                content = entity.htmlCode,
                source = "STUDIO"
            )
            _activeProjectId.value = savedId
            _pendingAssetPaths.value = emptyList()
            _statusMessage.value = "Schritt ${index + 1} erledigt & in Zwischenablage gespeichert!"
            true
        } catch (e: TimeoutCancellationException) {
            _plannedSteps.value = _plannedSteps.value.mapIndexed { i, s ->
                if (i == index) s.copy(status = "FAILED") else s
            }
            _studioError.value = "Zeitüberschreitung bei Schritt ${index + 1}. Bitte erneut probieren."
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Step execution failed", e)
            _plannedSteps.value = _plannedSteps.value.mapIndexed { i, s ->
                if (i == index) s.copy(status = "FAILED") else s
            }
            _studioError.value = e.localizedMessage ?: "Schritt ${index + 1} fehlgeschlagen."
            false
        } finally {
            _isGeneratingProject.value = false
        }
    }

    private fun buildDirectly(cleanPrompt: String) {
        val current = activeProject.value
        _generatedCharCount.value = 0

        viewModelScope.launch {
            _isGeneratingProject.value = true
            try {
                if (current != null) {
                    repository.saveStudioSnapshot(
                        projectId = current.id,
                        title = current.title,
                        htmlCode = current.htmlCode,
                        note = "Vor Änderung: ${cleanPrompt.take(40)}"
                    )
                }

                val assetPaths = if (current != null) {
                    repository.parseStringListJson(current.assetPathsJson)
                } else {
                    _pendingAssetPaths.value
                }
                val placeholders = assetPaths.indices.map { "{{ASSET_${it + 1}}}" }

                val generated = aiService.generateOrUpdateStudioProject(
                    prompt = cleanPrompt,
                    existingProject = current,
                    assetPlaceholders = placeholders,
                    onProgressChars = { count -> _generatedCharCount.value = count }
                )

                val now = System.currentTimeMillis()
                val entity = if (current != null) {
                    current.copy(
                        title = generated.title,
                        description = generated.description,
                        kind = generated.kind,
                        controlsHint = generated.controlsHint,
                        htmlCode = generated.htmlCode,
                        composeCode = null,
                        lastPrompt = cleanPrompt,
                        updatedAt = now
                    )
                } else {
                    StudioProjectEntity(
                        title = generated.title,
                        description = generated.description,
                        kind = generated.kind,
                        controlsHint = generated.controlsHint,
                        htmlCode = generated.htmlCode,
                        lastPrompt = cleanPrompt,
                        assetPathsJson = repository.encodeStringListJson(assetPaths),
                        createdAt = now,
                        updatedAt = now
                    )
                }
                val savedId = repository.saveStudioProject(entity)
                repository.saveToClipboard(
                    label = generated.title,
                    content = entity.htmlCode,
                    source = "STUDIO"
                )
                _activeProjectId.value = savedId
                _pendingAssetPaths.value = emptyList()
                _statusMessage.value = "\"${generated.title}\" bereit & in Zwischenablage gespeichert!"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Studio generation timed out", e)
                _studioError.value = "Zeitüberschreitung beim Generieren. Bitte kürzeren Wunsch probieren."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Studio generation failed", e)
                _studioError.value = e.localizedMessage ?: "Projekt konnte nicht erstellt werden."
            } finally {
                _isGeneratingProject.value = false
            }
        }
    }

    fun applyManualHtmlEdit(newHtmlCode: String) {
        val current = activeProject.value ?: return
        var trimmed = newHtmlCode.trim()
        if (trimmed.isEmpty()) return

        val oldLiveUrl = StudioProjectImporter.extractLiveUrl(current.htmlCode)
        val newLiveUrl = StudioProjectImporter.extractLiveUrl(trimmed)
        if (oldLiveUrl != null && oldLiveUrl == newLiveUrl) {
            val oldBody = current.htmlCode.substringAfter("-->", "").trim()
            val newBody = trimmed.substringAfter("-->", "").trim()
            if (oldBody != newBody && newBody.isNotEmpty()) {
                trimmed = newBody
            }
        }

        viewModelScope.launch {
            repository.saveStudioSnapshot(
                projectId = current.id,
                title = current.title,
                htmlCode = current.htmlCode,
                note = "Vor manuellem Code-Edit"
            )
            repository.saveStudioProject(
                current.copy(
                    htmlCode = trimmed,
                    updatedAt = System.currentTimeMillis()
                )
            )
            repository.saveToClipboard(
                label = "${current.title} (Edit)",
                content = trimmed,
                source = "STUDIO"
            )
            _statusMessage.value = "Code übernommen & in Zwischenablage gespeichert!"
        }
    }

    fun restoreSnapshot(snapshot: StudioSnapshotEntity) {
        val current = activeProject.value ?: return
        viewModelScope.launch {
            repository.saveStudioSnapshot(
                projectId = current.id,
                title = current.title,
                htmlCode = current.htmlCode,
                note = "Sicherung vor Wiederherstellung"
            )
            repository.saveStudioProject(
                current.copy(
                    htmlCode = snapshot.htmlCode,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _statusMessage.value = "Stand wiederhergestellt (${snapshot.note})"
        }
    }

    fun generateComposeSource() {
        val project = activeProject.value ?: return
        if (_isGeneratingCompose.value) return
        _studioError.value = null

        viewModelScope.launch {
            _isGeneratingCompose.value = true
            try {
                val kotlinCode = aiService.generateAndroidComposeCode(project)
                repository.saveStudioProject(
                    project.copy(
                        composeCode = kotlinCode,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                repository.saveToClipboard(
                    label = "${project.title} (Compose)",
                    content = kotlinCode,
                    source = "STUDIO"
                )
                _statusMessage.value = "Compose-Code generiert & in Zwischenablage gespeichert!"
            } catch (e: TimeoutCancellationException) {
                _studioError.value = "Zeitüberschreitung bei der Compose-Generierung."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Compose code generation failed", e)
                _studioError.value = e.localizedMessage ?: "Compose-Code fehlgeschlagen."
            } finally {
                _isGeneratingCompose.value = false
            }
        }
    }

    fun exportHtmlToUri(context: Context, uri: Uri, project: StudioProjectEntity) {
        viewModelScope.launch {
            try {
                val resolved = repository.resolveHtmlAssets(project.htmlCode, project.assetPathsJson)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(resolved.toByteArray(StandardCharsets.UTF_8))
                    } ?: throw IllegalStateException("Datei konnte nicht geöffnet werden.")
                }
                _statusMessage.value = "HTML5-Spiel/App erfolgreich gespeichert!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioError.value = "Export fehlgeschlagen: ${e.localizedMessage}"
            }
        }
    }

    fun exportAndroidZipToUri(context: Context, uri: Uri, project: StudioProjectEntity) {
        viewModelScope.launch {
            try {
                val resolved = repository.resolveHtmlAssets(project.htmlCode, project.assetPathsJson)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        AndroidProjectZipExporter.writeAndroidProjectZip(project, resolved, out)
                    } ?: throw IllegalStateException("ZIP-Datei konnte nicht geöffnet werden.")
                }
                _statusMessage.value = "Android-APK-Projekt (.zip) exportiert!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioError.value = "ZIP-Export fehlgeschlagen: ${e.localizedMessage}"
            }
        }
    }

    fun shareHtml(context: Context, project: StudioProjectEntity) {
        viewModelScope.launch {
            try {
                val resolved = repository.resolveHtmlAssets(project.htmlCode, project.assetPathsJson)
                val intent = withContext(Dispatchers.IO) {
                    AndroidProjectZipExporter.buildShareHtmlIntent(context, project, resolved)
                }
                context.startActivity(android.content.Intent.createChooser(intent, "HTML-Projekt teilen"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioError.value = "Teilen fehlgeschlagen: ${e.localizedMessage}"
            }
        }
    }

    fun shareAndroidZip(context: Context, project: StudioProjectEntity) {
        viewModelScope.launch {
            try {
                val resolved = repository.resolveHtmlAssets(project.htmlCode, project.assetPathsJson)
                val intent = withContext(Dispatchers.IO) {
                    AndroidProjectZipExporter.buildShareZipIntent(context, project, resolved)
                }
                context.startActivity(
                    android.content.Intent.createChooser(intent, "Android-APK-Projekt teilen")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioError.value = "ZIP-Teilen fehlgeschlagen: ${e.localizedMessage}"
            }
        }
    }

    fun dismissBanner() {
        _studioError.value = null
        _statusMessage.value = null
    }

    fun setAutoClipboardEnabled(enabled: Boolean) {
        repository.setAutoClipboardEnabled(enabled)
        _statusMessage.value = if (enabled) "Auto-Zwischenablage aktiv" else "Auto-Zwischenablage pausiert"
    }

    fun readSystemClipboardText(): String? = repository.readSystemClipboardText()

    fun syncFromSystemClipboard(onlyIfAuto: Boolean = false) {
        viewModelScope.launch {
            repository.captureSystemClipboardIfNew(onlyIfAuto = onlyIfAuto)
        }
    }

    fun saveCopiedText(label: String, content: String, showToast: Boolean = true) {
        viewModelScope.launch {
            repository.saveToClipboard(label, content, "STUDIO", forceSystemCopy = true)
            if (showToast) {
                _statusMessage.value = "In Zwischenablage gespeichert!"
            }
        }
    }

    fun copyClipboardEntry(entry: ClipboardEntryEntity) {
        viewModelScope.launch {
            repository.saveToClipboard(entry.label, entry.content, entry.source, forceSystemCopy = true)
            _statusMessage.value = "In Geräte-Zwischenablage kopiert!"
        }
    }

    fun insertIntoPrompt(text: String) {
        val current = _promptText.value
        _promptText.value = if (current.isBlank()) text else "$current\n$text"
    }

    fun deleteClipboardEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteClipboardEntry(id)
        }
    }

    fun clearClipboardEntries() {
        viewModelScope.launch {
            repository.clearClipboardEntries()
        }
    }

    private fun persistStepsIfProjectExists(steps: List<StudioBuildStep>) {
        val current = activeProject.value ?: return
        viewModelScope.launch {
            repository.saveStudioProject(
                current.copy(
                    buildStepsJson = encodeBuildSteps(steps),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun parseBuildSteps(json: String): List<StudioBuildStep> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = obj.optString("title", "").trim()
                val inst = obj.optString("instruction", "").trim()
                val status = obj.optString("status", "PENDING")
                if (title.isNotEmpty() && inst.isNotEmpty()) {
                    StudioBuildStep(title = title, instruction = inst, status = status)
                } else null
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBuildSteps(steps: List<StudioBuildStep>): String {
        val arr = JSONArray()
        steps.forEach { step ->
            arr.put(
                JSONObject().apply {
                    put("title", step.title)
                    put("instruction", step.instruction)
                    put("status", step.status)
                }
            )
        }
        return arr.toString()
    }

    companion object {
        fun provideFactory(appContext: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val db = UnlimitDatabase.getInstance(appContext)
                val repo = UnlimitRepository(appContext, db.unlimitDao())
                val ai = GeminiAiService()
                StudioViewModel(repo, ai)
            }
        }
    }
}
