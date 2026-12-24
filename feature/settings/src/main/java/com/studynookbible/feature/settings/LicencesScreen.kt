package com.studynookbible.feature.settings

import com.studynookbible.core.designsystem.readableWidth
import com.studynookbible.core.designsystem.AppTopBar
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.studynookbible.core.designsystem.Spacing

private data class Licence(@StringRes val title: Int, @StringRes val body: Int)

private val licences = listOf(
    Licence(R.string.licence_tamil_title, R.string.licence_tamil_body),
    Licence(R.string.licence_malayalam_title, R.string.licence_malayalam_body),
    Licence(R.string.licence_web_title, R.string.licence_web_body),
    Licence(R.string.licence_webc_title, R.string.licence_webc_body),
    Licence(R.string.licence_dra_title, R.string.licence_dra_body),
    Licence(R.string.licence_xref_title, R.string.licence_xref_body),
    Licence(R.string.licence_online_title, R.string.licence_online_body),
    Licence(R.string.licence_sora_title, R.string.licence_sora_body),
    Licence(R.string.licence_gemma_title, R.string.licence_gemma_body),
)

/** Static content, so it has no ViewModel. */
@Composable
internal fun LicencesScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(stringResource(R.string.settings_licences), onBack)
        LazyColumn(
            Modifier.readableWidth(),
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Text(
                    stringResource(R.string.licences_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Spacing.xs),
                )
            }
            items(licences) { licence ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(licence.title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(licence.body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
