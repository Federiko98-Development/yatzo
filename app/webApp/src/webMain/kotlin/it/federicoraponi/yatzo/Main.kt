package it.federicoraponi.yatzo

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "app") {
        App(baseUrl = pageOrigin(), passkeys = WebPasskeyClient(), store = WebLocalStore())
    }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun pageOrigin(): String = js("window.location.origin")
