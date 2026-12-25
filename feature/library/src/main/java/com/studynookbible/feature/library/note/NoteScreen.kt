package com.studynookbible.feature.library.note

import com.studynookbible.core.designsystem.popIn
import com.studynookbible.core.designsystem.readableWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.feature.library.R

@Composable
internal fun NoteScreen(state: NoteState, onIntent: (NoteIntent) -> Unit) {
    BackHandler { onIntent(NoteIntent.Close) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        AppTopBar(stringResource(if (state.isNew) R.string.note_new else R.string.note_edit), onBack = { onIntent(NoteIntent.Close) }) {
            if (!state.isNew) IconButton(onClick = { onIntent(NoteIntent.Delete) }) { Icon(AppIcon.Delete, stringResource(R.string.library_delete)) }
            TextButton(onClick = { onIntent(NoteIntent.Close) }) { Text(stringResource(R.string.note_done)) }
        }
        if (state.isLoading) return@Column
        Column(Modifier.readableWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Surface(
                onClick = { onIntent(NoteIntent.OpenPassage) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(state.reference, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(state.verseText, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.note_open_passage), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { if (state.body.isEmpty()) focus.requestFocus() }
            TextField(
                value = state.title,
                onValueChange = { onIntent(NoteIntent.TitleChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.note_title_hint)) },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = plain(),
            )
            TextField(
                value = state.body,
                onValueChange = { onIntent(NoteIntent.BodyChanged(it)) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.note_body_hint)) },
                textStyle = MaterialTheme.typography.bodyLarge,
                minLines = 8,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = plain(),
            )
        }
    }
    if (state.confirmingDelete) {
        AlertDialog(
            modifier = Modifier.popIn(),
            onDismissRequest = { onIntent(NoteIntent.CancelDelete) },
            title = { Text(stringResource(R.string.note_delete_title)) },
            text = { Text(stringResource(R.string.note_delete_body)) },
            confirmButton = { TextButton(onClick = { onIntent(NoteIntent.ConfirmDelete) }) { Text(stringResource(R.string.library_delete)) } },
            dismissButton = { TextButton(onClick = { onIntent(NoteIntent.CancelDelete) }) { Text(stringResource(R.string.note_keep)) } },
        )
    }
}

@Composable
private fun plain() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)
