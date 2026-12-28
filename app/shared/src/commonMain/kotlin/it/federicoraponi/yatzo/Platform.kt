package it.federicoraponi.yatzo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

/** Small texts kept on the device. */
interface LocalStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

/** What the app needs from the device it runs on. */
abstract class Platform(val baseUrl: String, val passkeys: PasskeyClient, val store: LocalStore) {
    /** Like [store], for what must not be read even with the phone in hand. The browser keeps its own secrets. */
    open val secrets: LocalStore get() = store

    /** Version in use, such as 1.2.3. */
    abstract val version: String

    /** GitHub repository with the newer releases, or null where the app is always up to date. */
    open val repository: String? = null

    /** False until the person lets the app install updates, which happens once. */
    open val canInstall: Boolean get() = true

    /** Opens the system setting for [canInstall] and returns it when the person comes back. */
    open suspend fun allowInstall(): Boolean = canInstall

    /** Downloads a version of [repository], telling the progress from 0 to 1, and asks the system to install it. */
    open suspend fun install(version: String, onProgress: (Float) -> Unit) {}

    /** Lobby code of the link that opened the app, until the app uses it. */
    var invite: String? by mutableStateOf(null)

    /** The same for the link of a group. */
    var groupInvite: String? by mutableStateOf(null)

    /** True when [scanCode] can read a QR code. */
    abstract val canScan: Boolean

    /** Text of a QR code, or null when the user gives up. */
    abstract suspend fun scanCode(): String?

    /** Opens the share menu, or copies the text where there is none. */
    abstract fun share(text: String)

    /** Opens the share menu for a PNG picture, or downloads it where there is none. */
    abstract fun shareImage(png: ByteArray, name: String)

    /** Matches the system bars to the theme in use. */
    open fun onDarkTheme(dark: Boolean) {}
}

expect fun ImageBitmap.toPng(): ByteArray

/** A date such as "25 dic 2026" in the time zone of the device. */
expect fun formatDate(millis: Long, language: String): String

/** Handles the system back gesture, or the browser's back button. */
@Composable
expect fun BackHandler(onBack: () -> Unit)

private val inviteLink = Regex("/j/([A-Za-z0-9]{6})/?$")

private val groupLink = Regex("/g/([A-Za-z0-9]{10,})/?$")

/** The invite in a link such as https://host/g/ABCDEFGHJKLM, or null. */
fun groupInvite(link: String): String? = groupLink.find(link)?.groupValues?.get(1)

/** The lobby code in a link such as https://host/j/ABC234, or null. */
fun inviteCode(link: String): String? = inviteLink.find(link)?.groupValues?.get(1)?.uppercase()
