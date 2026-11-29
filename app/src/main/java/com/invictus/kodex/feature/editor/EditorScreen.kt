package com.invictus.kodex.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.invictus.kodex.R
import com.invictus.kodex.core.editor.EditorSettingsStore
import java.io.File
import com.invictus.kodex.core.preview.PreviewMode
import com.invictus.kodex.core.preview.PreviewType
import com.invictus.kodex.feature.preview.PreviewPane
import com.invictus.kodex.feature.preview.SplitDragHandle
import com.invictus.kodex.ui.components.FileTypeIcon
import com.invictus.kodex.ui.icons.XIcons
import com.invictus.kodex.ai.AiEditorRequests
import com.invictus.kodex.ai.AiGate
import io.github.rosemoe.sora.widget.EditorSearcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    onOpenTermuxSetup: () -> Unit = {},
    onOpenFolder: (() -> Unit)? = null,
    onToggleSidebar: (() -> Unit)? = null,
    onOpenCodeSearch: (() -> Unit)? = null,
    commandPaletteSignal: Int = 0,
) {
    val isTablet = com.invictus.kodex.ui.adaptive.isTabletLayout()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    var showTerminalSplit by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var isVerticalSplit by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var terminalSplitRatio by androidx.compose.runtime.saveable.rememberSaveable { mutableFloatStateOf(0.6f) }

    LaunchedEffect(isLandscape, isTablet) {
        if (!isTablet && showTerminalSplit) {
            isVerticalSplit = isLandscape
        }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val handle = remember { EditorHandle() }
    val context = LocalContext.current
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val highlightReady by viewModel.textMate.ready.collectAsStateWithLifecycle()
    val themeId by viewModel.themeId.collectAsStateWithLifecycle()
    val autocompleteEnabled by viewModel.autocompleteEnabled.collectAsStateWithLifecycle()
    val magnifierEnabled by viewModel.magnifierEnabled.collectAsStateWithLifecycle()
    val pairCursorEnabled by viewModel.pairCursorEnabled.collectAsStateWithLifecycle()
    val lineSpacingMultiplier by viewModel.lineSpacingMultiplier.collectAsStateWithLifecycle()
    val highlightCurrentLine by viewModel.highlightCurrentLine.collectAsStateWithLifecycle()
    val wordWrapEnabled by viewModel.wordWrapEnabled.collectAsStateWithLifecycle()
    val tabSize by viewModel.tabSize.collectAsStateWithLifecycle()
    val indentGuidesEnabled by viewModel.indentGuidesEnabled.collectAsStateWithLifecycle()
    val codeFoldingEnabled by viewModel.codeFoldingEnabled.collectAsStateWithLifecycle()
    val bracketColorizationEnabled by viewModel.bracketColorizationEnabled.collectAsStateWithLifecycle()
    val showStatusBar by viewModel.showStatusBar.collectAsStateWithLifecycle()
    val showBreadcrumbs by viewModel.showBreadcrumbs.collectAsStateWithLifecycle()
    var showSymbolCustomize by remember { mutableStateOf(false) }
    var showCommandPalette by remember { mutableStateOf(false) }
    LaunchedEffect(commandPaletteSignal) {
        if (commandPaletteSignal > 0) showCommandPalette = true
    }
    var showGoToLine by remember { mutableStateOf(false) }
    var showQuickOpen by remember { mutableStateOf(false) }
    var cursorLine by remember { mutableIntStateOf(1) }
    var cursorColumn by remember { mutableIntStateOf(1) }
    // "Run file": saves, then runs the active file in a visible Termux session (same folder).
    val termuxProblem: () -> Unit = {
        scope.launch {
            val msg = if (com.invictus.kodex.core.external.TermuxLauncher.isPlayStoreBuild(context)) {
                context.getString(R.string.terminal_err_playstore_unsupported)
            } else {
                context.getString(R.string.termux_not_ready)
            }
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = context.getString(R.string.termux_setup_action),
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) onOpenTermuxSetup()
        }
    }
    val termuxGate = com.invictus.kodex.feature.termux.rememberTermuxGate(termuxProblem)
    val terminalEnabled = com.invictus.kodex.core.external.TermuxSetupPrefs.enabled(context).value
    // Switching the terminal off in Settings also closes an open split.
    androidx.compose.runtime.LaunchedEffect(terminalEnabled) { if (!terminalEnabled) showTerminalSplit = false }
    LaunchedEffect(isTablet) {
        if (isTablet) {
            com.invictus.kodex.terminal.TerminalHub.splitEvents.collect {
                showTerminalSplit = true
            }
        }
    }
    var showFind by remember { mutableStateOf(false) }
    var showQuickActions by remember { mutableStateOf(false) }
    // M17: AI panel in a bottom split; gate is null in the normal flavor.
    var showAi by remember { mutableStateOf(false) }
    val findState = remember { FindReplaceState() }
    val symbolBar by viewModel.symbolBar.collectAsStateWithLifecycle()
    val symbolBarVisible by viewModel.symbolBarVisible.collectAsStateWithLifecycle()
    val keybindings by viewModel.keybindings.collectAsStateWithLifecycle()

    val projectRoot = viewModel.projectRoot
    var showFileSearch by remember { mutableStateOf(false) }
    // Bumped whenever the editor content/undo stack changes, so undo/redo enabled-state recomputes.
    var historyTick by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it.resolve(context)) }
    }
    // Last tab closed: nothing left to show here.
    LaunchedEffect(state.tabs.isEmpty()) {
        if (state.tabs.isEmpty()) onBack()
    }
    // Switching tabs closes the finder rather than trying to carry it to a different buffer,
    // (the top bar is fixed and never collapses).
    LaunchedEffect(state.activePath) {
        showFind = false
        findState.reset()
    }

    // A save from Termux/git or another app while Kodex was backgrounded may not have raised a
    // FileObserver event (Android 11+ FUSE/SAF can miss inotify) -- resume always double-checks.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumeCheck() }

    val active = state.tabs.firstOrNull { it.path == state.activePath }
    val activePath = state.activePath
    val activeBuffer = activePath?.let { viewModel.buffer(it) }
    val canUndo = remember(historyTick, activePath) { handle.editor?.canUndo() == true }
    val canRedo = remember(historyTick, activePath) { handle.editor?.canRedo() == true }

    // Keeps Sora's live search and the panel's independent match count both in sync with the
    // query/options/edits, without polling on every recomposition.
    LaunchedEffect(activePath, showFind, findState.query, findState.caseSensitive, findState.useRegex, findState.editEpoch) {
        if (!showFind || activePath == null) return@LaunchedEffect
        val query = findState.query
        if (query.isEmpty()) {
            findState.matchCount = 0
            handle.editor?.searcher?.stopSearch()
            return@LaunchedEffect
        }
        // Debounce: every keystroke cancels this effect, so a large file is searched once typing
        // pauses instead of on each character (that pile-up is what froze/crashed big files).
        delay(FIND_DEBOUNCE_MS)
        val caseSensitive = findState.caseSensitive
        val useRegex = findState.useRegex
        // Content is main-thread only, so snapshot here; the heavy regex scan runs off-thread.
        // Past the limit the independent count is skipped -- Sora's own searcher still highlights.
        val snapshot = activeBuffer?.content?.takeIf { it.length <= FIND_COUNT_MAX_CHARS }?.toString()
        val count: Int? = if (snapshot == null) {
            0
        } else {
            withContext(Dispatchers.Default) {
                try {
                    countMatches(snapshot, query, caseSensitive, useRegex, FIND_COUNT_CAP)
                } catch (_: Throwable) {
                    null
                }
            }
        }
        findState.matchCount = count
        val editor = handle.editor ?: return@LaunchedEffect
        if (count == null) {
            editor.searcher.stopSearch()
        } else {
            try {
                editor.searcher.search(
                    query,
                    EditorSearcher.SearchOptions(!caseSensitive, useRegex),
                )
            } catch (_: Throwable) {
                // Independent countMatches() above already flags a bad pattern to the user.
            }
        }
    }

    Scaffold(
        modifier = modifier
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) {
                    if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                        when {
                            showQuickOpen -> showQuickOpen = false
                            showFind -> showFind = false
                            handle.editor?.cursor?.isSelected == true -> {
                                handle.editor?.let { editor ->
                                    val c = editor.cursor
                                    editor.setSelection(c.rightLine, c.rightColumn, false)
                                }
                            }
                        }
                    }
                    true
                } else {
                    false
                }
            }
            .onPreviewKeyEvent { event ->
            val matched = com.invictus.kodex.core.editor.Keybindings.match(keybindings, event)
            val action = matched ?: when {
                com.invictus.kodex.core.editor.KeyCombo(
                    android.view.KeyEvent.KEYCODE_EQUALS,
                    ctrl = true,
                    shift = true,
                ).matches(event) -> com.invictus.kodex.core.editor.KeyAction.ZOOM_IN
                com.invictus.kodex.core.editor.KeyCombo(
                    android.view.KeyEvent.KEYCODE_B,
                    ctrl = true,
                    shift = true,
                ).matches(event) -> com.invictus.kodex.core.editor.KeyAction.TOGGLE_SIDEBAR
                else -> null
            }
            when (action ?: return@onPreviewKeyEvent false) {
                com.invictus.kodex.core.editor.KeyAction.SAVE -> {
                    viewModel.onEvent(EditorEvent.SaveActive)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.SAVE_ALL -> {
                    viewModel.onEvent(EditorEvent.SaveAll)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.COMMAND_PALETTE -> {
                    showCommandPalette = true
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.QUICK_OPEN -> {
                    showQuickOpen = true
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.GO_TO_LINE -> {
                    if (activeBuffer != null) {
                        showGoToLine = true
                        true
                    } else {
                        false
                    }
                }
                com.invictus.kodex.core.editor.KeyAction.TOGGLE_WORD_WRAP -> {
                    viewModel.setWordWrapEnabled(!wordWrapEnabled)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.OPEN_FILE -> {
                    showFileSearch = true
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.OPEN_FOLDER -> onOpenFolder?.let { it(); true } ?: false
                com.invictus.kodex.core.editor.KeyAction.FIND,
                com.invictus.kodex.core.editor.KeyAction.REPLACE -> {
                    showFind = true
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.SEARCH_PROJECT -> onOpenCodeSearch?.let { it(); true } ?: false
                com.invictus.kodex.core.editor.KeyAction.CLOSE_TAB -> activePath?.let {
                    viewModel.onEvent(EditorEvent.CloseTab(it))
                    true
                } ?: false
                com.invictus.kodex.core.editor.KeyAction.NEXT_TAB -> {
                    if (state.tabs.size > 1) {
                        val idx = state.tabs.indexOfFirst { it.path == activePath }.coerceAtLeast(0)
                        val next = state.tabs[(idx + 1) % state.tabs.size]
                        viewModel.onEvent(EditorEvent.Select(next.path))
                    }
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.PREV_TAB -> {
                    if (state.tabs.size > 1) {
                        val idx = state.tabs.indexOfFirst { it.path == activePath }.coerceAtLeast(0)
                        val prev = state.tabs[(idx - 1 + state.tabs.size) % state.tabs.size]
                        viewModel.onEvent(EditorEvent.Select(prev.path))
                    }
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.TOGGLE_SIDEBAR -> onToggleSidebar?.let { it(); true } ?: false
                com.invictus.kodex.core.editor.KeyAction.TOGGLE_TERMINAL -> {
                    if (!terminalEnabled) return@onPreviewKeyEvent false
                    if (!showTerminalSplit) {
                        val dir = activePath?.let { File(it).parentFile } ?: viewModel.projectRoot ?: context.filesDir
                        com.invictus.kodex.terminal.TerminalPrefs.ensure(context)
                        com.invictus.kodex.terminal.TerminalHub.lastDir = dir
                        if (com.invictus.kodex.terminal.TerminalHub.tabs.isEmpty()) {
                            com.invictus.kodex.terminal.TerminalHub.newTab(context.applicationContext, dir)
                        }
                        if (!isTablet) isVerticalSplit = isLandscape
                        showTerminalSplit = true
                    } else {
                        showTerminalSplit = false
                    }
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.TOGGLE_PREVIEW -> {
                    if (active?.previewType?.isTextPreview == true) {
                        viewModel.onEvent(EditorEvent.CyclePreviewMode(active.path))
                        true
                    } else {
                        false
                    }
                }
                com.invictus.kodex.core.editor.KeyAction.MOVE_LINE_UP -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.MoveLineUpAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.MOVE_LINE_DOWN -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.MoveLineDownAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.COPY_LINE_UP -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.CopyLineUpAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.COPY_LINE_DOWN -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.DuplicateLineAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.DELETE_LINE -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.DeleteLineAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.TOGGLE_COMMENT -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.ToggleCommentAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.INSERT_LINE_BELOW -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.InsertLineBelowAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.INSERT_LINE_ABOVE -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.InsertLineAboveAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.INDENT_LINE -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.IndentLineAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.OUTDENT_LINE -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.OutdentLineAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.SELECT_LINE -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.SelectLineAction.perform(editor, activePath, context)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.ZOOM_IN -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    val next = (editor.textSizePx + 3f).coerceAtMost(MAX_PINCH_TEXT_SIZE_PX)
                    editor.setTextSizePx(next)
                    viewModel.setFontSizePx(next)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.ZOOM_OUT -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    val next = (editor.textSizePx - 3f).coerceAtLeast(MIN_PINCH_TEXT_SIZE_PX)
                    editor.setTextSizePx(next)
                    viewModel.setFontSizePx(next)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.ZOOM_RESET -> {
                    handle.editor?.setTextSize(DEFAULT_TEXT_SIZE_SP)
                    viewModel.setFontSizePx(0f)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.UNDO -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    if (editor.canUndo()) editor.undo()
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.REDO -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    if (editor.canRedo()) editor.redo()
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.FOLD -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.foldAtLine(editor, editor.cursor.leftLine)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.UNFOLD -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.unfoldAtLine(editor, editor.cursor.leftLine)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.FOLD_ALL -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.foldAll(editor)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.UNFOLD_ALL -> {
                    val editor = handle.editor ?: return@onPreviewKeyEvent false
                    com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.expandAll(editor)
                    true
                }
                com.invictus.kodex.core.editor.KeyAction.OPEN_SETTINGS -> {
                    onOpenSettings()
                    true
                }
            }
        },
        topBar = {
            EditorTopBar(
                onBack = onBack,
                showBackButton = !isTablet,
                navigationIcon = navigationIcon,
                trailingAction = trailingAction,
                actions = {
                    HistoryButton(
                        enabled = canUndo,
                        onClick = { handle.editor?.undo() },
                        icon = XIcons.Undo,
                        description = stringResource(R.string.action_undo),
                    )
                    HistoryButton(
                        enabled = canRedo,
                        onClick = { handle.editor?.redo() },
                        icon = XIcons.Redo,
                        description = stringResource(R.string.action_redo),
                    )
                    val runFile = state.activePath?.takeIf { terminalEnabled }?.let(::File)
                        ?.takeIf { com.invictus.kodex.core.external.TermuxRunFile.isRunnable(it) }
                    if (runFile != null) {
                        IconButton(
                            onClick = {
                                termuxGate {
                                    scope.launch {
                                        if (viewModel.saveActiveIfDirty()) {
                                            com.invictus.kodex.terminal.TerminalPrefs.ensure(context)
                                            val ok = if (com.invictus.kodex.terminal.TerminalPrefs.inAppActive) {
                                                com.invictus.kodex.terminal.TerminalHub.runFile(context, runFile)
                                            } else {
                                                com.invictus.kodex.core.external.TermuxLauncher.runFile(context, runFile)
                                            }
                                            if (!ok) termuxProblem()
                                        }
                                    }
                                }
                            },
                        ) {
                            Icon(XIcons.PlayArrow, contentDescription = stringResource(R.string.termux_run_file))
                        }
                    }
                    if (active?.previewType?.isTextPreview == true) {
                        IconButton(onClick = { viewModel.onEvent(EditorEvent.CyclePreviewMode(active.path)) }) {
                            val (icon, description) = when (active.previewMode) {
                                PreviewMode.EDITOR -> XIcons.Code to R.string.preview_mode_editor
                                PreviewMode.SPLIT -> XIcons.HorizontalSplit to R.string.preview_mode_split
                                PreviewMode.PREVIEW -> XIcons.Visibility to R.string.preview_mode_preview
                            }
                            Icon(icon, contentDescription = stringResource(description))
                        }
                    }
                    Box {
                        IconButton(onClick = { showQuickActions = true }, enabled = activePath != null) {
                            Icon(XIcons.Tune, contentDescription = stringResource(R.string.editor_quick_actions))
                        }
                        QuickActionsMenu(
                            expanded = showQuickActions,
                            handle = handle,
                            activePath = activePath,
                            onDismiss = { showQuickActions = false },
                        )
                    }
                },
                pinned = {
                    IconButton(
                        onClick = {
                            showFind = !showFind
                            if (!showFind) {
                                handle.editor?.searcher?.stopSearch()
                                findState.reset()
                            }
                        },
                    ) {
                        Icon(XIcons.Search, contentDescription = stringResource(R.string.find_action))
                    }
                    IconButton(
                        onClick = { viewModel.onEvent(EditorEvent.SaveActive) },
                        enabled = active?.dirty == true,
                    ) {
                        Icon(XIcons.Save, contentDescription = stringResource(R.string.action_save))
                    }
                    if (terminalEnabled) {
                        IconButton(
                            onClick = {
                                if (!showTerminalSplit) {
                                    val dir = activePath?.let { File(it).parentFile } ?: viewModel.projectRoot ?: context.filesDir
                                    com.invictus.kodex.terminal.TerminalPrefs.ensure(context)
                                    com.invictus.kodex.terminal.TerminalHub.lastDir = dir
                                    if (com.invictus.kodex.terminal.TerminalHub.tabs.isEmpty()) {
                                        com.invictus.kodex.terminal.TerminalHub.newTab(context.applicationContext, dir)
                                    }
                                    if (!isTablet) {
                                        isVerticalSplit = isLandscape
                                    }
                                    showTerminalSplit = true
                                } else {
                                    showTerminalSplit = false
                                }
                            },
                        ) {
                            Icon(
                                XIcons.Terminal,
                                contentDescription = stringResource(R.string.terminal_title),
                                tint = if (showTerminalSplit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
                overflow = {
                    EditorOverflowMenu(
                        activePath = state.activePath,
                        anyDirty = state.tabs.any { it.dirty },
                        onOpenFile = { showFileSearch = true },
                        onCommandPalette = { showCommandPalette = true },
                        onGoToLine = { showGoToLine = true },
                        onEvent = viewModel::onEvent,
                        onOpenSettings = onOpenSettings,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            TabBar(state = state, onEvent = viewModel::onEvent)
            if (showBreadcrumbs && activePath != null) {
                EditorBreadcrumbsBar(path = activePath, projectRoot = projectRoot)
            }
            active?.let { tab ->
                ExternalChangeBanner(tab = tab, onEvent = viewModel::onEvent)
            }
            val activeText = handle.editor?.text
                ?.takeIf { it.length <= FIND_COUNT_MAX_CHARS } // skip full-text copy on huge files
                ?.toString()
            val conflictBlocks = remember(active?.dirty, activePath, activeText) {
                activeText
                    ?.takeIf { active?.previewType == PreviewType.NONE }
                    ?.let { text ->
                        runCatching { com.invictus.kodex.core.git.ConflictParser.parse(text) }
                            .onFailure {
                                com.invictus.kodex.core.diagnostics.CrashHandler.logCaught(
                                    context, "ConflictParser.parse", it,
                                )
                            }
                            .getOrNull()
                    }
                    .orEmpty()
            }
            ConflictBlocksBar(
                blocks = conflictBlocks,
                handle = handle,
                onEdited = { activePath?.let { viewModel.onEdited(it) } },
            )
            val activePageIndex = active?.pageIndex
            val activePageCount = active?.pageCount
            if (activePath != null && activePageIndex != null && activePageCount != null) {
                PagedFileBar(
                    currentPage = activePageIndex,
                    pageCount = activePageCount,
                    handle = handle,
                    onChangePage = { toIndex, line, column, scrollX, scrollY ->
                        viewModel.onEvent(
                            EditorEvent.ChangePage(activePath, toIndex, line, column, scrollX, scrollY),
                        )
                    },
                )
            }
            val editorPaneContent: @Composable (Modifier) -> Unit = { m ->
                Column(modifier = m) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val path = activePath
                        val buffer = activeBuffer
                        if (path != null && buffer != null) {
                            key(path, activePageIndex ?: 0) {
                                val previewType = active?.previewType ?: PreviewType.NONE
                                val previewMode = active?.previewMode ?: PreviewMode.EDITOR
                                val editorContent: @Composable (Modifier) -> Unit = { mod ->
                                    CodeEditorView(
                                        buffer = buffer,
                                        path = path,
                                        jumpToLine = viewModel.jumpToLine,
                                        darkTheme = darkTheme,
                                        textMate = viewModel.textMate,
                                        highlightReady = highlightReady,
                                        themeId = themeId,
                                        autocompleteEnabled = autocompleteEnabled,
                                        magnifierEnabled = magnifierEnabled,
                                        lineSpacingMultiplier = lineSpacingMultiplier,
                                        highlightCurrentLine = highlightCurrentLine,
                                        wordWrapEnabled = wordWrapEnabled,
                                        tabSize = tabSize,
                                        indentGuidesEnabled = indentGuidesEnabled,
                                        codeFoldingEnabled = codeFoldingEnabled,
                                        bracketColorizationEnabled = bracketColorizationEnabled,
                                        onCursorChanged = { line, col ->
                                            cursorLine = line
                                            cursorColumn = col
                                        },
                                        handle = handle,
                                        onEdited = {
                                            viewModel.onEdited(path)
                                            if (showFind) findState.editEpoch++
                                        },
                                        onViewState = { line, column, size, scrollX, scrollY ->
                                            viewModel.onViewState(path, line, column, size, scrollX, scrollY)
                                        },
                                        onHistoryChanged = { historyTick++ },
                                        onExplainSelection = if (AiGate != null) { code ->
                                            AiEditorRequests.pending.value = AiEditorRequests.explainPrompt(File(path).name, code)
                                            showAi = true
                                        } else null,
                                        modifier = mod,
                                    )
                                }
                                // Preview never applies to a paged large file -- PreviewRouter only routes
                                // markdown/html, and a file that size is never one of those in practice,
                                // but the guard keeps the two M4/M5 features from ever fighting over `key`.
                                // The editor / preview / split on its own; the AI panel (when open) is added under it below, so the
                                // panel shows in every preview mode and the part above just gets shorter.
                                val body: @Composable (Modifier) -> Unit = { mod ->
                                    if (previewType == PreviewType.NONE || previewMode == PreviewMode.EDITOR || buffer.isPaged) {
                                        editorContent(mod)
                                    } else if (previewMode == PreviewMode.PREVIEW) {
                                        PreviewPane(
                                            buffer = buffer,
                                            previewType = previewType,
                                            revision = state.activeContentRevision,
                                            darkTheme = darkTheme,
                                            projectRoot = viewModel.projectRoot,
                                            onSetHtmlJsEnabled = { viewModel.onEvent(EditorEvent.SetHtmlJsEnabled(path, it)) },
                                            onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
                                            modifier = mod,
                                        )
                                    } else { // SPLIT: editor on top, drag handle, preview below (M5 decision).
                                        BoxWithConstraints(mod) {
                                            val totalHeightPx = with(density) { maxHeight.toPx() }
                                            var ratio by remember(path) { mutableFloatStateOf(buffer.previewSplitRatio) }
                                            Column(Modifier.fillMaxSize()) {
                                                editorContent(Modifier.weight(ratio).fillMaxWidth())
                                                SplitDragHandle(onClose = { viewModel.onEvent(EditorEvent.ClosePreview(path)) }, onDragDeltaPx = { deltaY ->
                                                    if (totalHeightPx > 0f) {
                                                        ratio = (ratio + deltaY / totalHeightPx).coerceIn(0.15f, 0.85f)
                                                        viewModel.onEvent(EditorEvent.SetSplitRatio(path, ratio))
                                                    }
                                                })
                                                PreviewPane(
                                                    buffer = buffer,
                                                    previewType = previewType,
                                                    revision = state.activeContentRevision,
                                                    darkTheme = darkTheme,
                                                    projectRoot = viewModel.projectRoot,
                                                    onSetHtmlJsEnabled = { viewModel.onEvent(EditorEvent.SetHtmlJsEnabled(path, it)) },
                                                    onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
                                                    modifier = Modifier.weight(1f - ratio).fillMaxWidth(),
                                                )
                                            }
                                        }
                                    }
                                }
                                val aiGate = AiGate
                                if (showAi && aiGate != null) {
                                    // AI split: content on top, drag handle, AI panel below (mirrors the M5 preview split).
                                    BoxWithConstraints(Modifier.fillMaxSize()) {
                                        val totalHeightPx = with(density) { maxHeight.toPx() }
                                        var aiRatio by remember(path) { mutableFloatStateOf(0.5f) }
                                        Column(Modifier.fillMaxSize()) {
                                            body(Modifier.weight(aiRatio).fillMaxWidth())
                                            SplitDragHandle(onClose = { showAi = false }, onDragDeltaPx = { deltaY ->
                                                if (totalHeightPx > 0f) {
                                                    aiRatio = (aiRatio + deltaY / totalHeightPx).coerceIn(0.2f, 0.8f)
                                                }
                                            })
                                            Box(Modifier.weight(1f - aiRatio).fillMaxWidth()) {
                                                aiGate.AiEditorPanel(viewModel, handle, onClose = { showAi = false })
                                            }
                                        }
                                    }
                                } else {
                                    body(Modifier.fillMaxSize())
                                }
                            }
                        }
                        // Floating AI button (hidden while the AI panel is open and whenever AI is switched off
                        // in Settings > Advanced). Source Control no longer floats over the editor.
                        if (AiGate != null && activePath != null && !showAi) {
                            SmallFloatingActionButton(
                                onClick = { showAi = true },
                                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Icon(XIcons.AutoAwesome, contentDescription = "AI Assistant")
                            }
                        }
                    }
                    if (showFind) {
                        FindReplacePanel(
                            state = findState,
                            onQueryChange = { findState.query = it },
                            onFindNext = { try { handle.editor?.searcher?.gotoNext() } catch (_: Exception) {} },
                            onFindPrevious = { try { handle.editor?.searcher?.gotoPrevious() } catch (_: Exception) {} },
                            onReplace = {
                                try {
                                    handle.editor?.searcher?.replaceCurrentMatch(findState.replacement)
                                } catch (_: Exception) {
                                }
                            },
                            onReplaceAll = {
                                try {
                                    handle.editor?.searcher?.replaceAll(findState.replacement)
                                } catch (_: Exception) {
                                }
                            },
                            onClose = {
                                showFind = false
                                handle.editor?.searcher?.stopSearch()
                                findState.reset()
                            },
                        )
                    }
                    if (activePath != null && symbolBarVisible) {
                        SymbolBar(
                            handle = handle,
                            symbols = symbolBar,
                            pairCursorEnabled = pairCursorEnabled,
                            onCustomize = { showSymbolCustomize = true },
                        )
                    }
                    if (showStatusBar && activeBuffer != null) {
                        EditorStatusBar(
                            line = cursorLine,
                            column = cursorColumn,
                            tabSize = tabSize,
                            charsetName = activeBuffer.charset.displayName(),
                            lineEnding = activeBuffer.lineEnding.name,
                            wordWrap = wordWrapEnabled,
                            languageLabel = File(activeBuffer.file.name).extension.uppercase().ifEmpty { "TXT" },
                            onGoToLine = { showGoToLine = true },
                            onCycleTabSize = {
                                val next = when (tabSize) {
                                    2 -> 4
                                    4 -> 8
                                    else -> 2
                                }
                                viewModel.setTabSize(next)
                            },
                            onToggleWordWrap = { viewModel.setWordWrapEnabled(!wordWrapEnabled) },
                        )
                    }
                }
            }

            if (showTerminalSplit) {
                val terminalArea: @Composable (Modifier) -> Unit = { m ->
                    com.invictus.kodex.feature.terminal.TerminalScreen(
                        onBack = { showTerminalSplit = false },
                        onOpenSetup = onOpenTermuxSetup,
                        isSplit = true,
                        isVerticalSplit = isVerticalSplit,
                        onToggleSplitOrientation = { isVerticalSplit = !isVerticalSplit },
                        onCloseSplit = { showTerminalSplit = false },
                        modifier = m,
                    )
                }
                if (!isVerticalSplit) {
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val totalHeightPx = with(density) { maxHeight.toPx() }
                        Column(Modifier.fillMaxSize()) {
                            editorPaneContent(Modifier.weight(terminalSplitRatio).fillMaxWidth())
                            com.invictus.kodex.ui.components.HorizontalSplitHandle(
                                onDragDeltaPx = { deltaY ->
                                    if (totalHeightPx > 0f) {
                                        terminalSplitRatio = (terminalSplitRatio + deltaY / totalHeightPx).coerceIn(0.15f, 0.85f)
                                    }
                                }
                            )
                            terminalArea(Modifier.weight(1f - terminalSplitRatio).fillMaxWidth())
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val totalWidthPx = with(density) { maxWidth.toPx() }
                        Row(Modifier.fillMaxSize()) {
                            editorPaneContent(Modifier.weight(terminalSplitRatio).fillMaxHeight())
                            com.invictus.kodex.ui.components.VerticalSplitHandle(
                                onDragDeltaPx = { deltaX ->
                                    if (totalWidthPx > 0f) {
                                        terminalSplitRatio = (terminalSplitRatio + deltaX / totalWidthPx).coerceIn(0.15f, 0.85f)
                                    }
                                }
                            )
                            terminalArea(Modifier.weight(1f - terminalSplitRatio).fillMaxHeight())
                        }
                    }
                }
            } else {
                editorPaneContent(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }

            if (showFileSearch) {
        com.invictus.kodex.feature.project.OpenFileSheet(
            root = projectRoot ?: activePath?.let { File(it).parentFile } ?: android.os.Environment.getExternalStorageDirectory(),
            onOpen = { file ->
                showFileSearch = false
                viewModel.onEvent(EditorEvent.Open(file))
            },
            onDismiss = { showFileSearch = false },
        )
    }

    if (showQuickOpen && projectRoot != null) {
        com.invictus.kodex.feature.search.FileSearchOverlay(
            root = projectRoot,
            onOpen = { file ->
                showQuickOpen = false
                viewModel.onEvent(EditorEvent.Open(file))
            },
            onDismiss = { showQuickOpen = false },
            onLocateInTree = { file ->
                showQuickOpen = false
                com.invictus.kodex.feature.search.SearchBus.requestReveal(file)
                if (!isTablet) onBack()
            },
        )
        androidx.activity.compose.BackHandler { showQuickOpen = false }
    }

    if (showGoToLine && activeBuffer != null) {
        GoToLineDialog(
            maxLine = activeBuffer.content.lineCount,
            onGoTo = { lineOneBased, colOneBased ->
                val editor = handle.editor ?: return@GoToLineDialog
                val targetLine = (lineOneBased - 1).coerceIn(0, (editor.text.lineCount - 1).coerceAtLeast(0))
                val targetCol = (colOneBased - 1).coerceIn(0, editor.text.getColumnCount(targetLine))
                editor.setSelection(targetLine, targetCol, true)
                cursorLine = targetLine + 1
                cursorColumn = targetCol + 1
            },
            onDismiss = { showGoToLine = false },
        )
    }

    if (showCommandPalette) {
        val shortcutOf = { action: com.invictus.kodex.core.editor.KeyAction ->
            (keybindings[action] ?: action.defaultBinding).displayLabel()
        }
        val commands = remember(activePath, active?.dirty, wordWrapEnabled, terminalEnabled, keybindings) {
            buildList {
                add(PaletteCommand("save", context.getString(R.string.shortcut_save), shortcutOf(com.invictus.kodex.core.editor.KeyAction.SAVE), enabled = active?.dirty == true) {
                    viewModel.onEvent(EditorEvent.SaveActive)
                })
                add(PaletteCommand("save_all", context.getString(R.string.shortcut_save_all), shortcutOf(com.invictus.kodex.core.editor.KeyAction.SAVE_ALL), enabled = state.tabs.any { it.dirty }) {
                    viewModel.onEvent(EditorEvent.SaveAll)
                })
                add(PaletteCommand("open_file", context.getString(R.string.shortcut_open_file), shortcutOf(com.invictus.kodex.core.editor.KeyAction.OPEN_FILE)) {
                    showFileSearch = true
                })
                if (projectRoot != null) {
                    add(PaletteCommand("quick_open", context.getString(R.string.shortcut_quick_open), shortcutOf(com.invictus.kodex.core.editor.KeyAction.QUICK_OPEN)) {
                        showQuickOpen = true
                    })
                }
                if (onOpenFolder != null) {
                    add(PaletteCommand("open_folder", context.getString(R.string.shortcut_open_folder), shortcutOf(com.invictus.kodex.core.editor.KeyAction.OPEN_FOLDER)) {
                        onOpenFolder()
                    })
                }
                add(PaletteCommand("go_to_line", context.getString(R.string.shortcut_go_to_line), shortcutOf(com.invictus.kodex.core.editor.KeyAction.GO_TO_LINE), enabled = activeBuffer != null) {
                    showGoToLine = true
                })
                add(PaletteCommand("find", context.getString(R.string.shortcut_find), shortcutOf(com.invictus.kodex.core.editor.KeyAction.FIND)) {
                    showFind = true
                })
                add(PaletteCommand("toggle_wrap", context.getString(R.string.shortcut_toggle_word_wrap), shortcutOf(com.invictus.kodex.core.editor.KeyAction.TOGGLE_WORD_WRAP)) {
                    viewModel.setWordWrapEnabled(!wordWrapEnabled)
                })
                add(PaletteCommand("toggle_comment", context.getString(R.string.shortcut_toggle_comment), shortcutOf(com.invictus.kodex.core.editor.KeyAction.TOGGLE_COMMENT), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.ToggleCommentAction.perform(it, activePath, context) }
                })
                add(PaletteCommand("duplicate_line", context.getString(R.string.qa_duplicate_line), shortcutOf(com.invictus.kodex.core.editor.KeyAction.COPY_LINE_DOWN), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.DuplicateLineAction.perform(it, activePath, context) }
                })
                add(PaletteCommand("delete_line", context.getString(R.string.shortcut_delete_line), shortcutOf(com.invictus.kodex.core.editor.KeyAction.DELETE_LINE), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.DeleteLineAction.perform(it, activePath, context) }
                })
                add(PaletteCommand("fold", context.getString(R.string.shortcut_fold), shortcutOf(com.invictus.kodex.core.editor.KeyAction.FOLD), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.foldAtLine(it, it.cursor.leftLine) }
                })
                add(PaletteCommand("unfold", context.getString(R.string.shortcut_unfold), shortcutOf(com.invictus.kodex.core.editor.KeyAction.UNFOLD), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.unfoldAtLine(it, it.cursor.leftLine) }
                })
                add(PaletteCommand("toggle_fold", context.getString(R.string.qa_toggle_fold), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.toggleAtLine(it, it.cursor.leftLine) }
                })
                add(PaletteCommand("fold_all", context.getString(R.string.shortcut_fold_all), shortcutOf(com.invictus.kodex.core.editor.KeyAction.FOLD_ALL), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.foldAll(it) }
                })
                add(PaletteCommand("unfold_all", context.getString(R.string.shortcut_unfold_all), shortcutOf(com.invictus.kodex.core.editor.KeyAction.UNFOLD_ALL), enabled = activeBuffer != null) {
                    handle.editor?.let { com.invictus.kodex.core.editor.folding.EditorFoldingAdapter.expandAll(it) }
                })
                add(PaletteCommand("toggle_bracket_colorization", context.getString(R.string.palette_toggle_bracket_colorization)) {
                    viewModel.setBracketColorizationEnabled(!bracketColorizationEnabled)
                })
                add(PaletteCommand("toggle_code_folding", context.getString(R.string.palette_toggle_code_folding)) {
                    viewModel.setCodeFoldingEnabled(!codeFoldingEnabled)
                })
                add(PaletteCommand("toggle_indent_guides", context.getString(R.string.palette_toggle_indent_guides)) {
                    viewModel.setIndentGuidesEnabled(!indentGuidesEnabled)
                })
                add(PaletteCommand("toggle_current_line", context.getString(R.string.palette_toggle_current_line)) {
                    viewModel.setHighlightCurrentLine(!highlightCurrentLine)
                })
                add(PaletteCommand("toggle_autocomplete", context.getString(R.string.palette_toggle_autocomplete)) {
                    viewModel.setAutocompleteEnabled(!autocompleteEnabled)
                })
                add(PaletteCommand("toggle_status_bar", context.getString(R.string.palette_toggle_status_bar)) {
                    viewModel.setShowStatusBar(!showStatusBar)
                })
                add(PaletteCommand("toggle_breadcrumbs", context.getString(R.string.palette_toggle_breadcrumbs)) {
                    viewModel.setShowBreadcrumbs(!showBreadcrumbs)
                })
                add(PaletteCommand("zoom_in", context.getString(R.string.shortcut_zoom_in), shortcutOf(com.invictus.kodex.core.editor.KeyAction.ZOOM_IN), enabled = activeBuffer != null) {
                    handle.editor?.let { editor ->
                        val next = (editor.textSizePx + 3f).coerceAtMost(MAX_PINCH_TEXT_SIZE_PX)
                        editor.setTextSizePx(next)
                        viewModel.setFontSizePx(next)
                    }
                })
                add(PaletteCommand("zoom_out", context.getString(R.string.shortcut_zoom_out), shortcutOf(com.invictus.kodex.core.editor.KeyAction.ZOOM_OUT), enabled = activeBuffer != null) {
                    handle.editor?.let { editor ->
                        val next = (editor.textSizePx - 3f).coerceAtLeast(MIN_PINCH_TEXT_SIZE_PX)
                        editor.setTextSizePx(next)
                        viewModel.setFontSizePx(next)
                    }
                })
                add(PaletteCommand("zoom_reset", context.getString(R.string.shortcut_zoom_reset), shortcutOf(com.invictus.kodex.core.editor.KeyAction.ZOOM_RESET), enabled = activeBuffer != null) {
                    handle.editor?.setTextSize(DEFAULT_TEXT_SIZE_SP)
                    viewModel.setFontSizePx(0f)
                })
                if (onToggleSidebar != null) {
                    add(PaletteCommand("toggle_sidebar", context.getString(R.string.shortcut_toggle_sidebar), shortcutOf(com.invictus.kodex.core.editor.KeyAction.TOGGLE_SIDEBAR)) {
                        onToggleSidebar()
                    })
                }
                if (terminalEnabled) {
                    add(PaletteCommand("toggle_terminal", context.getString(R.string.shortcut_toggle_terminal), shortcutOf(com.invictus.kodex.core.editor.KeyAction.TOGGLE_TERMINAL)) {
                        showTerminalSplit = !showTerminalSplit
                    })
                }
                add(PaletteCommand("close_tab", context.getString(R.string.shortcut_close_tab), shortcutOf(com.invictus.kodex.core.editor.KeyAction.CLOSE_TAB), enabled = activePath != null) {
                    activePath?.let { viewModel.onEvent(EditorEvent.CloseTab(it)) }
                })
                add(PaletteCommand("settings", context.getString(R.string.shortcut_open_settings), shortcutOf(com.invictus.kodex.core.editor.KeyAction.OPEN_SETTINGS)) {
                    onOpenSettings()
                })
            }
        }
        CommandPaletteDialog(
            commands = commands,
            onDismiss = {
                showCommandPalette = false
                handle.editor?.requestFocus()
            },
        )
    }

    state.pendingClose?.let { pending ->
        UnsavedChangesDialog(pending = pending, onEvent = viewModel::onEvent)
    }
    if (showSymbolCustomize) {
        SymbolBarCustomizeDialog(
            current = symbolBar,
            onSave = { viewModel.setSymbolBar(it); showSymbolCustomize = false },
            onResetDefault = { viewModel.setSymbolBar(EditorSettingsStore.DEFAULT_SYMBOLS); showSymbolCustomize = false },
            onDismiss = { showSymbolCustomize = false },
        )
    }
}

/**
 * Fixed-height top bar (never collapses on scroll/zoom). Back, search, save and the overflow menu
 * stay pinned; the other action icons swipe horizontally when they don't all fit.
 */
@Composable
private fun EditorTopBar(
    onBack: () -> Unit,
    showBackButton: Boolean,
    actions: @Composable () -> Unit,
    pinned: @Composable () -> Unit,
    overflow: @Composable () -> Unit,
    navigationIcon: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            } else if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(XIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            }
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) { actions() }
            pinned()
            overflow()
            trailingAction?.invoke()
        }
    }
}

/** Undo/redo: plain icon, dimmed while there is nothing to undo/redo (no background highlight). */
@Composable
private fun HistoryButton(
    enabled: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun EditorOverflowMenu(
    activePath: String?,
    anyDirty: Boolean,
    onOpenFile: () -> Unit,
    onCommandPalette: () -> Unit,
    onGoToLine: () -> Unit,
    onEvent: (EditorEvent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(XIcons.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shortcut_command_palette)) },
                leadingIcon = { Icon(XIcons.Search, contentDescription = null) },
                onClick = {
                    open = false
                    onCommandPalette()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_open_file)) },
                leadingIcon = { Icon(XIcons.InsertDriveFile, contentDescription = null) },
                onClick = {
                    open = false
                    onOpenFile()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shortcut_go_to_line)) },
                leadingIcon = { Icon(XIcons.Code, contentDescription = null) },
                enabled = activePath != null,
                onClick = {
                    open = false
                    onGoToLine()
                },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_save_all)) },
                leadingIcon = { Icon(XIcons.Save, contentDescription = null) },
                enabled = anyDirty,
                onClick = {
                    open = false
                    onEvent(EditorEvent.SaveAll)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.editor_close_tab)) },
                leadingIcon = { Icon(XIcons.Close, contentDescription = null) },
                enabled = activePath != null,
                onClick = {
                    open = false
                    activePath?.let { onEvent(EditorEvent.CloseTab(it)) }
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.editor_close_others)) },
                leadingIcon = { Icon(XIcons.CloseOthers, contentDescription = null) },
                enabled = activePath != null,
                onClick = {
                    open = false
                    activePath?.let { onEvent(EditorEvent.CloseOthers(it)) }
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.editor_close_all)) },
                leadingIcon = { Icon(XIcons.ClearAll, contentDescription = null) },
                onClick = {
                    open = false
                    onEvent(EditorEvent.CloseAll)
                },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_settings)) },
                leadingIcon = { Icon(XIcons.Settings, contentDescription = null) },
                onClick = {
                    open = false
                    onOpenSettings()
                },
            )
        }
    }
}

