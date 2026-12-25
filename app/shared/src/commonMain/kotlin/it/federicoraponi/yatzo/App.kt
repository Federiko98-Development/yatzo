package it.federicoraponi.yatzo

import androidx.compose.runtime.Composable
import it.federicoraponi.yatzo.designsystem.YatzoTheme

@Composable
fun App(baseUrl: String, passkeys: PasskeyClient) {
    YatzoTheme { SpikeScreen(baseUrl, passkeys) }
}
