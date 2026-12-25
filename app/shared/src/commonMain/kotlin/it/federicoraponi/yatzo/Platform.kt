package it.federicoraponi.yatzo

import androidx.compose.runtime.Composable

/** Small texts kept on the device. */
interface LocalStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

/** Handles the system back gesture, or the browser's back button. */
@Composable
expect fun BackHandler(onBack: () -> Unit)
