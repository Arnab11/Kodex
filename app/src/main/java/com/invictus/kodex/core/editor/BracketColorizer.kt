package com.invictus.kodex.core.editor

import android.os.Bundle
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.analysis.StyleUpdateRange
import io.github.rosemoe.sora.lang.brackets.BracketsProvider
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticsContainer
import io.github.rosemoe.sora.lang.styling.Span
import io.github.rosemoe.sora.lang.styling.SpanFactory
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.lang.styling.inlayHint.InlayHintsContainer
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * VS Code–style bracket pair colorization (rainbow brackets) for Sora Editor.
 *
 * Wraps any [Language] (e.g. `TextMateLanguage` or `PlainTextLanguage`) and post-processes
 * emitted [Styles] to color `( )`, `[ ]`, and `{ }` by nesting depth using custom color IDs
 * registered on [EditorColorScheme].
 */
object BracketColorPalette {

    const val BASE_COLOR_ID = 9000
    const val DEPTH_COUNT = 6
    const val UNMATCHED_COLOR_ID = BASE_COLOR_ID + DEPTH_COUNT

    private val DARK_COLORS = intArrayOf(
        0xFFFFD700.toInt(), // Gold
        0xFFDA70D6.toInt(), // Orchid
        0xFF179FFF.toInt(), // Dodger Blue
        0xFFFF8C00.toInt(), // Dark Orange
        0xFF50C878.toInt(), // Emerald
        0xFF64B5F6.toInt(), // Light Blue
    )
    private const val DARK_UNMATCHED = 0xFFFF5252.toInt()

    private val LIGHT_COLORS = intArrayOf(
        0xFF0431FA.toInt(), // Deep Blue
        0xFF319331.toInt(), // Forest Green
        0xFF7B3814.toInt(), // Sienna
        0xFFA626A4.toInt(), // Purple
        0xFF0184BC.toInt(), // Cyan
        0xFFD16D00.toInt(), // Amber
    )
    private const val LIGHT_UNMATCHED = 0xFFD32F2F.toInt()

    fun applyToScheme(scheme: EditorColorScheme, isDark: Boolean) {
        val colors = if (isDark) DARK_COLORS else LIGHT_COLORS
        for (i in 0 until DEPTH_COUNT) {
            scheme.setColor(BASE_COLOR_ID + i, colors[i])
        }
        scheme.setColor(UNMATCHED_COLOR_ID, if (isDark) DARK_UNMATCHED else LIGHT_UNMATCHED)
    }
}

class ColorizedBracketLanguage(
    val delegate: Language,
    private val enabled: () -> Boolean,
) : Language by delegate {

    private val analyzerWrapper by lazy {
        ColorizedBracketAnalyzeManager(delegate.analyzeManager, enabled)
    }

    override fun getAnalyzeManager(): AnalyzeManager = analyzerWrapper
}

private class ColorizedBracketAnalyzeManager(
    private val delegate: AnalyzeManager,
    private val enabled: () -> Boolean,
) : AnalyzeManager {

    @Volatile
    private var contentRef: ContentReference? = null

    @Volatile
    private var outerReceiver: StyleReceiver? = null

    private val interceptingReceiver = object : StyleReceiver {
        override fun setStyles(sourceManager: AnalyzeManager, styles: Styles?) {
            val content = contentRef
            if (styles != null && content != null && enabled()) {
                BracketColorizer.apply(content, styles)
            }
            outerReceiver?.setStyles(this@ColorizedBracketAnalyzeManager, styles)
        }

        override fun setStyles(sourceManager: AnalyzeManager, styles: Styles?, action: Runnable?) {
            val content = contentRef
            if (styles != null && content != null && enabled()) {
                BracketColorizer.apply(content, styles)
            }
            outerReceiver?.setStyles(this@ColorizedBracketAnalyzeManager, styles, action)
        }

        override fun updateStyles(sourceManager: AnalyzeManager, styles: Styles, range: StyleUpdateRange) {
            val content = contentRef
            if (content != null && enabled()) {
                BracketColorizer.apply(content, styles)
            }
            outerReceiver?.updateStyles(this@ColorizedBracketAnalyzeManager, styles, range)
        }

        override fun setDiagnostics(sourceManager: AnalyzeManager, diagnostics: DiagnosticsContainer?) {
            outerReceiver?.setDiagnostics(this@ColorizedBracketAnalyzeManager, diagnostics)
        }

        override fun setInlayHints(sourceManager: AnalyzeManager, inlayHints: InlayHintsContainer?) {
            outerReceiver?.setInlayHints(this@ColorizedBracketAnalyzeManager, inlayHints)
        }

        override fun updateBracketProvider(sourceManager: AnalyzeManager, provider: BracketsProvider?) {
            outerReceiver?.updateBracketProvider(this@ColorizedBracketAnalyzeManager, provider)
        }
    }

    override fun setReceiver(receiver: StyleReceiver?) {
        outerReceiver = receiver
        delegate.setReceiver(if (receiver != null) interceptingReceiver else null)
    }

    override fun reset(content: ContentReference, extraArguments: Bundle) {
        contentRef = content
        delegate.reset(content, extraArguments)
    }

    override fun insert(start: CharPosition, end: CharPosition, insertedContent: CharSequence) {
        delegate.insert(start, end, insertedContent)
    }

    override fun delete(start: CharPosition, end: CharPosition, deletedContent: CharSequence) {
        delegate.delete(start, end, deletedContent)
    }

    override fun rerun() {
        delegate.rerun()
    }

    override fun destroy() {
        outerReceiver = null
        contentRef = null
        delegate.destroy()
    }
}

