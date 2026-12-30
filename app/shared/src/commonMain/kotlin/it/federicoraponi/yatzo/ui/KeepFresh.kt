package it.federicoraponi.yatzo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.federicoraponi.yatzo.net.ApiException
import it.federicoraponi.yatzo.net.Freshness
import it.federicoraponi.yatzo.net.Topic
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

val LocalFreshness = staticCompositionLocalOf { Freshness() }

private val RETRY = 10.seconds

/**
 * Runs [refresh] at once, when the [topics] or the [keys] change, and when the app comes back
 * to the foreground. [every] is for what others change without telling this device.
 * Without network it tries again. [onError] gets null when it goes well.
 */
@Composable
internal fun KeepFresh(
    vararg keys: Any?,
    topics: Set<Topic> = emptySet(),
    every: Duration? = null,
    freshness: Freshness = LocalFreshness.current,
    onError: (String?) -> Unit = {},
    refresh: suspend () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current
    val versions = topics.map(freshness::version)
    val read by rememberUpdatedState(refresh)
    val tell by rememberUpdatedState(onError)
    val pause by rememberUpdatedState(every)
    LaunchedEffect(lifecycle, versions, *keys) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val error = try {
                    read()
                    null
                } catch (e: ApiException) {
                    e.code
                }
                tell(error)
                val again = if (error == "network" || error == "server_error") minOf(RETRY, pause ?: RETRY) else pause
                delay(again ?: break)
            }
        }
    }
}
