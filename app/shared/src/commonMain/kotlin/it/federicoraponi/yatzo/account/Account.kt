package it.federicoraponi.yatzo.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.HttpMethod
import it.federicoraponi.yatzo.LocalStore
import it.federicoraponi.yatzo.PasskeyClient
import it.federicoraponi.yatzo.PasskeyException
import it.federicoraponi.yatzo.designsystem.Treasure
import it.federicoraponi.yatzo.game.DICE_TAPS
import it.federicoraponi.yatzo.game.FOUND_IN_APP
import it.federicoraponi.yatzo.game.GuestGames
import it.federicoraponi.yatzo.game.Place
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.game.load
import it.federicoraponi.yatzo.game.save
import it.federicoraponi.yatzo.medal.MedalProgress
import it.federicoraponi.yatzo.net.ApiException
import it.federicoraponi.yatzo.net.Server
import it.federicoraponi.yatzo.net.apiJson
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class Profile(
    val email: String,
    val name: String = "",
    val avatar: Int = 0,
    val dice: Boolean = false,
    val golden: Boolean = false,
    val premium: Boolean = false,
    val diceSets: Int = 0,
    val passkeys: List<Passkey> = emptyList(),
    val admin: Boolean = false,
    /** Lobby games won in a row. */
    val streak: Int = 0,
    /** Null until the server tells them. The surprises are here only once won. */
    val medals: List<MedalProgress>? = null,
    /** The kind of the medal that the others see. */
    val medal: String = "",
)

@Serializable
data class Passkey(val id: String, val createdAt: Long)

/**
 * The optional account. Name, avatar and secrets always live in the settings,
 * which work without an account too: here they are kept equal to the server.
 */