private object BracketColorizer {

    private data class BracketHit(val column: Int, val colorId: Int)

    fun apply(content: ContentReference, styles: Styles) {
        val spans = styles.spans ?: return
        if (!spans.supportsModify()) return
        val lineCount = minOf(content.lineCount, spans.lineCount)
        if (lineCount <= 0) return

        val reader = spans.read()
        val modifier = spans.modify()
        val stack = ArrayList<Char>(32)
        val hits = ArrayList<BracketHit>(16)
        var inBlockComment = false

        try {
            for (lineIdx in 0 until lineCount) {
                val line = content.getLine(lineIdx)
                val len = line.length
                hits.clear()
                var i = 0
                var inString = false
                var stringChar = '\u0000'

                while (i < len) {
                    val c = line[i]
                    if (inBlockComment) {
                        if (c == '*' && i + 1 < len && line[i + 1] == '/') {
                            inBlockComment = false
                            i += 2
                            continue
                        }
                        i++
                        continue
                    }
                    if (inString) {
                        if (c == '\\') {
                            i += 2
                            continue
                        }
                        if (c == stringChar) {
                            inString = false
                        }
                        i++
                        continue
                    }
                    if (c == '/' && i + 1 < len) {
                        val next = line[i + 1]
                        if (next == '/') break
                        if (next == '*') {
                            inBlockComment = true
                            i += 2
                            continue
                        }
                    }
                    if (c == '"' || c == '\'' || c == '`') {
                        inString = true
                        stringChar = c
                        i++
                        continue
                    }
                    when (c) {
                        '(', '[', '{' -> {
                            val depth = stack.size
                            stack.add(c)
                            hits.add(BracketHit(i, BracketColorPalette.BASE_COLOR_ID + (depth % BracketColorPalette.DEPTH_COUNT)))
                        }
                        ')', ']', '}' -> {
                            val expectedOpen = when (c) {
                                ')' -> '('
                                ']' -> '['
                                else -> '{'
                            }
                            if (stack.isNotEmpty() && stack.last() == expectedOpen) {
                                stack.removeAt(stack.size - 1)
                                val depth = stack.size
                                hits.add(BracketHit(i, BracketColorPalette.BASE_COLOR_ID + (depth % BracketColorPalette.DEPTH_COUNT)))
                            } else {
                                hits.add(BracketHit(i, BracketColorPalette.UNMATCHED_COLOR_ID))
                            }
                        }
                    }
                    i++
                }

                if (hits.isEmpty()) continue
                val existing = reader.getSpansOnLine(lineIdx)
                if (existing.isEmpty()) continue
                val updated = recolorLineSpans(existing, hits, len)
                modifier.setSpansOnLine(lineIdx, updated)
            }
        } finally {
            reader.moveToLine(-1)
        }
    }

    private fun recolorLineSpans(
        existing: List<Span>,
        hits: List<BracketHit>,
        lineLength: Int,
    ): List<Span> {
        val result = ArrayList<Span>(existing.size + hits.size * 2)
        var hitIdx = 0

        for (spanIdx in existing.indices) {
            val span = existing[spanIdx]
            val spanStart = span.column
            val spanEnd = if (spanIdx + 1 < existing.size) existing[spanIdx + 1].column else lineLength
            val baseStyle = span.style

            while (hitIdx < hits.size && hits[hitIdx].column < spanStart) {
                hitIdx++
            }

            if (hitIdx >= hits.size || hits[hitIdx].column >= spanEnd) {
                result.add(SpanFactory.obtain(spanStart, baseStyle))
                continue
            }

            var cursor = spanStart
            while (hitIdx < hits.size && hits[hitIdx].column < spanEnd) {
                val hit = hits[hitIdx]
                if (hit.column > cursor) {
                    result.add(SpanFactory.obtain(cursor, baseStyle))
                }
                val coloredStyle = (baseStyle and TextStyle.FOREGROUND_BITS.inv()) or hit.colorId.toLong()
                result.add(SpanFactory.obtain(hit.column, coloredStyle))
                cursor = hit.column + 1
                hitIdx++
            }
            if (cursor < spanEnd) {
                result.add(SpanFactory.obtain(cursor, baseStyle))
            }
        }
        return result
    }
}
