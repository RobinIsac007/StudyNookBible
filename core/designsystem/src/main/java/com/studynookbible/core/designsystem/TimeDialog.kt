package com.studynookbible.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Picks a time of day, starting at [hour]:[minute]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, hour: Int, minute: Int, onDismiss: () -> Unit, onSet: (hour: Int, minute: Int) -> Unit) {
    val picker = rememberTimePickerState(initialHour = hour, initialMinute = minute)
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(picker) },
        confirmButton = { TextButton(onClick = { onSet(picker.hour, picker.minute) }) { Text(stringResource(R.string.designsystem_set)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.designsystem_cancel)) } },
    )
}

/** [hour]:[minute] in the phone's short time format, such as "8:00 am" or "20:00". */
fun formatTime(hour: Int, minute: Int): String = LocalTime.of(hour, minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
