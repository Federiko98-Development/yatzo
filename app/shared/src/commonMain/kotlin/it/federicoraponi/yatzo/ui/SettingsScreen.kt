package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.Platform
import it.federicoraponi.yatzo.game.LanguageChoice
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.game.ThemeChoice
import it.federicoraponi.yatzo.net.Updater

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(platform: Platform, updater: Updater, settings: SettingsStore, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val value = settings.value
    Page(strings.settings, onBack) {
        SectionTitle(strings.theme)
        ChoiceRow(
            listOf(
                ThemeChoice.System to strings.system,
                ThemeChoice.Light to strings.light,
                ThemeChoice.Dark to strings.dark,
            ),
            value.theme,
        ) { settings.update { copy(theme = it) } }

        SectionTitle(strings.colors)
        PalettePicker(value.activePalette, value.premium) { settings.update { copy(palette = it) } }

        SectionTitle(strings.language)
        ChoiceRow(
            listOf(
                LanguageChoice.System to strings.system,
                LanguageChoice.Italian to "Italiano",
                LanguageChoice.English to "English",
            ),
            value.language,
        ) { settings.update { copy(language = it) } }

        SectionTitle("Yatzo")
        SwitchItem(strings.vibration, null, value.vibration, 0, 2) {
            settings.update { copy(vibration = it) }
        }
        VersionItem(platform, updater)
    }
}

/** The version in use. Opening the settings looks for a newer one, and then a tap installs it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VersionItem(platform: Platform, updater: Updater) {
    val strings = LocalStrings.current
    val repository = platform.repository
    val newer = updater.newer
    val progress = updater.progress
    LaunchedEffect(Unit) { updater.check() }

    SegmentedListItem(
        onClick = { if (newer != null) updater.install() else updater.check() },
        shapes = ListItemDefaults.segmentedShapes(1, 2),
        enabled = repository != null,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceBright,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
            disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        trailingContent = if (newer == null || progress != null) null else ({
            // Only looks like a button: the whole item is one.
            Text(
                strings.update,
                Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(20.dp, 10.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge,
            )
        }),
        supportingContent = {
            Text(
                when {
                    repository == null -> strings.updatesItself
                    progress != null -> strings.downloading((progress * 100).toInt())
                    updater.failed -> strings.updateFailed
                    newer != null -> strings.newVersion(newer)
                    updater.checking -> strings.checkingVersion
                    updater.latest != null -> strings.latestVersion
                    else -> strings.versionUnknown
                },
            )
        },
    ) { Text(strings.version(platform.version)) }
}
