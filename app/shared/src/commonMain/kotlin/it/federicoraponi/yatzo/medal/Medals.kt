package it.federicoraponi.yatzo.medal

import it.federicoraponi.yatzo.designsystem.Medal
import kotlinx.serialization.Serializable

/** A medal of the person who uses the app. [won] is when each of the [goals] was reached, as far as they are. */
@Serializable
data class MedalProgress(val kind: String, val goals: List<Int>, val value: Int, val won: List<Long> = emptyList()) {
    /** Null when it is of a newer version. */
    val medal get() = Medal.of(kind)
    val level get() = won.size.coerceAtMost(goals.size)

    /** What is asked for next. Null when there is nothing left to win. */
    val next get() = goals.getOrNull(level)

    /** Games can be deleted, medals cannot. */
    val count get() = maxOf(value, goals.getOrElse(level - 1) { 0 })
}

/** A medal won by someone. The [level] goes from 1 to [of]; it was won by reaching [goal]. */
@Serializable
data class HeldMedal(val kind: String, val level: Int, val of: Int, val goal: Int) {
    val medal get() = Medal.of(kind)
}

/** Won with the game that has just ended by a player of the lobby. */
@Serializable
data class NewMedal(val player: String, val kind: String, val level: Int, val of: Int, val goal: Int) {
    val medal get() = Medal.of(kind)
}

/** What the others see of an account. [medal] is the one it shows. */
@Serializable
data class PlayerCard(
    val medal: HeldMedal? = null,
    val medals: List<HeldMedal> = emptyList(),
    val games: Int,
    val wins: Int,
    val best: Int,
    /** Games won in a row. */
    val streak: Int = 0,
)
