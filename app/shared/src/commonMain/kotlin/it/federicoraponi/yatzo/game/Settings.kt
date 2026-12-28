package it.federicoraponi.yatzo.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.designsystem.CRYSTAL_AVATAR_BIT
import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.designsystem.GOLDEN_AVATAR
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.designsystem.Treasure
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
    /** The sheet as a grid of two columns instead of a list. */
    val grid: Boolean = false,
    /** Name and avatar used in the last lobby. */
    val name: String = "",
    val avatar: Int = 0,
    /** Taps on the die of the home, up to [CRYSTAL_TAPS]: they unlock its secrets for good. */
    val logoTaps: Int = 0,
    /** The golden die of the home has been found. */
    val golden: Boolean = false,
    /** A Yahtzee with the dice of the home has won [Palette.Gold]. */
    val premium: Boolean = false,
    /** Dice won with the ones of the home or in digital games, as the sum of their [DiceSet.bit], and [CRYSTAL_AVATAR_BIT]. */
    val wonDice: Int = 0,
    val dice: DiceSet = DiceSet.Classic,
    /** Newer version whose notice has been closed. */
    val skippedVersion: String = "",
    /** Rules chosen for the last game played alone, proposed again for the next one. */
    val rules: GameOptions = GameOptions.NewGame,
    /** The same for the last lobby. Null before the first one, and in settings saved when [rules] was for both. */
    val lobbyRules: GameOptions? = null,
) {
    val newLobbyRules get() = lobbyRules ?: rules

    val hasDice get() = golden || logoTaps >= DICE_TAPS

    /** The dice to choose from. */
    val diceSets get() = DiceSet.entries.filter {
        when (it) {
            DiceSet.Classic -> true
            DiceSet.Gold -> premium
            else -> wonDice and it.bit != 0
        }
    }
    val activeDice get() = if (dice in diceSets) dice else DiceSet.Classic

    val hasCrystalAvatar get() = wonDice and CRYSTAL_AVATAR_BIT != 0

    /** The avatars only for who has won them. */
    val wonAvatars get() = buildList {
        if (golden) add(GOLDEN_AVATAR)
        for (treasure in Treasure.entries) {
            val bit = if (treasure == Treasure.Crystal) CRYSTAL_AVATAR_BIT else treasure.bit
            if (wonDice and bit != 0) add(treasure.avatar)
        }
    }

    fun has(palette: Palette) = when (palette) {
        Palette.Gold -> premium
        Palette.Carbon -> wonDice and Treasure.Carbon.bit != 0
        else -> true
    }

    /** The prize can go away with the account that holds it. */
    val activePalette get() = if (has(palette)) palette else Palette.Mint
}

const val DICE_TAPS = 32
const val GOLD_TAPS = 100
const val CRYSTAL_TAPS = 1000

/** What the app may give by itself. Only the server gives the rest. */
val FOUND_IN_APP = DiceSet.Rainbow.bit or DiceSet.TwoTone.bit or DiceSet.Night.bit or CRYSTAL_AVATAR_BIT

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
