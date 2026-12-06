package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.StudioProjectEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChatHistoryTurn(
    val isUser: Boolean,
    val text: String,
    val bitmap: Bitmap? = null
)

data class GeneratedStudioProject(
    val title: String,
    val description: String,
    val kind: String,
    val controlsHint: String,
    val htmlCode: String
)

data class StudioBuildStep(
    val title: String,
    val instruction: String,
    val status: String = "PENDING" // PENDING, IN_PROGRESS, DONE, FAILED
)

data class GeneratedBuildPlan(
    val projectTitle: String,
    val summary: String,
    val kind: String,
    val steps: List<StudioBuildStep>
)

class GeminiAiService {

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
        temperatureValue: Float
    ): GenerativeModel {
        val trimmedSystem = systemPrompt.trim()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = temperatureValue.coerceIn(0f, 2f)
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = if (trimmedSystem.isNotEmpty()) {
                content { text(trimmedSystem) }
            } else {
                null
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChatReply(
        historyTurns: List<ChatHistoryTurn>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        systemPrompt: String,
        temperature: Float
    ): Flow<String> = flow {
        val primary = createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = systemPrompt,
            temperatureValue = temperature
        )
        val fallback = createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = systemPrompt,
            temperatureValue = temperature
        )

        val sdkHistory: List<Content> = historyTurns.mapNotNull { turn ->
            val cleanText = turn.text.trim()
            if (cleanText.isEmpty() && turn.bitmap == null) {
                null
            } else {
                content(role = if (turn.isUser) "user" else "model") {
                    turn.bitmap?.let { image(it) }
                    if (cleanText.isNotEmpty()) {
                        text(cleanText)
                    } else if (turn.bitmap != null) {
                        text("Analysiere dieses Bild.")
                    }
                }
            }
        }

        val currentPromptContent = content("user") {
            attachedBitmap?.let { image(it) }
            val promptText = userPrompt.trim().ifEmpty {
                "Bitte analysiere dieses Bild detailliert und hilfreich auf Deutsch."
            }
            text(promptText)
        }

        var usedFallback = false
        val fullReply = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val accumulated = StringBuilder()
                val chat = primary.startChat(history = sdkHistory)
                chat.sendMessageStream(currentPromptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary chat stream timed out; failing over to gemini-3.5-flash-lite", e)
            usedFallback = true
            ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary chat stream failed transiently; failing over", e)
            usedFallback = true
            ""
        }

        val finalReply = if (usedFallback) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val accumulated = StringBuilder()
                val chat = fallback.startChat(history = sdkHistory)
                chat.sendMessageStream(currentPromptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
        } else {
            fullReply
        }

        if (finalReply.isBlank()) {
            throw IllegalStateException("Das KI-Modell hat keine Antwort zurückgegeben.")
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        sourceBitmap: Bitmap? = null
    ): Bitmap {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty() || sourceBitmap != null) {
            "Bitte gib eine Beschreibung für das Bild ein."
        }

        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            if (sourceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(sourceBitmap)
                        text(cleanPrompt.ifEmpty { "Verbessere und veredle dieses Bild kreativ." })
                    }
                )
            } else {
                imageModel.generateContent(cleanPrompt)
            }
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException(
                "Es wurde kein Bild erzeugt. Hinweis: Die KI-Bildgenerierung erfordert im Firebase-Projekt den Blaze-Tarif."
            )
    }

    suspend fun suggestTitle(firstPrompt: String): String {
        val clean = firstPrompt.trim()
        if (clean.length <= 36) return clean.ifEmpty { "Neuer Chat" }
        return try {
            val fastModel = createTextModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                systemPrompt = "Erstelle einen sehr kurzen Chat-Titel mit maximal 4 Wörtern ohne Anführungszeichen.",
                temperatureValue = 0.3f
            )
            val result = withTimeout(10_000L) {
                fastModel.generateContent(clean.take(240)).text.orEmpty().trim()
            }
            result.lines().firstOrNull()?.take(42)?.ifBlank { null }
                ?: clean.take(36).trimEnd() + "…"
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            clean.take(36).trimEnd() + "…"
        }
    }

    private val studioSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Kurzer prägnanter Titel des Spiels oder der App (max 28 Zeichen)"),
                "description" to Schema.string(description = "Kurze deutsche Beschreibung in 1-2 Sätzen"),
                "kind" to Schema.enumeration(
                    values = listOf("GAME", "APP"),
                    description = "GAME für Spiele, APP für Werkzeuge und Mini-Apps"
                ),
                "controlsHint" to Schema.string(description = "Kurzer Steuerungs-Hinweis für Touchscreen und Tastatur"),
                "htmlCode" to Schema.string(
                    description = "Vollständiges, eigenständiges HTML5-Dokument inklusive <style> und <script>, komplett offline lauffähig ohne externe CDNs, responsiv für Smartphone-Touchscreens"
                )
            )
        )
    }

    private fun createStudioModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val studioInstruction = """
            Du bist UnlimitAI Studio-Architekt. Deine Aufgabe ist es, sofort spielbare HTML5/Canvas/JavaScript-Spiele und interaktive Mini-Apps als eine einzige eigenständige HTML-Datei zu bauen.
            Regeln für htmlCode:
            1. Beginne mit <!DOCTYPE html> und binde <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"> ein.
            2. KEINE externen Skripte, Schriften, Bilder oder CDN-Links (muss 100% offline in einer Android-WebView laufen).
            3. Optimiere für Mobilgeräte im Hochformat: nutze touch-action: none auf Spielflächen, große Touch-Buttons oder Wisch-/Tipp-Steuerung direkt auf dem Bildschirm. Wenn Texteingaben nötig sind, verwende immer echte HTML <input>/<textarea>-Felder, damit die normale Handy-Tastatur des Nutzers erscheint (baue niemals eine eigene HTML-Bildschirmtastatur nach).
            4. Für Spiele: flüssige requestAnimationFrame-Schleife, Score/Highscore (via localStorage mit try/catch), Start-/Game-Over-Bildschirm und Neustart-Button.
            5. Moderner Dark-Look mit leuchtenden Akzenten (Standard: tiefes Dunkel #090608 und Karmesin-Rot #FF2A4B, sofern nicht anders gewünscht).
            6. Halte den Code sauber, fehlerfrei und kompakt (ca. 120-260 Zeilen), damit keine Syntaxfehler auftreten.
        """.trimIndent()

        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = studioSchema
                maxOutputTokens = 8192
                temperature = 0.45f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(studioInstruction) }
        )
    }

    suspend fun generateOrUpdateStudioProject(
        prompt: String,
        existingProject: StudioProjectEntity?,
        assetPlaceholders: List<String> = emptyList(),
        onProgressChars: (Int) -> Unit
    ): GeneratedStudioProject {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Bitte beschreibe dein Spiel oder deine App." }

        val primary = createStudioModel("gemini-4-hydrogen", ThinkingLevel.LOW)
        val fallback = createStudioModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)

        val assetSection = if (assetPlaceholders.isNotEmpty()) {
            """
            Verfügbare lokale Bild-Assets des Nutzers (verwende diese Platzhalter genau so in img.src = "..." oder <img src="...">):
            ${assetPlaceholders.joinToString(", ")}
            """.trimIndent()
        } else ""

        val fullPrompt = if (existingProject != null) {
            """
            Überarbeite und verbessere das bestehende Projekt "${existingProject.title}" (${existingProject.kind}) gemäß dem Wunsch des Nutzers.
            Änderungswunsch: $cleanPrompt
            $assetSection

            Aktueller HTML5-Code als Ausgangsbasis:
            ${existingProject.htmlCode}
            """.trimIndent()
        } else {
            """
            Erstelle ein komplettes, sofort spielbares bzw. nutzbares Projekt auf Deutsch für folgende Idee:
            $cleanPrompt
            $assetSection
            """.trimIndent()
        }

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Das KI-Modell hat keinen Projekt-Code zurückgegeben.")
        }

        val json = JSONObject(jsonString)
        val title = json.optString("title", "Unlimit Projekt").trim().ifBlank { "Unlimit Projekt" }
        val description = json.optString("description", "").trim()
        val kind = json.optString("kind", "GAME").uppercase().let {
            if (it == "APP") "APP" else "GAME"
        }
        val controlsHint = json.optString("controlsHint", "Tippen oder Wischen zum Steuern").trim()
        val htmlCode = json.optString("htmlCode", "").trim()

        if (htmlCode.isBlank()) {
            throw IllegalStateException("Im generierten Projekt fehlt der HTML-Code.")
        }

        return GeneratedStudioProject(
            title = title,
            description = description,
            kind = kind,
            controlsHint = controlsHint,
            htmlCode = htmlCode
        )
    }

    suspend fun convertImportedCodeToStudioProject(
        suggestedTitle: String,
        sourceCodeBundle: String,
        onProgressChars: (Int) -> Unit
    ): GeneratedStudioProject {
        val cleanCode = sourceCodeBundle.trim()
        require(cleanCode.isNotEmpty()) { "Es wurde kein Quellcode zum Importieren gefunden." }

        val primary = createStudioModel("gemini-4-hydrogen", ThinkingLevel.LOW)
        val fallback = createStudioModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)

        val conversionPrompt = """
            Der Nutzer importiert sein bestehendes Spiel/Projekt namens "$suggestedTitle" in UnlimitAI Studio, um es hier weiterzuspielen und Schritt für Schritt auszubauen.
            Wandle den folgenden Quellcode (React/TSX, Kotlin/Compose, JavaScript o. ä.) möglichst originalgetreu in ein sofort lauffähiges, eigenständiges HTML5/Canvas/JS-Spiel bzw. eine App (inkl. Touch-Steuerung und gleicher Spielmechanik) um.

            Importierter Quellcode:
            $cleanCode
        """.trimIndent()

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(conversionPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Das KI-Modell konnte den importierten Code nicht umwandeln.")
        }

        val json = JSONObject(jsonString)
        val title = json.optString("title", suggestedTitle).trim().ifBlank { suggestedTitle }
        val description = json.optString("description", "Importiertes Projekt").trim()
        val kind = json.optString("kind", "GAME").uppercase().let {
            if (it == "APP") "APP" else "GAME"
        }
        val controlsHint = json.optString("controlsHint", "Tippen oder Wischen zum Steuern").trim()
        val htmlCode = json.optString("htmlCode", "").trim()

        if (htmlCode.isBlank()) {
            throw IllegalStateException("Beim Import ist kein HTML5-Code entstanden.")
        }

        return GeneratedStudioProject(
            title = title,
            description = description,
            kind = kind,
            controlsHint = controlsHint,
            htmlCode = htmlCode
        )
    }

    suspend fun generateAndroidComposeCode(project: StudioProjectEntity): String {
        val systemPrompt = """
            Du bist ein erfahrener Android Kotlin & Jetpack Compose Entwickler.
            Erstelle eine vollständige, eigenständige Kotlin-Datei (Package com.unlimit.generated) mit einem spielbaren bzw. interaktiven Jetpack Compose Screen für die beschriebene App/das Spiel.
            Liefere ausschließlich sauberen Kotlin-Quellcode ohne einleitenden Text oder Markdown-Erklärungen.
        """.trimIndent()

        val primary = createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = systemPrompt,
            temperatureValue = 0.25f
        )
        val fallback = createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = systemPrompt,
            temperatureValue = 0.25f
        )

        val requestPrompt = """
            Schreibe eine eigenständige Jetpack Compose Umsetzung für:
            Titel: ${project.title}
            Typ: ${project.kind}
            Beschreibung: ${project.description}
            Ursprüngliche Idee: ${project.lastPrompt}
            Steuerung: ${project.controlsHint}
        """.trimIndent()

        val result = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(requestPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        return result.trim()
            .removePrefix("```kotlin")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
            .ifBlank { throw IllegalStateException("Es konnte kein Kotlin-Compose-Code erzeugt werden.") }
    }

    private val buildPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "projectTitle" to Schema.string(description = "Kurzer Titel des geplanten Spiels oder der App"),
                "summary" to Schema.string(description = "Kurze Zusammenfassung des Plans in 1 Satz"),
                "kind" to Schema.enumeration(values = listOf("GAME", "APP")),
                "steps" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Kurzer Schritt-Titel, z. B. Spielfeld & Steuerung bauen"),
                            "instruction" to Schema.string(description = "Konkrete technische Anweisung was in diesem Schritt umgesetzt wird")
                        )
                    ),
                    description = "3 bis 5 logische Bauschritte in sinnvoller Reihenfolge"
                )
            )
        )
    }

    suspend fun planStudioBuildSteps(
        prompt: String,
        existingProject: StudioProjectEntity?,
        assetCount: Int
    ): GeneratedBuildPlan {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Bitte beschreibe, was Schritt für Schritt gebaut werden soll." }

        val planInstruction = """
            Du bist UnlimitAI Projekt-Planer. Zerlege die Idee oder Änderungsanweisung des Nutzers in 3 bis 5 klare, logische Bauschritte (z. B. 1. Grundgerüst & Spielfeld, 2. Spielersteuerung & Physik, 3. Gegner/Ziele & Punkte, 4. Effekte, Sound & Feinschliff).
            Jeder Schritt muss eigenständig testbar sein. Antworte auf Deutsch.
        """.trimIndent()

        fun createPlanner(modelName: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = buildPlanSchema
                maxOutputTokens = 4096
                temperature = 0.3f
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content { text(planInstruction) }
        )

        val plannerPrompt = if (existingProject != null) {
            """
            Bestehendes Projekt: "${existingProject.title}" (${existingProject.kind})
            Beschreibung: ${existingProject.description}
            Vorhandene Bild-Assets: $assetCount
            Neue Anweisung des Nutzers (was/wie/wo ändern): $cleanPrompt
            """.trimIndent()
        } else {
            """
            Neues Projekt planen für: $cleanPrompt
            Vorhandene Bild-Assets: $assetCount
            """.trimIndent()
        }

        val jsonStr = runWithFallback(
            createPlanner("gemini-4-hydrogen", ThinkingLevel.LOW),
            createPlanner("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(plannerPrompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        val title = obj.optString("projectTitle", existingProject?.title ?: "Neues Projekt").trim()
        val summary = obj.optString("summary", "").trim()
        val kind = obj.optString("kind", existingProject?.kind ?: "GAME").uppercase().let {
            if (it == "APP") "APP" else "GAME"
        }
        val stepsArray = obj.optJSONArray("steps")
        val steps = if (stepsArray != null) {
            (0 until stepsArray.length()).mapNotNull { i ->
                val item = stepsArray.optJSONObject(i) ?: return@mapNotNull null
                val sTitle = item.optString("title", "").trim()
                val sInst = item.optString("instruction", "").trim()
                if (sTitle.isNotEmpty() && sInst.isNotEmpty()) {
                    StudioBuildStep(title = sTitle, instruction = sInst, status = "PENDING")
                } else null
            }
        } else emptyList()

        if (steps.isEmpty()) {
            throw IllegalStateException("Es konnten keine Bauschritte geplant werden.")
        }

        return GeneratedBuildPlan(
            projectTitle = title,
            summary = summary,
            kind = kind,
            steps = steps
        )
    }
}
