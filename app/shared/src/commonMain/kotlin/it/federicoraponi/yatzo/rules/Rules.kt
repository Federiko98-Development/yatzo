package it.federicoraponi.yatzo.rules

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// The server has the same logic in Go: both must pass rules-tests/cases.json.

/** A box of the score sheet. [face] is the die face of the upper boxes. */
@Serializable
enum class Category(val face: Int? = null) {
    @SerialName("ones") Ones(1),
    @SerialName("twos") Twos(2),
    @SerialName("threes") Threes(3),
    @SerialName("fours") Fours(4),
    @SerialName("fives") Fives(5),
    @SerialName("sixes") Sixes(6),
    @SerialName("threeOfAKind") ThreeOfAKind,
    @SerialName("fourOfAKind") FourOfAKind,
    @SerialName("fullHouse") FullHouse,
    @SerialName("smallStraight") SmallStraight,
    @SerialName("largeStraight") LargeStraight,
    @SerialName("yahtzee") Yahtzee,
    @SerialName("chance") Chance;

    companion object {
        val upper = entries.filter { it.face != null }
        val lower = entries.filter { it.face == null }
    }
}

const val UPPER_BONUS_THRESHOLD = 63
const val UPPER_BONUS = 35
const val YAHTZEE_VALUE = 50
const val YAHTZEE_BONUS = 100

/** The defaults are those of the games saved before a rule existed; new games start from [NewGame]. */
@Serializable
data class GameOptions(
    val yahtzeeBonus: Boolean = true,
    val joker: Boolean = true,
    /** The Yahtzee box takes a zero only when it is the last one left. */
    val zeroYahtzeeLast: Boolean = false,
    /** Not a rule: players of a lobby may ask the app where to score their dice. */
    val diceHelp: Boolean = true,
    /** Not a rule: how many moves each player of a lobby may contest. Null is without limit, 0 is none. */
    val maxContests: Int? = null,
) {
    companion object {
        val NewGame = GameOptions(zeroYahtzeeLast = true)
    }
}

/**
 * A scored box. [extraYahtzee] is the die face (1-6) when the roll was a
 * Yahtzee and the Yahtzee box was already used, otherwise 0.
 */
@Serializable
data class Move(val category: Category, val value: Int, val extraYahtzee: Int = 0)

data class Score(
    val upper: Int,
    val upperBonus: Int,
    val lower: Int,
    val yahtzeeBonus: Int,
    val complete: Boolean,
) {
    val total get() = upper + upperBonus + lower + yahtzeeBonus
}

/** The moves of one player, in the order they were made. */
@Serializable
data class Sheet(val options: GameOptions = GameOptions(), val moves: List<Move> = emptyList()) {
    operator fun get(category: Category): Move? = moves.find { it.category == category }

    fun isUsed(category: Category) = get(category) != null

    /** Values that can go in a box. [face] is 0, or the die face of a declared extra Yahtzee. */
    fun allowed(category: Category, face: Int = 0): List<Int> = when {
        isUsed(category) -> emptyList()
        face != 0 -> allowedForYahtzee(category, face)
        category == Category.Yahtzee && !canZeroYahtzee -> listOf(YAHTZEE_VALUE)
        !isUsed(Category.Yahtzee) -> baseValues(category)
        else -> baseValues(category).filter { value ->
            val implied = impliedFace(category, value)
            implied == 0 || value in allowedForYahtzee(category, implied)
        }
    }

    /** False while the rules want the Yahtzee box kept for a real Yahtzee. */
    val canZeroYahtzee get() = !options.zeroYahtzeeLast || moves.size >= Category.entries.size - 1

    /**
     * Faces of an extra Yahtzee worth declaring in this box. A zero counts only
     * when no other box is worth more, because the bonus would be lost otherwise.
     */
    fun extraYahtzeeFaces(category: Category): List<Int> = (1..6).filter { face ->
        val value = allowed(category, face).firstOrNull()
        when (value) {
            null -> false
            0 -> earnsYahtzeeBonus && Category.entries.none { other -> allowed(other, face).any { it > 0 } }
            else -> true
        }
    }

    private fun allowedForYahtzee(category: Category, face: Int): List<Int> {
        if (face !in 1..6 || !isUsed(Category.Yahtzee) || category == Category.Yahtzee) return emptyList()
        val isUpper = category.face != null
        val sum = 5 * face
        if (!options.joker) {
            val worthless = isUpper && category.face != face || category in fixedValues
            return listOf(if (worthless) 0 else sum)
        }
        val match = Category.upper[face - 1]
        return when {
            !isUsed(match) -> if (category == match) listOf(sum) else emptyList()
            isUpper -> if (Category.lower.all(::isUsed)) listOf(0) else emptyList()
            else -> listOf(fixedValues[category] ?: sum)
        }
    }

