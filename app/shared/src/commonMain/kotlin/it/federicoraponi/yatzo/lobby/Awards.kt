package it.federicoraponi.yatzo.lobby

import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.UPPER_BONUS
import it.federicoraponi.yatzo.rules.UPPER_BONUS_THRESHOLD
import it.federicoraponi.yatzo.rules.YAHTZEE_VALUE

/** What a finished game says about a player. The first ones are the rarest, and are chosen first. */
enum class AwardKind {
    /** Has this many points less than who abandoned the game. */
    BeatenByQuitter,

    /** Won with this many points less than who abandoned the game. */
    WonByStaying,

    /** Would have won with the upper bonus. The number is the missing points. */
    LostByBonus,

    /** Did not win after leading alone for this many rounds. */
    Collapse,

    /** Won after being this many points behind. */
    Comeback,

    /** Scored a Yahtzee and came last. */
    WastedYahtzee,

    /** This many points from the winner. */
    Narrow,

    /** This many Yahtzees. */
    Luck,

    /** This many boxes with a zero, more than anyone else. */
    Zeros,

    /** Last, this many points from the winner. */
    Distant,

    /** The upper bonus was this many points away. */
    MissedBonus,

    /** Won leading alone after every round. */
    Monologue,

    /** This many points in Chance. */
    PoorChance,
}

/**
 * [round] is when the number was reached, from 1; only a comeback has it.
 * [other] is who abandoned the game with more points.
 */
data class Award(val kind: AwardKind, val player: LobbyPlayer, val number: Int = 0, val round: Int = 0, val other: LobbyPlayer? = null)

private const val MOST_AWARDS = 3

/** The awards of a finished game: always the same on every device, and at most one for each player. */
fun awards(view: LobbyView): List<Award> {
    val chosen = mutableListOf<Award>()
    for (award in candidates(view).sortedBy { it.kind }) {
        if (chosen.none { it.player.id == award.player.id || it.kind == award.kind }) chosen += award
        if (chosen.size == MOST_AWARDS) break
    }
    return chosen
}

private fun candidates(view: LobbyView): List<Award> = buildList {
    val ranked = ranking(view)
    if (ranked.isEmpty() || ranked.any { !view.sheet(it.player).score.complete }) return@buildList

    // Who left after the last box had played as much as the others: nothing to laugh about.
    val quitter = standings(view).find { it.player.quit && !view.sheet(it.player).score.complete }
    val beaten = ranked.last()
    if (quitter != null && quitter.total > beaten.total) {
        val kind = if (beaten.position == 1) AwardKind.WonByStaying else AwardKind.BeatenByQuitter
        add(Award(kind, beaten.player, quitter.total - beaten.total, other = quitter.player))
    }
    if (ranked.size < 2) return@buildList

    val lines = progress(view)
    val rounds = Category.entries.indices
    val best = ranked.first().total
    val winner = ranked.first().takeIf { ranked[1].position != 1 }
    val last = ranked.last().takeIf { place -> place.position == ranked.size && winner != null }
    val zeros = ranked.associateWith { place -> view.sheet(place.player).moves.count { it.value == 0 } }

    for (place in ranked) {
        val player = place.player
        val sheet = view.sheet(player)
        val gap = best - place.total
        val missing = UPPER_BONUS_THRESHOLD - sheet.score.upper
        val led = rounds.count { lines.leaders(it).singleOrNull() == player }
        val yahtzees = sheet.moves.count { it.extraYahtzee != 0 || it.category == Category.Yahtzee && it.value == YAHTZEE_VALUE }
        val chance = sheet[Category.Chance]?.value ?: 0

        if (gap > 0 && missing in 1..10 && place.total + missing + UPPER_BONUS > best) add(Award(AwardKind.LostByBonus, player, missing))
        if (gap > 0 && led >= 7) add(Award(AwardKind.Collapse, player, led))
        if (place == winner) {
            val behind = rounds.map { round -> lines.maxOf { it.totals[round] } - lines.first { it.player == player }.totals[round] }
            val most = behind.max()
            if (most >= 40) add(Award(AwardKind.Comeback, player, most, behind.lastIndexOf(most) + 1))
            val totals = lines.first { it.player == player }.totals
            val quitters = view.players.filter { it.quit }.map { progress(view, it).totals }
            val alwaysAhead = quitters.none { quit -> quit.zip(totals).any { (other, own) -> other >= own } }
            if (led == rounds.count() && alwaysAhead) add(Award(AwardKind.Monologue, player))
        }
        if (place == last && yahtzees > 0) add(Award(AwardKind.WastedYahtzee, player))
        if (gap in 1..5) add(Award(AwardKind.Narrow, player, gap))
        if (yahtzees > 1) add(Award(AwardKind.Luck, player, yahtzees))
        val own = zeros.getValue(place)
        if (own >= 3 && zeros.values.count { it >= own } == 1) add(Award(AwardKind.Zeros, player, own))
        if (place == last && gap >= 100) add(Award(AwardKind.Distant, player, gap))
        if (missing in 1..5) add(Award(AwardKind.MissedBonus, player, missing))
        if (chance in 5..13) add(Award(AwardKind.PoorChance, player, chance))
    }
}
