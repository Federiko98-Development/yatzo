package it.federicoraponi.yatzo.lobby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.game.load
import it.federicoraponi.yatzo.game.save
import kotlinx.serialization.Serializable

/** The lobby this device is in, remembered across restarts. */
class ActiveLobby(private val store: LocalStore) {
    /** [open]: the lobby was on screen, so the app goes straight back to it. */
    @Serializable
    private data class Saved(val code: String? = null, val open: Boolean = false)

    private var saved by mutableStateOf(store.load<Saved>(KEY) ?: Saved())

    val code get() = saved.code
    val open get() = saved.open && saved.code != null

    fun enter(code: String) = update(Saved(code, open = true))
    fun close() = update(saved.copy(open = false))
    fun forget() = update(Saved())

    private fun update(next: Saved) {
        saved = next
        store.save(KEY, next)
    }

    private companion object {
        const val KEY = "lobby"
    }
}