    /**
     * The move that five real [dice] make in a box, or null when the rules do not allow it.
     * Unlike [allowed], which knows only the score, here the dice tell everything.
     */
    fun moveFor(category: Category, dice: List<Int>): Move? {
        val extra = if (dice.distinct().size == 1 && isUsed(Category.Yahtzee)) dice.first() else 0
        val allowed = allowed(category, extra)
        val value = if (extra != 0) allowed.singleOrNull() else worth(category, dice).takeIf { it in allowed }
        return value?.let { Move(category, it, extra) }
    }

    /**
     * Adds a move, or returns null when it is not allowed. Values that only five
     * equal dice can give count as an extra Yahtzee even when not declared.
     */
    fun play(move: Move): Sheet? {
        val complete = if (move.extraYahtzee == 0 && isUsed(Category.Yahtzee)) {
            move.copy(extraYahtzee = impliedFace(move.category, move.value))
        } else {
            move
        }
        if (complete.value !in allowed(complete.category, complete.extraYahtzee)) return null
        return copy(moves = moves + complete)
    }

    /** The sheet when [category] was scored: it tells which values were possible. */
    fun before(category: Category) = copy(moves = moves.takeWhile { it.category != category })

    /**
     * Corrects the move of a box, wherever it is. The later moves are checked
     * again, because extra Yahtzees depend on what came before: null if one fails.
     */
    fun replace(category: Category, move: Move): Sheet? {
        val start = before(category)
        val later = moves.drop(start.moves.size + 1)
        return later.fold(start.play(move)) { sheet, next -> sheet?.play(next) }
    }

    fun undo() = copy(moves = moves.dropLast(1))

    /** True when one more Yahtzee is worth the bonus. */
    val earnsYahtzeeBonus get() = options.yahtzeeBonus && get(Category.Yahtzee)?.value == YAHTZEE_VALUE

    val score: Score by lazy {
        val (upper, lower) = moves.partition { it.category.face != null }
        val upperSum = upper.sumOf { it.value }
        Score(
            upper = upperSum,
            upperBonus = if (upperSum >= UPPER_BONUS_THRESHOLD) UPPER_BONUS else 0,
            lower = lower.sumOf { it.value },
            yahtzeeBonus = if (earnsYahtzeeBonus) moves.count { it.extraYahtzee != 0 } * YAHTZEE_BONUS else 0,
            complete = moves.size == Category.entries.size,
        )
    }
}

/** Boxes that five equal dice can fill only as a Joker. */
val Category.needsJoker get() = this in fixedValues

private val fixedValues = mapOf(
    Category.FullHouse to 25,
    Category.SmallStraight to 30,
    Category.LargeStraight to 40,
)

private fun baseValues(category: Category): List<Int> = when (category) {
    Category.ThreeOfAKind, Category.FourOfAKind -> listOf(0) + (5..30)
    Category.Chance -> (5..30).toList()
    Category.Yahtzee -> listOf(0, YAHTZEE_VALUE)
    else -> category.face?.let { face -> (0..5).map { it * face } } ?: listOf(0, fixedValues.getValue(category))
}

/** Points of five dice in a box, whatever the rest of the sheet. */
fun worth(category: Category, dice: List<Int>): Int {
    val most = dice.groupingBy { it }.eachCount().values.sortedDescending()
    fun straight(length: Int) = (1..7 - length).any { first -> dice.containsAll((first..<first + length).toList()) }
    val sum = dice.sum()
    return when (category) {
        Category.ThreeOfAKind -> if (most[0] >= 3) sum else 0
        Category.FourOfAKind -> if (most[0] >= 4) sum else 0
        Category.FullHouse -> if (most == listOf(3, 2)) 25 else 0
        Category.SmallStraight -> if (straight(4)) 30 else 0
        Category.LargeStraight -> if (straight(5)) 40 else 0
        Category.Yahtzee -> if (most[0] == 5) YAHTZEE_VALUE else 0
        Category.Chance -> sum
        else -> dice.filter { it == category.face }.sum()
    }
}

/** The face when only five equal dice give that value, otherwise 0. */
private fun impliedFace(category: Category, value: Int): Int = when (category) {
    Category.ThreeOfAKind, Category.FourOfAKind, Category.Chance -> when (value) {
        5 -> 1
        30 -> 6
        else -> 0
    }
    else -> category.face?.takeIf { value == 5 * it } ?: 0
}
