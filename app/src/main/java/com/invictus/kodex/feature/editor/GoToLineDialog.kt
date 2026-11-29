package com.invictus.kodex.feature.editor

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.invictus.kodex.R

@Composable
fun GoToLineDialog(
    maxLine: Int,
    onGoTo: (lineOneBased: Int, columnOneBased: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val submit = {
        val parts = input.trim().split(':')
        val line = parts.getOrNull(0)?.toIntOrNull()
        val col = parts.getOrNull(1)?.toIntOrNull() ?: 1
        if (line != null && line >= 1) {
            onGoTo(line.coerceIn(1, maxLine.coerceAtLeast(1)), col.coerceAtLeast(1))
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.go_to_line_title)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { value ->
                    if (value.all { it.isDigit() || it == ':' }) input = value
                },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.go_to_line_hint)) },
                supportingText = { Text("1–${maxLine.coerceAtLeast(1)}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = input.substringBefore(':').toIntOrNull() != null) {
                Text(stringResource(R.string.action_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
