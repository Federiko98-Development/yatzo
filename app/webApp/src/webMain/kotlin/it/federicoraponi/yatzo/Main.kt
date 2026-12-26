package it.federicoraponi.yatzo

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val platform = WebPlatform()
    ComposeViewport(
        viewportContainerId = "app",
        // Without it the page would go under the notch and the bars of the iPhone.
        configure = { enableBrowserWindowInsets = true },
    ) { App(platform) }
}
