package com.example.studio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

sealed class StudioImportResult {
    data class ReadyHtml(
        val title: String,
        val description: String,
        val kind: String,
        val htmlCode: String,
        val composeCode: String? = null
    ) : StudioImportResult()

    data class NeedsAiConversion(
        val suggestedTitle: String,
        val sourceCodeBundle: String,
        val originalComposeCode: String? = null
    ) : StudioImportResult()
}

object StudioProjectImporter {

    const val LIVE_URL_PREFIX = "<!-- UNLIMITAI_LIVE_URL:"

    private const val MAX_FILE_BYTES = 10 * 1024 * 1024
    private const val MAX_ZIP_UNCOMPRESSED_BYTES = 12 * 1024 * 1024
    private const val MAX_ZIP_ENTRIES = 300
    private const val MAX_CONVERSION_CHARS = 26_000

    private val IGNORED_ZIP_SEGMENTS = listOf(
        "__macosx/", ".git/", "node_modules/", "/build/", "build/", ".gradle/", ".idea/"
    )

    private val TEXT_EXTENSIONS = setOf(
        "html", "htm", "js", "mjs", "cjs", "css", "ts", "tsx", "jsx", "kt", "kts", "java", "json", "txt", "md", "xml"
    )

    private val IMAGE_MIME_BY_EXT = mapOf(
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "svg" to "image/svg+xml"
    )

    fun extractLiveUrl(html: String): String? {
        if (!html.startsWith(LIVE_URL_PREFIX)) return null
        val endIdx = html.indexOf("-->")
        if (endIdx <= LIVE_URL_PREFIX.length) return null
        return html.substring(LIVE_URL_PREFIX.length, endIdx).trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
    }

