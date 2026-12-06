package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CodeBlockBackground
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.WarmWhite
import kotlinx.coroutines.delay

private val CODE_FENCE_REGEX = Regex("```([a-zA-Z0-9_+.-]*)\\n([\\s\\S]*?)```")

private sealed interface MarkdownSegment {
    data class TextBlock(val text: String) : MarkdownSegment
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment
}

private fun splitMarkdownSegments(raw: String): List<MarkdownSegment> {
    val segments = mutableListOf<MarkdownSegment>()
    var lastIndex = 0
    for (match in CODE_FENCE_REGEX.findAll(raw)) {
        if (match.range.first > lastIndex) {
            val preceding = raw.substring(lastIndex, match.range.first).trim()
            if (preceding.isNotEmpty()) {
                segments.add(MarkdownSegment.TextBlock(preceding))
            }
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        segments.add(MarkdownSegment.CodeBlock(language = lang, code = code))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val trailing = raw.substring(lastIndex).trim()
        if (trailing.isNotEmpty()) {
            segments.add(MarkdownSegment.TextBlock(trailing))
        }
    }
    if (segments.isEmpty() && raw.isNotBlank()) {
        segments.add(MarkdownSegment.TextBlock(raw))
    }
    return segments
}

private fun formatInlineMarkdown(line: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < line.length) {
            when {
                line.startsWith("**", i) -> {
                    val end = line.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = WarmWhite)) {
                            append(line.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(line[i])
                        i++
                    }
                }
                line[i] == '`' -> {
                    val end = line.indexOf('`', i + 1)
                    if (end != -1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = EmberCoral,
                                fontSize = 13.sp
                            )
                        ) {
                            append(line.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(line[i])
                        i++
                    }
                }
                line[i] == '*' -> {
                    val end = line.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(line.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(line[i])
                        i++
                    }
                }
                else -> {
                    append(line[i])
                    i++
                }
            }
        }
    }
}

@Composable
fun MarkdownMessageContent(
    content: String,
    modifier: Modifier = Modifier,
    onCopyCode: ((language: String, code: String) -> Unit)? = null
) {
    val segments = remember(content) { splitMarkdownSegments(content) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.TextBlock -> {
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            segment.text.lines().forEach { rawLine ->
                                val trimmed = rawLine.trimStart()
                                when {
                                    trimmed.startsWith("### ") -> {
                                        Text(
                                            text = formatInlineMarkdown(trimmed.removePrefix("### ")),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmberCoral
                                        )
                                    }
                                    trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                                        val clean = trimmed.removePrefix("## ").removePrefix("# ")
                                        Text(
                                            text = formatInlineMarkdown(clean),
                                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                                            color = WarmWhite
                                        )
                                    }
                                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                                        val bulletBody = trimmed.drop(2)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "•",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = ElectricCrimson
                                            )
                                            Text(
                                                text = formatInlineMarkdown(bulletBody),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = WarmWhite
                                            )
                                        }
                                    }
                                    trimmed.isEmpty() -> {
                                        Spacer(modifier = Modifier.height(2.dp))
                                    }
                                    else -> {
                                        Text(
                                            text = formatInlineMarkdown(rawLine),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = WarmWhite
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is MarkdownSegment.CodeBlock -> {
                    CodeSnippetCard(
                        language = segment.language,
                        code = segment.code,
                        onCopyCode = onCopyCode
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeSnippetCard(
    language: String,
    code: String,
    onCopyCode: ((language: String, code: String) -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CodeBlockBackground,
        border = BorderStroke(1.dp, CrimsonBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = EmberCoral
                )
                IconButton(
                    onClick = {
                        if (onCopyCode != null) {
                            onCopyCode(language, code)
                        } else {
                            clipboard.setText(AnnotatedString(code))
                        }
                        copied = true
                    }
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Code kopiert" else "Code kopieren",
                        tint = if (copied) ElectricCrimson else MutedSilver,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            SelectionContainer {
                Text(
                    text = code,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = WarmWhite,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                )
            }
        }
    }
}
