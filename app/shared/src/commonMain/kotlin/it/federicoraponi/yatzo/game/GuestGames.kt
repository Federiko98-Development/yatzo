package it.federicoraponi.yatzo.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.rules.Category
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import kotlin.time.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a finished game is kept. */
enum class Place {
    /** Only here so far: it goes to the account, if there is one. */
    Pending,

    /** Only here, by choice. */
    Device,

    /** In the account too. */
    Account,
}

@Serializable
data class FinishedGame(val sheet: Sheet, val finishedAt: Long, val place: Place = Place.Pending)

@Serializable
private data class Saved(
    val current: Sheet? = null,
    val finishedAt: Long = 0,
    val history: List<FinishedGame> = emptyList(),
)

private val json = Json { ignoreUnknownKeys = true }

internal inline fun <reified T> LocalStore.load(key: String): T? =
    read(key)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

internal inline fun <reified T> LocalStore.save(key: String, value: T) = write(key, json.encodeToString(value))

/**
 * Games played alone, kept on the device. A finished game stays current, so it
 * can still be undone, and joins the history when its screen is left.
 */
class GuestGames(private val store: LocalStore) {
    private var saved by mutableStateOf(store.load<Saved>(KEY) ?: Saved())

    val current: Sheet? get() = saved.current

    val currentFinishedAt: Long get() = saved.finishedAt

    /** Every finished game, including the one still on screen. */
    val finished: List<FinishedGame> get() = saved.history + listOfNotNull(finishedCurrent())

    /** Games that are not in the account yet. */
    val pending: List<FinishedGame> get() = saved.history.filter { it.place == Place.Pending }

    private fun finishedCurrent() = current?.takeIf { it.score.complete }?.let { FinishedGame(it, saved.finishedAt) }

    fun start(options: GameOptions) {
        update(Saved(current = Sheet(options), history = finished))
    }

    /** A finished game joins the others when its screen is left. */
    fun archive() {
        if (finishedCurrent() != null) update(Saved(history = finished))
    }

    fun move(moved: List<FinishedGame>, place: Place) {
        val times = moved.map { it.finishedAt }.toSet()
        update(saved.copy(history = saved.history.map { if (it.finishedAt in times) it.copy(place = place) else it }))
    }

    /** Drops the games that the account keeps. */
    fun dropUploaded() {
        update(saved.copy(history = saved.history.filterNot { it.place == Place.Account }))
    }

    /** Returns the new sheet, or null when the move is not allowed. */
    fun play(move: Move): Sheet? {
        val next = current?.play(move) ?: return null
        val finishedAt = if (next.score.complete) Clock.System.now().toEpochMilliseconds() else 0
        update(saved.copy(current = next, finishedAt = finishedAt))
        return next
    }

    /** Corrects a box already scored. Returns false when the change is not allowed. */
    fun fix(category: Category, move: Move): Boolean {
        val next = current?.replace(category, move) ?: return false
        update(saved.copy(current = next))
        return true
    }

    fun undo() {
        update(saved.copy(current = current?.undo(), finishedAt = 0))
    }

    /** Drops the current game without counting it. */
    fun abandon() {
        update(saved.copy(current = null, finishedAt = 0))
    }

    private fun update(next: Saved) {
        saved = next
        store.save(KEY, next)
    }

    private companion object {
        const val KEY = "guest-games"
    }
}
