package it.federicoraponi.yatzo.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.rules.GameOptions
import it.federicoraponi.yatzo.rules.Move
import it.federicoraponi.yatzo.rules.Sheet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock

@Serializable
data class FinishedGame(val sheet: Sheet, val finishedAt: Long)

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
 * can still be undone, and joins the history when the next one starts.
 */
class GuestGames(private val store: LocalStore) {
    private var saved by mutableStateOf(store.load<Saved>(KEY) ?: Saved())

    val current: Sheet? get() = saved.current

    /** Best total of the games before the current one. */
    val previousBest: Int? get() = saved.history.maxOfOrNull { it.sheet.score.total }

    val best: Int?
        get() = listOfNotNull(previousBest, current?.score?.takeIf { it.complete }?.total).maxOrNull()

    fun start(options: GameOptions) {
        val finished = current?.takeIf { it.score.complete }?.let { FinishedGame(it, saved.finishedAt) }
        update(Saved(current = Sheet(options), history = saved.history + listOfNotNull(finished)))
    }

    /** Returns the new sheet, or null when the move is not allowed. */
    fun play(move: Move): Sheet? {
        val next = current?.play(move) ?: return null
        val finishedAt = if (next.score.complete) Clock.System.now().toEpochMilliseconds() else 0
        update(saved.copy(current = next, finishedAt = finishedAt))
        return next
    }

    fun undo() {
        update(saved.copy(current = current?.undo(), finishedAt = 0))
    }

    private fun update(next: Saved) {
        saved = next
        store.save(KEY, next)
    }

    private companion object {
        const val KEY = "guest-games"
    }
}
