package com.studynookbible.feature.settings

import com.studynookbible.core.designsystem.AppSlider
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.readableWidth
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.BibleTheme
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.designsystem.readingLineHeight
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.ReadingPreferences

@Composable
internal fun SettingsScreen(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenAssistant: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(stringResource(R.string.settings_title), onBack)
        if (state.isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.isLoading) return@Column
        Column(
            Modifier.readableWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            SettingsSection(R.string.settings_section_reading, patterned = true) {
                ReadingSettings(state.preferences, onIntent)
            }
            SettingsSection(R.string.settings_section_language) { LanguageSection(state, onIntent) }
            SettingsSection(R.string.settings_section_bibles) { BiblesSection(state, onIntent) }
            SettingsSection(R.string.settings_section_reminders) { ReminderSection(state, onIntent) }
            SettingsSection(R.string.settings_section_backup) { BackupSection(state, onIntent) }
            SettingsSection(R.string.settings_section_model) { ModelSection(state, onIntent, onOpenAssistant) }
            SettingsSection(R.string.settings_section_about) {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onOpenLicences).padding(Spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(R.string.settings_licences), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.settings_licences_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(AppIcon.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ReadingSettings(preferences: ReadingPreferences, onIntent: (SettingsIntent) -> Unit) {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            AppTheme.entries.forEachIndexed { index, theme ->
                SegmentedButton(
                    selected = preferences.theme == theme,
                    onClick = { onIntent(SettingsIntent.SelectTheme(theme)) },
                    shape = SegmentedButtonDefaults.itemShape(index, AppTheme.entries.size),
                    // Four labels share one row; the fill alone shows the choice, leaving room for longer words.
                    icon = {},
                    label = { Text(stringResource(theme.labelRes()), maxLines = 1) },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AppSlider(
            value = preferences.fontSize,
            onValueChange = { onIntent(SettingsIntent.ChangeFontSize(it)) },
            range = ReadingPreferences.FontSizeRange,
            label = stringResource(R.string.settings_text_size),
        )
        AppSlider(
            value = preferences.lineSpacing,
            onValueChange = { onIntent(SettingsIntent.ChangeLineSpacing(it)) },
            range = ReadingPreferences.LineSpacingRange,
            label = stringResource(R.string.settings_line_spacing),
        )
        Surface(color = MaterialTheme.colorScheme.background, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(
                    stringResource(R.string.settings_preview_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    stringResource(R.string.settings_preview_text),
                    fontSize = preferences.fontSize.sp,
                    lineHeight = readingLineHeight(preferences.fontSize, preferences.lineSpacing),
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(@StringRes title: Int, patterned: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            stringResource(title).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = Spacing.xs),
        )
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            // Only the first card carries the screen's pattern, drifting slowly; the rest stay plain.
            val pattern = if (patterned) Modifier.cardPattern(CardPattern.Rosette, animate = true) else Modifier
            Column(Modifier.fillMaxWidth().then(pattern), content = content)
        }
    }
}

@StringRes
private fun AppTheme.labelRes(): Int = when (this) {
    AppTheme.System -> R.string.settings_theme_system
    AppTheme.Light -> R.string.settings_theme_light
    AppTheme.Sepia -> R.string.settings_theme_sepia
    AppTheme.Dark -> R.string.settings_theme_dark
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    BibleTheme {
        SettingsScreen(SettingsState(isLoading = false), onIntent = {}, onBack = {}, onOpenLicences = {}, onOpenAssistant = {})
    }
}