    fun extractBaseUrl(html: String): String? {
        val match = Regex("""<base[^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
    }

    fun importFromUrl(
        rawUrl: String,
        customTitle: String? = null
    ): StudioImportResult.ReadyHtml {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "Bitte gib eine Website URL ein." }

        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val parsedUri = runCatching { URI(normalized) }.getOrNull()
            ?: throw IllegalArgumentException("Ungültige Website URL.")
        val host = parsedUri.host?.takeIf { it.isNotBlank() && '.' in it }
            ?: throw IllegalArgumentException("Bitte gib eine gültige Domain (z. B. https://beispiel.de) ein.")

        val fallbackTitle = customTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: host.removePrefix("www.").substringBefore('.').replaceFirstChar { it.uppercase() }

        val fetchOutcome = runCatching { fetchUrlWithRedirects(normalized) }.getOrNull()
        val finalUrl = fetchOutcome?.first ?: normalized
        val fetchedHtml = fetchOutcome?.second

        val isLoginWall = finalUrl.contains("accounts.google.", ignoreCase = true)
        val hasHtmlBody = !fetchedHtml.isNullOrBlank() &&
            (fetchedHtml.contains("<html", ignoreCase = true) || fetchedHtml.contains("<body", ignoreCase = true) || fetchedHtml.contains("<canvas", ignoreCase = true))

        if (hasHtmlBody && !isLoginWall) {
            val rawHtml = fetchedHtml!!
            val title = customTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: extractHtmlTitle(rawHtml)
                ?: fallbackTitle
            val isSpaModuleShell = rawHtml.contains("type=\"module\"", ignoreCase = true) ||
                rawHtml.contains("type='module'", ignoreCase = true) ||
                rawHtml.contains("id=\"root\"", ignoreCase = true)

            if (isSpaModuleShell) {
                val liveWrapped = "$LIVE_URL_PREFIX$finalUrl -->\n$rawHtml"
                return StudioImportResult.ReadyHtml(
                    title = title.take(40),
                    description = "Live-Website / Web-App: $finalUrl",
                    kind = inferKindFromCode(rawHtml),
                    htmlCode = liveWrapped
                )
            }

            val enrichedHtml = injectBaseHrefIfMissing(
                inlineRemoteAssets(rawHtml, finalUrl),
                finalUrl
            )
            return StudioImportResult.ReadyHtml(
                title = title.take(40),
                description = "Importiert von $host",
                kind = inferKindFromCode(enrichedHtml),
                htmlCode = enrichedHtml
            )
        }

        val liveHtml = """
            $LIVE_URL_PREFIX$normalized -->
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>$fallbackTitle</title>
                <style>
                    body { background:#090608; color:#FFF7F7; font-family:sans-serif; display:flex; align-items:center; justify-content:center; height:100vh; margin:0; text-align:center; padding:24px; }
                    a { color:#FF2A4B; }
                </style>
            </head>
            <body>
                <div>
                    <h2>$fallbackTitle</h2>
                    <p>Wird geladen: <a href="$normalized">$normalized</a></p>
                </div>
            </body>
            </html>
        """.trimIndent()

        return StudioImportResult.ReadyHtml(
            title = fallbackTitle.take(40),
            description = "Live-Website: $normalized",
            kind = "APP",
            htmlCode = liveHtml
        )
    }

    private fun fetchUrlWithRedirects(startUrl: String): Pair<String, String?> {
        var currentUrl = startUrl
        repeat(5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9_000
                readTimeout = 12_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) UnlimitAI/1.0")
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim()
                    if (!location.isNullOrEmpty()) {
                        currentUrl = URI(currentUrl).resolve(location).toString()
                        return@repeat
                    }
                }
                if (code in 200..299) {
                    val text = conn.inputStream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            total += r
                            if (total > 3 * 1024 * 1024) break
                            out.write(buf, 0, r)
                        }
                        out.toByteArray().toString(StandardCharsets.UTF_8)
                    }
                    return currentUrl to text
                }
                return currentUrl to null
            } finally {
                conn.disconnect()
            }
        }
        return currentUrl to null
    }

    private fun inlineRemoteAssets(html: String, baseUrl: String): String {
        var result = html
        var fetchedCount = 0
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return html

        fun fetchSmallTextAsset(ref: String): String? {
            if (fetchedCount >= 5) return null
            val resolved = runCatching { baseUri.resolve(ref) }.getOrNull() ?: return null
            if (resolved.host != baseUri.host) return null
            fetchedCount++
            return runCatching {
                val conn = (resolved.toURL().openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5_000
                    readTimeout = 6_000
                }
                try {
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                            .takeIf { it.length <= 512_000 }
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }

        val cssRegex = Regex("""<link[^>]*rel=["']stylesheet["'][^>]*href=["']([^"']+)["'][^>]*/?>""", RegexOption.IGNORE_CASE)
        result = cssRegex.replace(result) { m ->
            val css = fetchSmallTextAsset(m.groupValues[1])
            if (css != null) "<style>\n$css\n</style>" else m.value
        }

        val jsRegex = Regex("""<script([^>]*)src=["']([^"']+)["']([^>]*)>\s*</script>""", RegexOption.IGNORE_CASE)
        result = jsRegex.replace(result) { m ->
            if (m.groupValues[1].contains("module", true) || m.groupValues[3].contains("module", true)) {
                m.value
            } else {
                val js = fetchSmallTextAsset(m.groupValues[2])
                if (js != null) "<script>\n$js\n</script>" else m.value
            }
        }
        return result
    }

    private fun injectBaseHrefIfMissing(html: String, baseUrl: String): String {
        if (html.contains("<base", ignoreCase = true)) return html
        val headRegex = Regex("""<head[^>]*>""", RegexOption.IGNORE_CASE)
        val match = headRegex.find(html)
        return if (match != null) {
            html.substring(0, match.range.last + 1) +
                "\n<base href=\"$baseUrl\">" +
                html.substring(match.range.last + 1)
        } else {
            "<base href=\"$baseUrl\">\n$html"
        }
    }

    fun parseFromUri(
        context: Context,
        uri: Uri,
        customTitle: String? = null
    ): StudioImportResult {
        val displayName = resolveDisplayName(context, uri)
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_FILE_BYTES) {
                    throw IllegalArgumentException("Datei ist größer als 10 MB.")
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: throw IllegalStateException("Datei konnte nicht gelesen werden.")

        if (rawBytes.isEmpty()) {
            throw IllegalArgumentException("Die ausgewählte Datei ist leer.")
        }

        val ext = displayName.substringAfterLast('.', "").lowercase()
        val isZipHeader = rawBytes.size >= 4 &&
            rawBytes[0] == 0x50.toByte() &&
            rawBytes[1] == 0x4B.toByte()

        if (ext == "zip" || isZipHeader) {
            return parseZipBytes(rawBytes, displayName, customTitle)
        }

        val textContent = rawBytes.toString(StandardCharsets.UTF_8)
        return parseFromText(
            rawText = textContent,
            fileName = displayName,
            customTitle = customTitle
        )
    }

    fun parseFromText(
        rawText: String,
        fileName: String? = null,
        customTitle: String? = null
    ): StudioImportResult {
        val trimmed = rawText.trim()
        require(trimmed.isNotEmpty()) { "Der eingefügte Code ist leer." }

        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val looksLikeHtml = ext == "html" || ext == "htm" ||
            trimmed.startsWith("<!doctype", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            (trimmed.contains("<html", ignoreCase = true) && trimmed.contains("<body", ignoreCase = true))

        if (looksLikeHtml) {
            val extractedTitle = extractHtmlTitle(trimmed)
            val fallbackTitle = fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Importiertes Spiel"
            val finalTitle = customTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: extractedTitle
                ?: fallbackTitle

            val kind = inferKindFromCode(trimmed)
            return StudioImportResult.ReadyHtml(
                title = finalTitle.take(40),
                description = "Importiertes HTML5-Projekt (${finalTitle.take(28)})",
                kind = kind,
                htmlCode = trimmed
            )
        }

        val looksLikeKotlin = ext == "kt" || ext == "kts" ||
            (trimmed.contains("fun ") && trimmed.contains("@Composable")) ||
            trimmed.contains("package ") && trimmed.contains("import androidx.")

        val fallbackTitle = customTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: "Importiertes Projekt"

        return StudioImportResult.NeedsAiConversion(
            suggestedTitle = fallbackTitle.take(40),
            sourceCodeBundle = trimmed.take(MAX_CONVERSION_CHARS),
            originalComposeCode = if (looksLikeKotlin) trimmed else null
        )
    }

    private fun parseZipBytes(
        zipBytes: ByteArray,
        zipFileName: String,
        customTitle: String?
    ): StudioImportResult {
        val textFiles = linkedMapOf<String, String>()
        val binaryImages = linkedMapOf<String, Pair<String, ByteArray>>()
        var entryCount = 0
        var totalUncompressed = 0

        ZipInputStream(zipBytes.inputStream()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) break

                val cleanPath = entry.name.replace('\\', '/').trimStart('/')
                if (cleanPath.contains("..") || IGNORED_ZIP_SEGMENTS.any { cleanPath.contains(it, ignoreCase = true) }) {
                    zis.closeEntry()
                    continue
                }

                val ext = cleanPath.substringAfterLast('.', "").lowercase()
                val isText = ext in TEXT_EXTENSIONS
                val imageMime = IMAGE_MIME_BY_EXT[ext]
                if (!isText && imageMime == null) {
                    zis.closeEntry()
                    continue
                }

                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (true) {
                    val r = zis.read(buf)
                    if (r <= 0) break
                    totalUncompressed += r
                    if (totalUncompressed > MAX_ZIP_UNCOMPRESSED_BYTES) {
                        throw IllegalArgumentException("Das ZIP-Archiv ist entpackt zu groß (max. 12 MB).")
                    }
                    out.write(buf, 0, r)
                }
                zis.closeEntry()

                val bytes = out.toByteArray()
                if (isText) {
                    textFiles[cleanPath] = bytes.toString(StandardCharsets.UTF_8)
                } else if (imageMime != null && bytes.size <= 1_500_000) {
                    binaryImages[cleanPath] = imageMime to bytes
                }
            }
        }

        if (textFiles.isEmpty()) {
            throw IllegalArgumentException("Im ZIP-Archiv wurden keine lesbaren Projektdateien gefunden.")
        }

        val htmlEntryPath = pickPrimaryHtmlPath(textFiles.keys)
        val composeCode = pickPrimaryComposeCode(textFiles)
        val zipBaseName = zipFileName.substringBeforeLast('.')
            .removeSuffix("_android_project")
            .replace('_', ' ')
            .trim()
            .ifBlank { "Importiertes Projekt" }

        if (htmlEntryPath != null) {
            val rawHtml = textFiles[htmlEntryPath].orEmpty()
            val baseDir = htmlEntryPath.substringBeforeLast('/', "")
            val inlinedHtml = inlineRelativeAssets(
                html = rawHtml,
                baseDir = baseDir,
                textFiles = textFiles,
                binaryImages = binaryImages
            )

            // Ignore default Vite template index.html if it only points to /src/main.tsx without real game script
            val isUnbuiltViteEntry = rawHtml.contains("/src/main.", ignoreCase = true) ||
                rawHtml.contains("src=\"./src/", ignoreCase = true) ||
                (inlinedHtml.length < 450 && textFiles.keys.any { it.endsWith(".tsx") || it.endsWith(".jsx") })

            if (!isUnbuiltViteEntry && rawHtml.isNotBlank()) {
                val title = customTitle?.trim()?.takeIf { it.isNotBlank() }
                    ?: extractHtmlTitle(inlinedHtml)
                    ?: zipBaseName
                return StudioImportResult.ReadyHtml(
                    title = title.take(40),
                    description = "Importiertes Projekt aus $zipFileName",
                    kind = inferKindFromCode(inlinedHtml),
                    htmlCode = inlinedHtml,
                    composeCode = composeCode
                )
            }
        }

        val bundle = buildSourceBundle(textFiles)
        val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: zipBaseName
        return StudioImportResult.NeedsAiConversion(
            suggestedTitle = title.take(40),
            sourceCodeBundle = bundle,
            originalComposeCode = composeCode
        )
    }

    private fun pickPrimaryHtmlPath(paths: Set<String>): String? {
        val htmlPaths = paths.filter {
            it.endsWith(".html", ignoreCase = true) || it.endsWith(".htm", ignoreCase = true)
        }
        if (htmlPaths.isEmpty()) return null
        return htmlPaths.firstOrNull { it.endsWith("assets/index.html", ignoreCase = true) }
            ?: htmlPaths.firstOrNull { it.equals("index.html", ignoreCase = true) }
            ?: htmlPaths.firstOrNull { it.endsWith("/index.html", ignoreCase = true) }
            ?: htmlPaths.minByOrNull { it.length }
    }

    private fun pickPrimaryComposeCode(textFiles: Map<String, String>): String? {
        val candidates = textFiles.entries.filter { (path, content) ->
            path.endsWith(".kt", ignoreCase = true) &&
                (content.contains("@Composable") || path.contains("Game", ignoreCase = true) || path.contains("MainActivity", ignoreCase = true))
        }
        val preferred = candidates.firstOrNull { it.key.contains("NativeComposeReference", ignoreCase = true) }
            ?: candidates.firstOrNull { it.value.contains("@Composable") }
            ?: candidates.firstOrNull()
        return preferred?.value
    }

    private fun inlineRelativeAssets(
        html: String,
        baseDir: String,
        textFiles: Map<String, String>,
        binaryImages: Map<String, Pair<String, ByteArray>>
    ): String {
        var result = html

        // Inline <link rel="stylesheet" href="...">
        val cssLinkRegex = Regex(
            """<link[^>]*rel=["']stylesheet["'][^>]*href=["']([^"']+)["'][^>]*/?>""",
            RegexOption.IGNORE_CASE
        )
        result = cssLinkRegex.replace(result) { match ->
            val href = match.groupValues[1]
            if (href.startsWith("http", ignoreCase = true) || href.startsWith("//")) {
                match.value
            } else {
                val css = lookupRelativeText(baseDir, href, textFiles)
                if (css != null) "<style>\n$css\n</style>" else match.value
            }
        }

        // Inline <script ... src="..."></script>
        val scriptSrcRegex = Regex(
            """<script([^>]*)src=["']([^"']+)["']([^>]*)>\s*</script>""",
            RegexOption.IGNORE_CASE
        )
        result = scriptSrcRegex.replace(result) { match ->
            val src = match.groupValues[2]
            if (src.startsWith("http", ignoreCase = true) || src.startsWith("//") || src.contains("/src/main.")) {
                match.value
            } else {
                val js = lookupRelativeText(baseDir, src, textFiles)
                if (js != null) "<script>\n$js\n</script>" else match.value
            }
        }

        // Replace relative image asset paths with data URIs
        binaryImages.forEach { (assetPath, pair) ->
            val (mime, bytes) = pair
            val fileName = assetPath.substringAfterLast('/')
            val dataUri = "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            val relativeFromBase = if (baseDir.isNotEmpty() && assetPath.startsWith("$baseDir/")) {
                assetPath.removePrefix("$baseDir/")
            } else {
                assetPath
            }
            listOf("./$relativeFromBase", relativeFromBase, "./$fileName", fileName).distinct().forEach { token ->
                if (token.isNotBlank() && result.contains(token)) {
                    result = result.replace("\"$token\"", "\"$dataUri\"")
                        .replace("'$token'", "'$dataUri'")
                }
            }
        }

        return result
    }

    private fun lookupRelativeText(
        baseDir: String,
        ref: String,
        textFiles: Map<String, String>
    ): String? {
        val cleaned = ref.substringBefore('?').substringBefore('#').removePrefix("./").trimStart('/')
        val combined = if (baseDir.isNotEmpty()) "$baseDir/$cleaned" else cleaned
        return textFiles[combined]
            ?: textFiles[cleaned]
            ?: textFiles.entries.firstOrNull { it.key.endsWith("/$cleaned") || it.key == cleaned }?.value
    }

    private fun buildSourceBundle(textFiles: Map<String, String>): String {
        val priority = textFiles.entries.sortedByDescending { (path, _) ->
            when {
                path.endsWith("App.tsx", true) || path.endsWith("App.jsx", true) -> 100
                path.contains("MainActivity.kt", true) || path.contains("Game", true) -> 90
                path.endsWith(".tsx", true) || path.endsWith(".jsx", true) -> 80
                path.endsWith(".kt", true) -> 75
                path.endsWith(".js", true) || path.endsWith(".ts", true) -> 70
                path.endsWith(".css", true) -> 40
                else -> 10
            }
        }
        val sb = StringBuilder()
        for ((path, content) in priority) {
            if (sb.length >= MAX_CONVERSION_CHARS) break
            sb.append("=== DATEI: ").append(path).append(" ===\n")
            val remaining = (MAX_CONVERSION_CHARS - sb.length).coerceAtLeast(0)
            sb.append(content.take(remaining)).append("\n\n")
        }
        return sb.toString().trim()
    }

    private fun extractHtmlTitle(html: String): String? {
        val match = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)
        return match?.groupValues?.getOrNull(1)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("Document", ignoreCase = true) && !it.equals("Vite + React + TS", ignoreCase = true) }
    }

    private fun inferKindFromCode(code: String): String {
        val lower = code.lowercase()
        val gameSignals = listOf("canvas", "requestanimationframe", "score", "highscore", "collision", "player", "enemy", "gameover", "sprite")
        return if (gameSignals.count { it in lower } >= 2) "GAME" else "APP"
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "import.txt"
    }
}
