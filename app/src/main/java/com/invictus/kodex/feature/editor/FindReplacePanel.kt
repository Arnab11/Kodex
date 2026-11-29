package com.invictus.kodex.feature.editor

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.invictus.kodex.R
import com.invictus.kodex.ui.icons.XIcons
import java.util.regex.PatternSyntaxException

/**
 * Transient find/replace UI state for one editor visit. Not persisted (plan 3.2, M4): closing
 * the panel or switching tabs just drops it, same as ACSIDE.
 */
class FindReplaceState {
    var query: String by mutableStateOf("")
    var replacement: String by mutableStateOf("")
    var caseSensitive: Boolean by mutableStateOf(false)
    var useRegex: Boolean by mutableStateOf(false)
    var replaceExpanded: Boolean by mutableStateOf(false)

    /** Count of matches in the active tab's current text, or null while [query] is an invalid regex. */
    var matchCount: Int? by mutableStateOf<Int?>(0)

    /** Bumped by the editor's edit callback so a recompute runs while the panel is open. */
    var editEpoch: Int by mutableIntStateOf(0)

    fun reset() {
        query = ""
        replacement = ""
        matchCount = 0
    }
}

/**
 * Counts matches independently of Sora's own searcher (which only exposes navigation, not a
 * stable count) so the panel can show "12 matches" / a regex-error state without depending on
 * [io.github.rosemoe.sora.widget.EditorSearcher] internals that aren't part of its stable API.
 */
fun countMatches(
    text: CharSequence,
    query: String,
    caseSensitive: Boolean,
    useRegex: Boolean,
    cap: Int = Int.MAX_VALUE,
): Int? {
    if (query.isEmpty()) return 0
    val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
    return try {
        val pattern = if (useRegex) Regex(query, options) else Regex(Regex.escape(query), options)
        var count = 0
        var start = 0
        while (start <= text.length) {
            val match = pattern.find(text, start) ?: break
            count++
            if (count >= cap) break
            start = if (match.range.isEmpty()) match.range.first + 1 else match.range.last + 1
        }
        count
    } catch (_: PatternSyntaxException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Composable
fun FindReplacePanel(
    state: FindReplaceState,
    onQueryChange: (String) -> Unit,
    onFindNext: () -> Unit,
    onFindPrevious: () -> Unit,
    onReplace: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val matchCount = state.matchCount
    val hasMatches = (matchCount ?: 0) > 0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.find_hint),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                XIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        isError = matchCount == null,
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                Text(
                                    text = when {
                                        matchCount == null -> stringResource(R.string.find_invalid_regex)
                                        else -> matchCount.toString()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (matchCount == null) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                        },
                    )
                    IconButton(onClick = onFindPrevious, enabled = hasMatches, modifier = Modifier.size(38.dp)) {
                        Icon(XIcons.KeyboardArrowUp, contentDescription = stringResource(R.string.find_previous))
                    }
                    IconButton(onClick = onFindNext, enabled = hasMatches, modifier = Modifier.size(38.dp)) {
                        Icon(XIcons.KeyboardArrowDown, contentDescription = stringResource(R.string.find_next))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                        Icon(XIcons.Close, contentDescription = stringResource(R.string.find_close))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = state.caseSensitive,
                        onClick = { state.caseSensitive = !state.caseSensitive },
                        label = { Text(stringResource(R.string.find_case_sensitive), style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.height(32.dp).widthIn(min = 0.dp),
                    )
                    FilterChip(
                        selected = state.useRegex,
                        onClick = { state.useRegex = !state.useRegex },
                        label = { Text(stringResource(R.string.find_use_regex), style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.height(32.dp),
                    )
                    FilterChip(
                        selected = state.replaceExpanded,
                        onClick = { state.replaceExpanded = !state.replaceExpanded },
                        label = { Text(stringResource(R.string.find_replace), style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.height(32.dp),
                    )
                }
                if (state.replaceExpanded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = state.replacement,
                            onValueChange = { state.replacement = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            shape = RoundedCornerShape(12.dp),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.find_replace_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                        )
                        FilledTonalButton(
                            onClick = onReplace,
                            enabled = hasMatches,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(stringResource(R.string.find_replace_one))
                        }
                        TextButton(onClick = onReplaceAll, enabled = hasMatches) {
                            Text(stringResource(R.string.find_replace_all))
                        }
                    }
                }
            }
        }
    }
}
