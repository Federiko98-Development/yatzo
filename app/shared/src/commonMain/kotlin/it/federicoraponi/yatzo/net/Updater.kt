package it.federicoraponi.yatzo.net

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.federicoraponi.yatzo.Platform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Looks for a newer version and installs it. It lives in the [scope] of the app, so changing screen stops nothing. */
class Updater(private val platform: Platform, private val scope: CoroutineScope) {
    var checking by mutableStateOf(false)
        private set

    /** The latest version, or null when it is not known. */
    var latest by mutableStateOf<String?>(null)
        private set

    /** From 0 to 1 during a download, otherwise null. */
    var progress by mutableStateOf<Float?>(null)
        private set
    var failed by mutableStateOf(false)
        private set

    /** The version to install, or null when there is nothing to do. */
    val newer get() = latest?.takeIf { isNewer(it, platform.version) }

    fun check() {
        val repository = platform.repository
        if (repository == null || checking) return
        checking = true
        scope.launch {
            latest = latestVersion(repository) ?: latest
            checking = false
        }
    }

    /** The system must first be asked to let the app install updates. */
    var asking by mutableStateOf(false)
        private set

    /** The answer to [asking]. */
    fun answer(yes: Boolean) {
        asking = false
        if (yes) scope.launch { if (platform.allowInstall()) install() }
    }

    fun install() {
        val version = newer
        if (version == null || progress != null) return
        if (!platform.canInstall) {
            asking = true
            return
        }
        progress = 0f
        failed = false
        scope.launch {
            try {
                platform.install(version) { progress = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                progress = null
            }
        }
    }
}