/**
 * Drag-to-reorder tab strip. Long-press then drag reorders (a plain tap still just switches
 * tabs; long-press and release without moving opens the tab menu). The dragged tab follows the
 * finger and swaps past a neighbor once it crosses that neighbor's midpoint.
 *
 * Two things used to break this: the tab's own long-click handler consumed the gesture before
 * the drag detector could use it, and the drag lambda kept reading the tab list from the
 * composition it was created in, so after the first swap every later swap used stale indices.
 */
@Composable
private fun TabBar(state: EditorUiState, onEvent: (EditorEvent) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.activePath) {
        val index = state.tabs.indexOfFirst { it.path == state.activePath }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.animateScrollToItem(index)
        }
    }

    var draggingPath by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var menuPath by remember { mutableStateOf<String?>(null) }
    val tabsNow by rememberUpdatedState(state.tabs)
    val moveSlopPx = with(LocalDensity.current) { 8.dp.toPx() }
    // Filled in by each tab's onGloballyPositioned; used to size neighbor swap thresholds.
    val itemWidths = remember { mutableMapOf<String, Float>() }

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer),
        verticalAlignment = Alignment.Bottom,
    ) {
        itemsIndexed(state.tabs, key = { _, tab -> tab.path }) { _, tab ->
            val isDragging = tab.path == draggingPath
            EditorTab(
                tab = tab,
                selected = tab.path == state.activePath,
                onSelect = { onEvent(EditorEvent.Select(tab.path)) },
                menuOpen = menuPath == tab.path,
                onDismissMenu = { menuPath = null },
                onClose = { onEvent(EditorEvent.CloseTab(tab.path)) },
                onTogglePin = { onEvent(EditorEvent.TogglePin(tab.path)) },
                onCloseOthers = { onEvent(EditorEvent.CloseOthers(tab.path)) },
                onCloseAll = { onEvent(EditorEvent.CloseAll) },
                modifier = Modifier
                    .onGloballyPositioned { coords -> itemWidths[tab.path] = coords.size.width.toFloat() }
                    .zIndex(if (isDragging) 1f else 0f)
                    .let { m ->
                        if (isDragging) m.offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                        else m.animateItem()
                    }
                    .pointerInput(tab.path) {
                        var totalMove = 0f
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingPath = tab.path
                                dragOffsetX = 0f
                                totalMove = 0f
                                onEvent(EditorEvent.Select(tab.path))
                            },
                            onDragEnd = {
                                // Held without moving: behave like the old long-press menu.
                                if (totalMove < moveSlopPx) menuPath = tab.path
                                draggingPath = null
                                dragOffsetX = 0f
                            },
                            onDragCancel = {
                                draggingPath = null
                                dragOffsetX = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffsetX += amount.x
                                totalMove += kotlin.math.abs(amount.x)
                                val tabs = tabsNow
                                val myWidth = itemWidths[tab.path] ?: return@detectDragGesturesAfterLongPress
                                val fromIndex = tabs.indexOfFirst { it.path == tab.path }
                                if (fromIndex < 0) return@detectDragGesturesAfterLongPress
                                if (dragOffsetX > 0) {
                                    val next = tabs.getOrNull(fromIndex + 1) ?: return@detectDragGesturesAfterLongPress
                                    val nextWidth = itemWidths[next.path] ?: myWidth
                                    if (dragOffsetX > nextWidth / 2) {
                                        onEvent(EditorEvent.Reorder(fromIndex, fromIndex + 1))
                                        dragOffsetX -= nextWidth
                                    }
                                } else {
                                    val prev = if (fromIndex > 0) tabs[fromIndex - 1] else null
                                    if (prev != null) {
                                        val prevWidth = itemWidths[prev.path] ?: myWidth
                                        if (-dragOffsetX > prevWidth / 2) {
                                            onEvent(EditorEvent.Reorder(fromIndex, fromIndex - 1))
                                            dragOffsetX += prevWidth
                                        }
                                    }
                                }
                            },
                        )
                    },
            )
        }
    }
}

