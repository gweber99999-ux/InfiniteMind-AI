package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import com.example.data.local.AiPersonaEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ClipboardEntryEntity
import com.example.data.local.StudioProjectEntity
import com.example.data.local.StudioSnapshotEntity
import com.example.data.local.UnlimitDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class UnlimitRepository(
    private val context: Context,
    private val dao: UnlimitDao
) {
    private val imageDir: File by lazy {
        File(context.filesDir, "unlimit_images").apply { mkdirs() }
    }

    val personas: Flow<List<AiPersonaEntity>> = dao.observePersonas()
    val sessions: Flow<List<ChatSessionEntity>> = dao.observeSessions()
    val studioProjects: Flow<List<StudioProjectEntity>> = dao.observeStudioProjects()
    val clipboardEntries: Flow<List<ClipboardEntryEntity>> = dao.observeClipboardEntries()

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences("unlimit_prefs", Context.MODE_PRIVATE)
    }

    init {
        initAutoClipboardPref(prefs.getBoolean("auto_clipboard_enabled", true))
    }

    val autoClipboardEnabled: StateFlow<Boolean>
        get() = sharedAutoClipboard.asStateFlow()

    fun setAutoClipboardEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_clipboard_enabled", enabled).apply()
        sharedAutoClipboard.value = enabled
    }

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessagesForSession(sessionId)

    suspend fun ensureDefaultPersonasSeeded() {
        if (dao.getPersonaCount() == 0) {
            val defaults = listOf(
                AiPersonaEntity(
                    name = "Unlimit Core",
                    tagline = "Allround-KI für Wissen, Alltag, Analyse & Code",
                    systemPrompt = "Du bist UnlimitAI, eine extrem hilfreiche, präzise und vielseitige KI ohne künstliche Einschränkungen bei Kreativität und Hilfsbereitschaft. Antworte klar strukturiert auf Deutsch (außer der Nutzer schreibt in einer anderen Sprache) und liefere bei Code-Fragen saubere, vollständige Code-Beispiele in Markdown-Codeblöcken.",
                    iconKey = "spark",
                    temperature = 0.7f,
                    isDefault = true
                ),
                AiPersonaEntity(
                    name = "Code-Architekt",
                    tagline = "Senior Software Engineer für Kotlin, Python, Web & Architektur",
                    systemPrompt = "Du bist ein erfahrener Senior Software Architect. Erkläre Konzepte prägnant, finde Bugs systematisch, schlage moderne Best Practices vor und schreibe sauberen, gut kommentierten Code in Markdown-Blöcken.",
                    iconKey = "code",
                    temperature = 0.35f,
                    isDefault = true
                ),
                AiPersonaEntity(
                    name = "Kreativ-Direktor",
                    tagline = "Storytelling, Brainstorming, Konzepte & Bild-Prompts",
                    systemPrompt = "Du bist ein visionärer Kreativ-Direktor und Autor. Entwickle originelle Ideen, packende Texte, visuelle Bildkonzepte und inspirierende Perspektiven mit lebendiger Sprache.",
                    iconKey = "palette",
                    temperature = 1.05f,
                    isDefault = true
                ),
                AiPersonaEntity(
                    name = "Erklär-Profi",
                    tagline = "Komplexe Themen einfach, logisch und schrittweise erklärt",
                    systemPrompt = "Du bist ein brillanter Tutor. Zerlege komplexe wissenschaftliche, mathematische oder technische Themen in verständliche Schritte mit anschaulichen Analogien und prüfe, ob alles nachvollziehbar ist.",
                    iconKey = "school",
                    temperature = 0.55f,
                    isDefault = true
                )
            )
            dao.insertPersonas(defaults)
        }
    }

    suspend fun getPersonaOrDefault(personaId: Long): AiPersonaEntity? =
        dao.getPersonaById(personaId) ?: dao.getFirstPersona()

    suspend fun getFirstPersona(): AiPersonaEntity? = dao.getFirstPersona()

    suspend fun savePersona(persona: AiPersonaEntity): Long {
        return if (persona.id == 0L) {
            dao.insertPersona(persona)
        } else {
            dao.updatePersona(persona)
            persona.id
        }
    }

    suspend fun deletePersona(id: Long) {
        dao.deletePersonaById(id)
    }

    suspend fun createSession(title: String, personaId: Long): Long {
        val now = System.currentTimeMillis()
        return dao.insertSession(
            ChatSessionEntity(
                title = title,
                personaId = personaId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun getSession(sessionId: Long): ChatSessionEntity? = dao.getSessionById(sessionId)

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        dao.updateSessionTitleAndTime(sessionId, title, System.currentTimeMillis())
    }

    suspend fun updateSessionPersona(sessionId: Long, personaId: Long) {
        dao.updateSessionPersona(sessionId, personaId, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: Long) {
        val messages = dao.getMessagesForSession(sessionId)
        withContext(Dispatchers.IO) {
            messages.mapNotNull { it.imagePath }.forEach { path ->
                runCatching { File(path).delete() }
            }
        }
        dao.deleteSessionById(sessionId)
    }

    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity> =
        dao.getMessagesForSession(sessionId)

    suspend fun addMessage(
        sessionId: Long,
        role: String,
        text: String,
        imagePath: String? = null,
        isGeneratedImage: Boolean = false,
        errorMessage: String? = null
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                text = text,
                imagePath = imagePath,
                isGeneratedImage = isGeneratedImage,
                errorMessage = errorMessage,
                timestamp = now
            )
        )
        dao.touchSession(sessionId, now)
        return id
    }

    suspend fun deleteMessage(messageId: Long) {
        dao.deleteMessageById(messageId)
    }

    suspend fun persistBitmapToAppStorage(bitmap: Bitmap, prefix: String = "img"): String =
        withContext(Dispatchers.IO) {
            val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 1280)
            val file = File(imageDir, "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        }

    suspend fun importUriToAppStorage(uri: Uri): Pair<String, Bitmap> =
        withContext(Dispatchers.IO) {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            val scaled = scaleBitmapIfNeeded(rawBitmap, maxDim = 1024)
            val file = File(imageDir, "attach_${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            file.absolutePath to scaled
        }

    suspend fun loadBitmapFromPath(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, options)?.let {
            scaleBitmapIfNeeded(it, maxDim = 1024)
        }
    }

    suspend fun getStudioProject(id: Long): StudioProjectEntity? = dao.getStudioProjectById(id)

    suspend fun saveStudioProject(project: StudioProjectEntity): Long {
        return if (project.id == 0L) {
            dao.insertStudioProject(project)
        } else {
            dao.updateStudioProject(project)
            project.id
        }
    }

    suspend fun deleteStudioProject(id: Long) {
        dao.deleteStudioProjectById(id)
    }

    fun observeStudioSnapshots(projectId: Long): Flow<List<StudioSnapshotEntity>> =
        dao.observeStudioSnapshots(projectId)

    suspend fun saveStudioSnapshot(projectId: Long, title: String, htmlCode: String, note: String) {
        dao.insertStudioSnapshot(
            StudioSnapshotEntity(
                projectId = projectId,
                title = title,
                htmlCode = htmlCode,
                note = note
            )
        )
    }

    suspend fun deleteStudioSnapshot(snapshotId: Long) {
        dao.deleteStudioSnapshotById(snapshotId)
    }

    suspend fun importStudioSpriteUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val scaled = scaleBitmapIfNeeded(rawBitmap, maxDim = 512)
        val file = File(imageDir, "sprite_${UUID.randomUUID()}.png")
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        file.absolutePath
    }

    suspend fun resolveHtmlAssets(htmlCode: String, assetPathsJson: String): String =
        withContext(Dispatchers.IO) {
            val paths = parseStringListJson(assetPathsJson)
            if (paths.isEmpty()) return@withContext htmlCode
            var resolved = htmlCode
            paths.forEachIndexed { index, path ->
                val placeholder = "{{ASSET_${index + 1}}}"
                if (resolved.contains(placeholder)) {
                    val file = File(path)
                    if (file.exists()) {
                        val bytes = file.readBytes()
                        val mime = if (path.endsWith(".jpg", ignoreCase = true) ||
                            path.endsWith(".jpeg", ignoreCase = true)
                        ) "image/jpeg" else "image/png"
                        val dataUri = "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                        resolved = resolved.replace(placeholder, dataUri)
                    }
                }
            }
            resolved
        }

    fun parseStringListJson(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    fun encodeStringListJson(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    suspend fun saveToClipboard(
        label: String,
        content: String,
        source: String,
        forceSystemCopy: Boolean = false
    ) {
        val clean = content.trim()
        if (clean.isEmpty()) return

        val safeClipText = if (clean.length > 250_000) clean.take(250_000) else clean
        lastWrittenByApp = safeClipText

        withContext(Dispatchers.Main.immediate) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(label, safeClipText))
            }
        }
    }

    fun readSystemClipboardText(): String? {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            } else null
        }.getOrNull()
    }

    suspend fun captureSystemClipboardIfNew(onlyIfAuto: Boolean = false): String? {
        if (onlyIfAuto && !autoClipboardEnabled.value) return null

        val text = withContext(Dispatchers.Main.immediate) {
            readSystemClipboardText()
        } ?: return null

        if (onlyIfAuto && text == lastWrittenByApp) {
            return null
        }

        val latest = dao.getLatestClipboardEntry()
        if (latest == null || latest.content != text) {
            val inferredLabel = if (URL_EXTRACT_REGEX.containsMatchIn(text) && text.length < 300) {
                "Link vom Gerät"
            } else {
                "Vom Gerät übernommen"
            }
            dao.insertClipboardEntry(
                ClipboardEntryEntity(
                    label = inferredLabel,
                    content = text,
                    source = "SYSTEM"
                )
            )
            dao.trimClipboardEntries()
        }
        if (text != lastWrittenByApp) {
            lastWrittenByApp = null
        }
        return text
    }

    suspend fun deleteClipboardEntry(id: Long) {
        dao.deleteClipboardEntryById(id)
    }

    suspend fun clearClipboardEntries() {
        dao.clearClipboardEntries()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    companion object {
        private val URL_EXTRACT_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
        private val sharedAutoClipboard = MutableStateFlow(true)
        @Volatile
        private var prefInitialized = false
        @Volatile
        private var lastWrittenByApp: String? = null

        private fun initAutoClipboardPref(value: Boolean) {
            if (!prefInitialized) {
                sharedAutoClipboard.value = value
                prefInitialized = true
            }
        }

        fun extractFirstUrl(text: String?): String? {
            if (text.isNullOrBlank()) return null
            return URL_EXTRACT_REGEX.find(text)?.value?.trimEnd('.', ',', ';', ')', ']')
        }
    }
}
