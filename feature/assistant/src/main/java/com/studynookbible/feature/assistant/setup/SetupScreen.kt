package com.studynookbible.feature.assistant.setup

import com.studynookbible.core.designsystem.readableWidth
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.BibleTheme
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.feature.assistant.R

@Composable
internal fun SetupRoute(onBack: () -> Unit, viewModel: SetupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { context.contentResolver.openInputStream(it) }?.let { viewModel.onIntent(SetupIntent.Import(it)) }
    }
    SetupScreen(state, viewModel::onIntent, onBack, onImport = { pick.launch(arrayOf("*/*")) })
}

@Composable
private fun SetupScreen(state: SetupState, onIntent: (SetupIntent) -> Unit, onBack: () -> Unit, onImport: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(stringResource(R.string.setup_title), onBack)
        Column(
            Modifier.weight(1f).readableWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.setup_intro), style = MaterialTheme.typography.bodyLarge)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Fact(AppIcon.Download, R.string.setup_fact_download)
                    Fact(AppIcon.CheckCircle, R.string.setup_fact_private)
                    Fact(AppIcon.MenuBook, R.string.setup_fact_grounded)
                }
            }
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (state.installed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(if (state.installed) R.string.setup_ready else R.string.setup_not_installed),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (state.installed) Text(state.status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Progress(state, onIntent)
            state.notice?.let { notice ->
                val failed = state.detail.isNotBlank()
                Text(
                    listOf(stringResource(notice), state.detail).filter(String::isNotBlank).joinToString(" "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            val idle = state.work == null
            if (!state.installed) {
                Button(onClick = { onIntent(SetupIntent.Download) }, enabled = idle, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_download)) }
                OutlinedButton(onClick = onImport, enabled = idle, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_import)) }
            } else {
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_start)) }
                OutlinedButton(onClick = onImport, enabled = idle, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_replace)) }
                TextButton(onClick = { onIntent(SetupIntent.Remove) }, enabled = idle, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.setup_remove), color = MaterialTheme.colorScheme.error)
                }
            }
            Text(stringResource(R.string.setup_licence), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Fact(icon: AppIcon, text: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Progress(state: SetupState, onIntent: (SetupIntent) -> Unit) {
    when (state.work) {
        null -> Unit
        Work.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state.total > 0) stringResource(R.string.setup_progress, state.downloaded / MB, state.total / MB) else stringResource(R.string.setup_connecting),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { onIntent(SetupIntent.Cancel) }) { Text(stringResource(R.string.setup_cancel)) }
            }
            Text(stringResource(R.string.setup_keep_open), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Work.Importing, Work.Removing -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(stringResource(if (state.work == Work.Importing) R.string.setup_checking else R.string.setup_removing), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private const val MB = 1024 * 1024L

@Preview
@Composable
private fun SetupPreview() = BibleTheme {
    SetupScreen(SetupState(work = Work.Downloading, downloaded = 900 * MB, total = 2600 * MB), onIntent = {}, onBack = {}, onImport = {})
}
