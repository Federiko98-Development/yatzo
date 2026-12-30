package it.federicoraponi.yatzo.net

import androidx.compose.runtime.mutableStateMapOf
import io.ktor.http.HttpMethod

/** What the app reads from the server and keeps on screen. */
enum class Topic {
    /** The person's own account: streak, medals, prizes. */
    Profile,

    /** The finished games, with the best score and the statistics. */
    Games,

    /** The groups, with their rankings and the games being opened. */
    Groups,
}

/** Knows which data is out of date. Whoever shows a topic reads it again when its [version] changes. */
class Freshness {
    private val versions = mutableStateMapOf<Topic, Int>()

    fun version(topic: Topic) = versions[topic] ?: 0

    fun changed(topics: Collection<Topic>) {
        for (topic in topics) versions[topic] = version(topic) + 1
    }
}

/** What is out of date after a request that went well. The answer to "/me" is already the new profile. */
internal fun touched(verb: HttpMethod, path: String): Set<Topic> = when {
    verb == HttpMethod.Get -> emptySet()
    path == "/games/import" -> Topic.entries.toSet()
    path == "/me" || path.startsWith("/groups") || path.startsWith("/lobbies") -> setOf(Topic.Groups)
    path.startsWith("/auth/passkey/register/finish") -> setOf(Topic.Profile)
    else -> emptySet()
}
