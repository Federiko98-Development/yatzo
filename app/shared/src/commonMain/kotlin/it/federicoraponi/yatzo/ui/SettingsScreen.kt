package it.federicoraponi.yatzo.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import it.federicoraponi.yatzo.game.LanguageChoice
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.game.ThemeChoice

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(settings: SettingsStore, onBack: () -> Unit) {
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
        SwitchItem(strings.vibration, null, value.vibration, 0, 1) {
            settings.update { copy(vibration = it) }
        }
    }
}
