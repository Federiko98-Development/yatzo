package it.federicoraponi.yatzo

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Delegates to passkeys.js, which index.html loads before the app. */
class WebPasskeyClient : PasskeyClient {
    override suspend fun create(optionsJson: String): String = await { ok, error -> createPasskey(optionsJson, ok, error) }

    override suspend fun get(optionsJson: String): String = await { ok, error -> getPasskey(optionsJson, ok, error) }

    private suspend fun await(start: (ok: (String) -> Unit, error: (String) -> Unit) -> Unit): String =
        suspendCancellableCoroutine { cont ->
            start({ cont.resume(it) }, { cont.resumeWithException(PasskeyException(it)) })
        }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun createPasskey(options: String, ok: (String) -> Unit, error: (String) -> Unit): Unit =
    js("window.yatzoPasskeys.create(options, ok, error)")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun getPasskey(options: String, ok: (String) -> Unit, error: (String) -> Unit): Unit =
    js("window.yatzoPasskeys.get(options, ok, error)")