class Account(
    private val server: Server,
    private val prompt: PasskeyClient,
    private val store: LocalStore,
    private val settings: SettingsStore,
    private val games: GuestGames,
    private val history: History,
) {
    /**
     * [settled]: the person has decided about the games played before signing in. [news]: prizes still to announce.
     * [medals]: how many had been won before the app knew about them, until it is announced.
     */
    @Serializable
    private data class Saved(val profile: Profile? = null, val settled: Boolean = false, val news: Int = 0, val medals: Int = 0)

    private var saved by mutableStateOf(store.load<Saved>(KEY) ?: Saved())

    /** Null for a guest. */
    val profile get() = saved.profile
    val settled get() = saved.settled

    /** The first prize won in the games that the person does not know about yet. */
    val news get() = Treasure.entries.find { saved.news and it.bit != 0 }

    fun announced(prize: Treasure) = update(saved.copy(news = saved.news and prize.bit.inv()))

    val medalNews get() = saved.medals

    fun medalsAnnounced() = update(saved.copy(medals = 0))

    /** Chooses the medal that the others see. */
    suspend fun showMedal(kind: String) =
        exchange { server.call(HttpMethod.Patch, "/me", apiJson.encodeToString(Showcase(kind))) }

    val adminUrl get() = "${server.baseUrl}/admin"

    /** The passkey prompt that follows the code is open: other questions wait. */
    var creatingPasskey by mutableStateOf(false)
        private set

    suspend fun sendCode(email: String, language: String) {
        server.call(HttpMethod.Post, "/auth/code", apiJson.encodeToString(Code(email.trim(), language = language)))
    }

    /**
     * Creates the account or recovers it, then asks at once for a passkey, which
     * is how this device signs in from then on. If only the passkey fails the
     * person is signed in anyway.
     */
    suspend fun signIn(email: String, code: String, language: String) {
        readGames() // while still a guest, to ask about the games of this device
        enter(server.call(HttpMethod.Post, "/auth/verify", apiJson.encodeToString(Code(email.trim(), code, language))))
        creatingPasskey = true
        try {
            addPasskey()
        } catch (e: PasskeyException) {
            if (!e.alreadyHere) throw e
        } finally {
            creatingPasskey = false
        }
    }

    suspend fun signInWithPasskey() = enter(ceremony("login") { prompt.get(it).also { readGames() } })

    suspend fun addPasskey() = receive(ceremony("register", prompt::create))

    suspend fun removePasskey(id: String) = exchange { server.call(HttpMethod.Delete, "/auth/passkeys/$id") }

    suspend fun signOut() {
        quietly { push() } // the last changes, before they leave this device
        quietly { sync() }
        server.call(HttpMethod.Post, "/auth/logout")
        forget()
    }

    suspend fun delete() {
        server.call(HttpMethod.Delete, "/me")
        forget()
    }

    /** Reads what changed with the games and on other devices. */
    suspend fun refresh() = signed { exchange { server.call(HttpMethod.Get, "/me") } }

    /** Sends name, avatar and secrets when they differ. */
    suspend fun push() = signed { exchange { sendChanges() } }

    /** Null when there is nothing to send. */
    private suspend fun sendChanges(): String? {
        val known = profile ?: return null
        val now = settings.value
        val same = (now.name.isBlank() || now.name == known.name) && now.avatar == known.avatar &&
            now.hasDice == known.dice && now.golden == known.golden &&
            now.premium == known.premium && now.wonDice == known.diceSets
        if (same) return null
        val change = Change(now.name.takeIf { it.isNotBlank() }, now.avatar, now.hasDice, now.golden, now.premium, now.wonDice)
        return server.call(HttpMethod.Patch, "/me", apiJson.encodeToString(change))
    }

    /** Adds the games of this device to the account, or leaves them here. */
    suspend fun settleImport(add: Boolean) {
        if (add) {
            server.call(HttpMethod.Post, "/games/import", apiJson.encodeToString(Import(emptyList(), device = true)))
        } else {
            games.move(games.pending, Place.Device)
        }
        update(saved.copy(settled = true))
    }

    /** Uploads the solo games finished since the last time. */
    suspend fun sync() {
        if (!settled) return
        signed {
            for (part in games.pending.chunked(MAX_IMPORT)) {
                val place = try {
                    val body = Import(part.map { PlayedGame(it.finishedAt, it.sheet) }, device = false)
                    server.call(HttpMethod.Post, "/games/import", apiJson.encodeToString(body))
                    Place.Account
                } catch (e: ApiException) {
                    if (e.code != "invalid_score") throw e
                    Place.Device // it would be refused forever
                }
                games.move(part, place)
            }
        }
    }

    private suspend fun ceremony(name: String, ask: suspend (String) -> String): String {
        val begin = apiJson.decodeFromString<Ceremony>(server.call(HttpMethod.Post, "/auth/passkey/$name/begin"))
        val answer = ask(begin.options.toString())
        return server.call(HttpMethod.Post, "/auth/passkey/$name/finish?session=${begin.session}", answer)
    }

    private fun enter(answer: String) {
        val nothing = games.pending.isEmpty() && history.lobbyGames == 0
        receive(answer)
        update(saved.copy(settled = nothing))
        history.clear() // the list of this device: the one of the account comes next
    }

    /** What changed on the server wins; the rest of the settings stays and is sent by [push]. */
    private fun receive(answer: String) {
        val fresh = apiJson.decodeFromString<Profile>(answer)
        val known = profile
        val changed = if (known == null) fresh.name.isNotEmpty() else fresh.avatar != known.avatar
        // On a new device they are not news, and an admin has them all without winning them.
        val won = if (known == null || fresh.admin) 0 else fresh.diceSets and known.diceSets.inv() and FOUND_IN_APP.inv()
        // The later ones are announced at the end of their game.
        val medals = if (known == null || known.medals != null) saved.medals else fresh.medals.orEmpty().count { it.level > 0 && it.medal != null }
        update(saved.copy(profile = fresh, news = saved.news or won, medals = medals))
        settings.update {
            copy(
                name = if (fresh.name.isNotEmpty() && fresh.name != known?.name) fresh.name else name,
                avatar = if (changed) fresh.avatar else avatar,
                golden = golden || fresh.golden,
                premium = premium || fresh.premium,
                wonDice = wonDice and FOUND_IN_APP or fresh.diceSets,
                logoTaps = if (fresh.dice) logoTaps.coerceAtLeast(DICE_TAPS) else logoTaps,
            )
        }
    }

    /** What belongs to the profile leaves this device with it. */
    private fun forget() {
        val gone = profile
        server.forgetSession()
        games.dropUploaded()
        history.clear()
        update(Saved())
        settings.update {
            copy(
                name = "",
                avatar = 0,
                golden = golden && gone?.golden != true,
                premium = premium && gone?.premium != true,
                wonDice = wonDice and (gone?.diceSets ?: 0).inv(),
                logoTaps = if (gone?.dice == true) 0 else logoTaps,
            )
        }
    }

    /** One at a time, or an older answer could undo a newer change. */
    private val exchanging = Mutex()

    /** Takes the profile that the server answers, unless the person has left in the meantime. */
    private suspend fun exchange(ask: suspend () -> String?) = exchanging.withLock {
        val asked = profile?.email
        val answer = ask()
        if (answer != null && asked != null && asked == profile?.email) receive(answer)
    }

    /** Only with an account, which may have been closed elsewhere. */
    private suspend fun signed(block: suspend () -> Unit) {
        if (profile == null) return
        try {
            block()
        } catch (e: ApiException) {
            if (e.code != "signed_out") throw e
            forget()
        }
    }

    private suspend fun readGames() = quietly { history.refresh() }

    /** For what can also go wrong: the saved data is good enough. */
    private suspend fun quietly(block: suspend () -> Unit) {
        try {
            block()
        } catch (_: ApiException) {
            // it is done again later
        }
    }

    private fun update(next: Saved) {
        saved = next
        store.save(KEY, next)
    }

    @Serializable
    private data class Code(val email: String, val code: String? = null, val language: String)

    @Serializable
    private data class Change(
        val name: String?,
        val avatar: Int,
        val dice: Boolean,
        val golden: Boolean,
        val premium: Boolean,
        val diceSets: Int,
    )

    @Serializable
    private data class Showcase(val medal: String)

    @Serializable
    private data class Ceremony(val session: String, val options: JsonObject)

    @Serializable
    private data class Import(val games: List<PlayedGame>, val device: Boolean)

    private companion object {
        const val KEY = "account"
        const val MAX_IMPORT = 40 // same on the server
    }
}
