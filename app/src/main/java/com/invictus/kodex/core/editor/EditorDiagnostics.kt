package com.invictus.kodex.core.editor

import io.github.rosemoe.sora.lang.diagnostic.DiagnosticDetail
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticRegion
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticsContainer
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File

/**
 * Lightweight, off-thread syntax diagnostics for Sora's [DiagnosticsContainer]:
 * - JSON: reports parse errors from [JSONTokener]
 * - Code files: reports unmatched `()`, `[]`, `{}` outside strings and comments
 */
object EditorDiagnostics {
    private const val MAX_ANALYZE_CHARS = 250_000
    private val BRACKET_EXTS = setOf(
        "kt", "kts", "java", "js", "jsx", "ts", "tsx", "json", "c", "cpp", "cc", "h", "hpp",
        "cs", "go", "rs", "swift", "dart", "css", "scss", "less", "gradle", "groovy", "php",
    )

    fun analyze(path: String, text: String): DiagnosticsContainer? {
        if (text.length > MAX_ANALYZE_CHARS) return null
        val ext = File(path).extension.lowercase()
        val container = DiagnosticsContainer(true)
        var nextId = 1L

        if (ext == "json") {
            checkJson(text)?.let { (start, end, msg) ->
                container.addDiagnostic(
                    DiagnosticRegion(
                        start,
                        end,
                        DiagnosticRegion.SEVERITY_ERROR,
                        nextId++,
                        DiagnosticDetail(briefMessage = msg, detailedMessage = msg),
                    ),
                )
            }
        }

        if (ext in BRACKET_EXTS) {
            for ((start, end, msg) in findUnmatchedBrackets(text)) {
                container.addDiagnostic(
                    DiagnosticRegion(
                        start,
                        end,
                        DiagnosticRegion.SEVERITY_ERROR,
                        nextId++,
                        DiagnosticDetail(briefMessage = msg, detailedMessage = msg),
                    ),
                )
            }
        }
        return container
    }

    private data class DiagSpan(val start: Int, val end: Int, val message: String)

    private fun checkJson(text: String): DiagSpan? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val parsed = JSONTokener(trimmed).nextValue()
            if (parsed !is JSONObject && parsed !is JSONArray) {
                DiagSpan(0, minOf(1, text.length), "Expected JSON object or array")
            } else {
                null
            }
        } catch (e: JSONException) {
            val msg = e.message ?: "Invalid JSON"
            val charIdx = Regex("""character (\d+)""").find(msg)?.groupValues?.get(1)?.toIntOrNull()
            val start = (charIdx ?: 0).coerceIn(0, (text.length - 1).coerceAtLeast(0))
            val end = (start + 1).coerceIn(start, text.length)
            DiagSpan(start, end, msg)
        }
    }

    private fun findUnmatchedBrackets(text: String): List<DiagSpan> {
        val stack = ArrayDeque<Pair<Char, Int>>()
        val errors = ArrayList<DiagSpan>()
        var i = 0
        val n = text.length
        while (i < n) {
            val ch = text[i]
            val next = if (i + 1 < n) text[i + 1] else '\u0000'
            when {
                // Line comment //
                ch == '/' && next == '/' -> {
                    i += 2
                    while (i < n && text[i] != '\n') i++
                }
                // Block comment /* ... */
                ch == '/' && next == '*' -> {
                    i += 2
                    while (i + 1 < n && !(text[i] == '*' && text[i + 1] == '/')) i++
                    i += 2
                }
                // String / char literals
                ch == '"' || ch == '\'' -> {
                    val quote = ch
                    i++
                    while (i < n) {
                        val c = text[i]
                        if (c == '\\') {
                            i += 2
                        } else if (c == quote || c == '\n') {
                            i++
                            break
                        } else {
                            i++
                        }
                    }
                }
                ch == '(' || ch == '[' || ch == '{' -> {
                    stack.addLast(ch to i)
                    i++
                }
                ch == ')' || ch == ']' || ch == '}' -> {
                    val expectedOpen = when (ch) {
                        ')' -> '('
                        ']' -> '['
                        else -> '{'
                    }
                    if (stack.isNotEmpty() && stack.last().first == expectedOpen) {
                        stack.removeLast()
                    } else {
                        errors += DiagSpan(i, (i + 1).coerceAtMost(n), "Unmatched '$ch'")
                    }
                    i++
                }
                else -> i++
            }
        }
        for ((open, pos) in stack) {
            errors += DiagSpan(pos, (pos + 1).coerceAtMost(n), "Unclosed '$open'")
        }
        return errors.take(50)
    }
}
