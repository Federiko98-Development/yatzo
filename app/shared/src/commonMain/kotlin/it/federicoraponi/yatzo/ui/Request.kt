package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.PasskeyException
import it.federicoraponi.yatzo.net.ApiException

/** Runs one request at a time and keeps the last error code. */
internal class Request {
    var running by mutableStateOf(false)
        private set
    var error: String? by mutableStateOf(null)

    suspend fun run(block: suspend () -> Unit) {
        if (running) return
        running = true
        error = null
        try {
            block()
        } catch (e: ApiException) {
            error = e.code
        } catch (_: PasskeyException) {
            error = "passkey_failed"
        } finally {
            running = false
        }
    }
}

@Composable
internal fun ErrorText(code: String?) {
    if (code != null) {
        Text(LocalStrings.current.error(code), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
    }
}
