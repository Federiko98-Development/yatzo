@file:OptIn(ExperimentalWasmJsInterop::class)

package it.federicoraponi.yatzo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

// Storage throws when the browser blocks it: the game still works, unsaved.
private fun readLocal(key: String): String? =
    js("{ try { return window.localStorage.getItem(key); } catch (e) { return null; } }")

private fun writeLocal(key: String, value: String) {
    js("{ try { window.localStorage.setItem(key, value); } catch (e) { console.warn(e); } }")
}

private fun pushHistory() {
    js("window.history.pushState(null, '')")
}

private fun popHistory() {
    js("window.history.back()")
}

private fun onHistoryPop(callback: () -> Unit) {
    js("window.addEventListener('popstate', function () { callback(); })")
}

class WebLocalStore : LocalStore {
    override fun read(key: String): String? = readLocal(key)
    override fun write(key: String, value: String) = writeLocal(key, value)
}

/** One page listener for the whole session; [current] is the screen that wants the back button. */
private object BrowserBack {
    var current: (() -> Unit)? = null

    init {
        onHistoryPop {
            val handler = current
            current = null
            handler?.invoke()
        }
    }
}

@Composable
actual fun BackHandler(onBack: () -> Unit) {
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(Unit) {
        val handler = { latest() }
        BrowserBack.current = handler
        pushHistory()
        onDispose {
            // Left with a button inside the app: drop the history entry too.
            if (BrowserBack.current === handler) {
                BrowserBack.current = null
                popHistory()
            }
        }
    }
}