@Composable
private fun EditorTab(
    tab: EditorTabUi,
    selected: Boolean,
    onSelect: () -> Unit,
    menuOpen: Boolean,
    onDismissMenu: () -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onCloseOthers: () -> Unit,
    onCloseAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabShape = MaterialTheme.shapes.small.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp))
    val indicatorColor = MaterialTheme.colorScheme.primary
    Surface(
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
        shape = tabShape,
        modifier = modifier
            .height(40.dp)
            .clip(tabShape)
            .clickable(onClick = onSelect),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .drawWithContent {
                    drawContent()
                    if (selected) {
                        val strokePx = 2.5.dp.toPx()
                        drawRect(
                            color = indicatorColor,
                            topLeft = androidx.compose.ui.geometry.Offset.Zero,
                            size = androidx.compose.ui.geometry.Size(size.width, strokePx),
                        )
                    }
                },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxHeight().padding(start = 10.dp, end = 2.dp),
            ) {
            if (tab.isPinned) {
                Icon(
                    imageVector = XIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp).padding(end = 4.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            FileTypeIcon(name = tab.name, isDirectory = false, size = 18.dp)
            Text(
                text = tab.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp).widthIn(max = 160.dp),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (tab.dirty) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = XIcons.Close,
                    contentDescription = stringResource(R.string.editor_close_tab),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = onDismissMenu) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (tab.isPinned) R.string.editor_unpin_tab else R.string.editor_pin_tab,
                        ),
                    )
                },
                leadingIcon = { Icon(XIcons.Pin, contentDescription = null) },
                onClick = { onDismissMenu(); onTogglePin() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.editor_close_others)) },
                leadingIcon = { Icon(XIcons.CloseOthers, contentDescription = null) },
                onClick = { onDismissMenu(); onCloseOthers() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.editor_close_all)) },
                leadingIcon = { Icon(XIcons.ClearAll, contentDescription = null) },
                onClick = { onDismissMenu(); onCloseAll() },
            )
        }
        }
    }
}

