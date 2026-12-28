@file:OptIn(ExperimentalWasmJsInterop::class)

package it.federicoraponi.yatzo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlin.io.encoding.Base64
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

// Storage throws when the browser blocks it: the game still works, unsaved.
private fun readLocal(key: String): String? =
    js("{ try { return window.localStorage.getItem(key); } catch (e) { return null; } }")

private fun writeLocal(key: String, value: String) {
    js("{ try { window.localStorage.setItem(key, value); } catch (e) { console.warn(e); } }")
}

private fun pushHistory() {
    js("window.history.pushState(null, '')")
}

private fun popHistory(steps: Int) {
    js("window.history.go(-steps)")
}

private fun afterThisFrame(callback: () -> Unit) {
    js("window.setTimeout(function () { callback(); }, 0)")
}

private fun onHistoryPop(callback: () -> Unit) {
    js("window.addEventListener('popstate', function () { callback(); })")
}

class WebLocalStore : LocalStore {
    override fun read(key: String): String? = readLocal(key)
    override fun write(key: String, value: String) = writeLocal(key, value)
}

private fun pageOrigin(): String = js("window.location.origin")

private fun pageVersion(): String = js("document.querySelector('meta[name=version]').content")

private fun pagePath(): String = js("window.location.pathname")

private fun clearPath() {
    js("window.history.replaceState(null, '', '/')")
}

private fun shareText(text: String) {
    js("{ if (navigator.share) navigator.share({ url: text }).catch(function () {}); else navigator.clipboard.writeText(text); }")
}

private fun shareFile(base64: String, name: String) {
    js("""{
        const bytes = Uint8Array.from(atob(base64), function (c) { return c.charCodeAt(0); });
        const file = new File([bytes], name, { type: 'image/png' });
        if (navigator.canShare && navigator.canShare({ files: [file] })) {
            navigator.share({ files: [file] }).catch(function () {});
        } else {
            const link = document.createElement('a');
            link.href = URL.createObjectURL(file);
            link.download = name;
            link.click();
            setTimeout(function () { URL.revokeObjectURL(link.href); }, 10000);
        }
    }""")
}

actual fun ImageBitmap.toPng(): ByteArray =
    Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

private fun localDate(millis: Double, language: String): String =
    js("new Date(millis).toLocaleDateString(language, { day: 'numeric', month: 'short', year: 'numeric' })")

actual fun formatDate(millis: Long, language: String): String = localDate(millis.toDouble(), language)

class WebPlatform : Platform(pageOrigin(), WebPasskeyClient(), WebLocalStore()) {
    init {
        invite = inviteCode(pagePath())
        groupInvite = groupInvite(pagePath())
        clearPath()
    }

    override val version = pageVersion()

    override val canScan = false

    override suspend fun scanCode(): String? = null

    override fun share(text: String) = shareText(text)

    override fun shareImage(png: ByteArray, name: String) = shareFile(Base64.encode(png), name)
}

/** One page listener for the whole session. The last handler is the screen on top: it gets the back button. */
private object BrowserBack {
    private val handlers = mutableListOf<() -> Unit>()

    /** Jumps back made by the app itself, not by the user. */
    private var ownJumps = 0

    /** Entries to drop: a sheet and its page can close together, and need a single jump. */
    private var toDrop = 0

    init {
        onHistoryPop {
            if (ownJumps > 0) ownJumps-- else handlers.removeLastOrNull()?.invoke()
        }
    }

    fun add(handler: () -> Unit) {
        handlers += handler
        pushHistory()
    }

    fun remove(handler: () -> Unit) {
        // Still there when the screen was left with a button inside the app: drop the history entry too.
        if (handlers.remove(handler)) {
            if (toDrop++ == 0) afterThisFrame {
                ownJumps++
                popHistory(toDrop)
                toDrop = 0
            }
        }
    }
}

@Composable
actual fun BackHandler(onBack: () -> Unit) {
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(Unit) {
        val handler = { latest() }
        BrowserBack.add(handler)
        onDispose { BrowserBack.remove(handler) }
    }
}
