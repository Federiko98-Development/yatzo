package it.federicoraponi.yatzo.net

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

@Serializable
private data class Release(val tag_name: String)

/** The latest version published on GitHub, or null when it cannot be known. */
suspend fun latestVersion(repository: String): String? = try {
    HttpClient().use { http ->
        val response = http.get("https://api.github.com/repos/$repository/releases/latest")
        if (response.status.isSuccess()) {
            apiJson.decodeFromString<Release>(response.bodyAsText()).tag_name.removePrefix("v")
        } else {
            null
        }
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) { // the web engines throw different types
    null
}

/** True when version [latest] comes after [current]. Both are like 1.2.3. */
fun isNewer(latest: String, current: String): Boolean {
    val (new, old) = listOf(latest, current).map { version -> version.split(".").map { it.toIntOrNull() ?: 0 } }
    return (0..<maxOf(new.size, old.size))
        .map { new.getOrElse(it) { 0 }.compareTo(old.getOrElse(it) { 0 }) }
        .firstOrNull { it != 0 } == 1
}