@Composable
private fun UnsavedChangesDialog(pending: PendingClose, onEvent: (EditorEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(EditorEvent.DismissPendingClose) },
        title = { Text(stringResource(R.string.editor_unsaved_title)) },
        text = {
            Text(
                if (pending.dirtyNames.size == 1) {
                    stringResource(R.string.editor_unsaved_one, pending.dirtyNames.first())
                } else {
                    stringResource(R.string.editor_unsaved_many, pending.dirtyNames.size)
                },
            )
        },
        confirmButton = {
            TextButton(onClick = { onEvent(EditorEvent.ConfirmSaveAndClose) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onEvent(EditorEvent.DismissPendingClose) }) {
                    Text(stringResource(R.string.action_cancel))
                }
                TextButton(onClick = { onEvent(EditorEvent.ConfirmDiscardAndClose) }) {
                    Text(stringResource(R.string.action_discard))
                }
            }
        },
    )
}

@Composable
private fun EditorBreadcrumbsBar(path: String, projectRoot: File?) {
    val relative = remember(path, projectRoot?.path) {
        val rootPath = projectRoot?.path
        if (rootPath != null && path.startsWith("$rootPath/")) {
            path.removePrefix("$rootPath/").split('/')
        } else {
            listOfNotNull(File(path).parentFile?.name, File(path).name)
        }
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            relative.forEachIndexed { index, segment ->
                val isLast = index == relative.lastIndex
                Text(
                    text = segment,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLast) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (!isLast) {
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorStatusBar(
    line: Int,
    column: Int,
    tabSize: Int,
    charsetName: String,
    lineEnding: String,
    wordWrap: Boolean,
    languageLabel: String,
    onGoToLine: () -> Unit,
    onCycleTabSize: () -> Unit,
    onToggleWordWrap: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Ln $line, Col $column",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(onClick = onGoToLine).padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Text(
                text = "Spaces: $tabSize",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(onClick = onCycleTabSize).padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Text(
                text = charsetName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = lineEnding,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (wordWrap) "Wrap: On" else "Wrap: Off",
                style = MaterialTheme.typography.labelSmall,
                color = if (wordWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(onClick = onToggleWordWrap).padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Text(
                text = languageLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val FIND_DEBOUNCE_MS = 300L
private const val FIND_COUNT_MAX_CHARS = 2_000_000
private const val FIND_COUNT_CAP = 10_000
