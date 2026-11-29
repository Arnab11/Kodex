package com.invictus.kodex.core.editor.folding

import io.github.rosemoe.sora.lang.folding.FoldingProvider
import io.github.rosemoe.sora.lang.folding.FoldingRegion
import io.github.rosemoe.sora.lang.folding.ImportFoldingProvider
import io.github.rosemoe.sora.widget.CodeEditor

/**
 * Thin isolation layer over Sora Editor's code folding API (currently backed by the local
 * `:sora-editor` module from PR #903).
 *
 * Keeping all `FoldingManager` / `FoldingRegion` / `FoldingProvider` references here means that
 * when upstream `sora-editor` merges folding into `main` and Kodex switches back to the Maven
 * artifact, only this file needs to be adapted if any upstream API signatures differ.
 */
object EditorFoldingAdapter {

    private val importProvider = ImportFoldingProvider()
    private val braceProvider = BraceFoldingProvider()

    fun attach(
        editor: CodeEditor,
        enabled: Boolean,
        savedCollapsed: List<Pair<Int, Int>> = emptyList(),
    ) {
        editor.props.foldIconSizeFactor = 0.88f
        editor.props.foldIndicatorPadding = 0.35f
        editor.isCodeFoldingEnabled = enabled
        val manager = editor.foldingManager
        manager.registerProvider(importProvider)
        manager.registerProvider(braceProvider)
        if (enabled && savedCollapsed.isNotEmpty()) {
            editor.post { restoreCollapsed(editor, savedCollapsed) }
        }
    }

    fun setEnabled(editor: CodeEditor, enabled: Boolean) {
        if (editor.isCodeFoldingEnabled != enabled) {
            editor.isCodeFoldingEnabled = enabled
        }
    }

    fun toggleAtLine(editor: CodeEditor, line: Int) {
        if (!editor.isCodeFoldingEnabled) return
        editor.foldingManager.toggle(line)
    }

    fun foldAtLine(editor: CodeEditor, line: Int) {
        if (!editor.isCodeFoldingEnabled) return
        editor.foldingManager.fold(line)
    }

    fun unfoldAtLine(editor: CodeEditor, line: Int) {
        if (!editor.isCodeFoldingEnabled) return
        editor.foldingManager.unfold(line)
    }

    fun foldAll(editor: CodeEditor) {
        if (!editor.isCodeFoldingEnabled) return
        editor.foldingManager.foldAll()
    }

    fun expandAll(editor: CodeEditor) {
        editor.foldingManager.expandAll()
    }

    fun hasFoldableRegions(editor: CodeEditor): Boolean =
        editor.isCodeFoldingEnabled && editor.foldingManager.hasFoldableRegions()

    fun hasCollapsedRegions(editor: CodeEditor): Boolean =
        editor.foldingManager.hasCollapsedRegions

    fun captureCollapsed(editor: CodeEditor): List<Pair<Int, Int>> =
        editor.foldingManager.collapsedRegions.map { it.startLine to it.endLine }

    fun restoreCollapsed(editor: CodeEditor, saved: List<Pair<Int, Int>>) {
        if (saved.isEmpty()) return
        val manager = editor.foldingManager
        val available = manager.regions.associateBy { it.startLine to it.endLine }
        for (key in saved) {
            available[key]?.let { manager.fold(it) }
        }
    }
}

/**
 * Fallback [FoldingProvider] that scans `{ ... }` brace blocks across lines (ignoring string
 * literals and `//` or `/* ... */` comments) so curly-brace languages always offer collapsible
 * braces even when a TextMate grammar does not publish `CodeBlock`s.
 */
private class BraceFoldingProvider : FoldingProvider {

    override fun computeFoldingRegions(editor: CodeEditor, out: MutableList<FoldingRegion>) {
        val content = editor.text
        val lineCount = content.lineCount
        if (lineCount < 2) return

        val stack = ArrayList<Int>(32)
        var inBlockComment = false

        for (lineIdx in 0 until lineCount) {
            val line = content.getLine(lineIdx)
            val len = line.length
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
                if (c == '{') {
                    stack.add(lineIdx)
                } else if (c == '}' && stack.isNotEmpty()) {
                    val startLine = stack.removeAt(stack.size - 1)
                    if (lineIdx > startLine) {
                        out.add(FoldingRegion(startLine, lineIdx))
                    }
                }
                i++
            }
        }
    }
}
