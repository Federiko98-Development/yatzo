package it.federicoraponi.yatzo.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.rules.GameOptions
import kotlinx.serialization.Serializable

enum class ThemeChoice { System, Light, Dark }

enum class LanguageChoice { System, Italian, English }

@Serializable
data class Settings(
    val theme: ThemeChoice = ThemeChoice.System,
    val language: LanguageChoice = LanguageChoice.System,
    val palette: Palette = Palette.Mint,
    val vibration: Boolean = true,
    /** Name and avatar used in the last lobby. */
    val name: String = "",
    val avatar: Int = 0,
    /** Taps on the die of the home, up to [GOLD_TAPS]: they unlock its secrets for good. */
    val logoTaps: Int = 0,
    /** The golden die of the home has been found. */
    val golden: Boolean = false,
    /** Rules chosen for the last game, proposed again for the next one. */
    val lastOptions: GameOptions = GameOptions(),
) {
    val hasDice get() = golden || logoTaps >= DICE_TAPS
}

const val DICE_TAPS = 32
const val GOLD_TAPS = 100

class SettingsStore(private val store: LocalStore) {
    var value by mutableStateOf(store.load<Settings>(KEY) ?: Settings())
        private set

    fun update(change: Settings.() -> Settings) {
        value = value.change()
        store.save(KEY, value)
    }

    private companion object {
        const val KEY = "settings"
    }
}
