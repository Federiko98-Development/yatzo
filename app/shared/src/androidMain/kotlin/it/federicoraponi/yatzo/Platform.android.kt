package it.federicoraponi.yatzo

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class AndroidLocalStore(context: Context) : LocalStore {
    private val preferences = context.getSharedPreferences("yatzo", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) = preferences.edit { putString(key, value) }
}

/** Values encrypted with a key that never leaves the secure hardware of the phone. */
class KeystoreStore(context: Context) : LocalStore {
    private val preferences = context.getSharedPreferences("secrets", Context.MODE_PRIVATE)

    private val key: SecretKey by lazy {
        val keys = KeyStore.getInstance(PROVIDER).apply { load(null) }
        keys.getKey(ALIAS, null) as? SecretKey ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            init(
                KeyGenParameterSpec.Builder(ALIAS, purposes)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    /** Null also when the key is gone: one signs in again. */
    override fun read(key: String): String? {
        val data = preferences.getString(key, null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(Cipher.DECRYPT_MODE, this.key, GCMParameterSpec(128, data, 0, IV_SIZE))
            cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE).decodeToString()
        }.getOrNull()
    }

    override fun write(key: String, value: String) = preferences.edit {
        if (value.isEmpty()) {
            remove(key)
            return@edit
        }
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, this@KeystoreStore.key) }
        val data = cipher.iv + cipher.doFinal(value.encodeToByteArray())
        putString(key, Base64.encodeToString(data, Base64.NO_WRAP))
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "yatzo"
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}

/** Pictures drawn by the graphics card must be copied before they can be read. */
actual fun ImageBitmap.toPng(): ByteArray = ByteArrayOutputStream().use { out ->
    asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false).compress(Bitmap.CompressFormat.PNG, 100, out)
    out.toByteArray()
}

actual fun formatDate(millis: Long, language: String): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag(language)).format(Date(millis))

abstract class AndroidPlatform(private val activity: Activity, baseUrl: String) :
    Platform(baseUrl, AndroidPasskeyClient(activity), AndroidLocalStore(activity.applicationContext)) {
    override val secrets: LocalStore = KeystoreStore(activity.applicationContext)
    override val canScan = true

    // Google's scanner: it needs no camera permission.
    override suspend fun scanCode(): String? = suspendCancellableCoroutine { cont ->
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(activity, options).startScan()
            .addOnSuccessListener { cont.resume(it.rawValue) }
            .addOnCanceledListener { cont.resume(null) }
            .addOnFailureListener { cont.resume(null) }
    }

    override val canInstall get() = activity.packageManager.canRequestPackageInstalls()

    override suspend fun allowInstall(): Boolean {
        activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${activity.packageName}".toUri()))
        withTimeoutOrNull(5_000) { while (activity.hasWindowFocus()) delay(100) } // the setting opens
        while (!activity.hasWindowFocus()) delay(200)
        return canInstall
    }

    /** The system asks the person to confirm, and refuses an app signed with another key. */
    override suspend fun install(version: String, onProgress: (Float) -> Unit) {
        val apk = withContext(Dispatchers.IO) {
            val folder = File(activity.cacheDir, "updates").apply { mkdirs() }
            val file = folder.resolve("yatzo-$version.apk")
            if (!isUpdate(file)) { // otherwise it is here from the last attempt
                folder.listFiles()?.forEach(File::delete)
                val part = folder.resolve("part")
                download("https://github.com/$repository/releases/download/v$version/yatzo.apk", part, onProgress)
                check(part.renameTo(file) && isUpdate(file)) { "not an update of this app" }
            }
            file
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.share", apk)
        activity.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    private fun isUpdate(file: File): Boolean {
        val packages = activity.packageManager
        val found = packages.getPackageArchiveInfo(file.path, 0) ?: return false
        val installed = packages.getPackageInfo(activity.packageName, 0)
        return found.packageName == installed.packageName &&
            PackageInfoCompat.getLongVersionCode(found) > PackageInfoCompat.getLongVersionCode(installed)
    }

    private suspend fun download(url: String, file: File, onProgress: (Float) -> Unit) = coroutineScope {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            val size = connection.contentLengthLong
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (size > 0) onProgress(done.toFloat() / size)
                    }
                    check(size <= 0 || done == size) { "incomplete download" }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    override fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        activity.startActivity(Intent.createChooser(send, null))
    }

    /** Other apps can read only this file, and only when it is shared with them. */
    override fun shareImage(png: ByteArray, name: String) {
        val file = File(activity.cacheDir, "shared").apply { mkdirs() }.resolve(name)
        file.writeBytes(png)
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri) // the preview of the share menu reads it too
        activity.startActivity(Intent.createChooser(send, null))
    }
}

@Composable
actual fun BackHandler(onBack: () -> Unit) = androidx.activity.compose.BackHandler(onBack = onBack)
