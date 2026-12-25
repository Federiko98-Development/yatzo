package it.federicoraponi.yatzo

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val platform = WebPlatform()
    ComposeViewport(viewportContainerId = "app") { App(platform) }
}
