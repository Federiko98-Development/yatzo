package it.federicoraponi.yatzo

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.core.content.edit
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.KeyStore
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume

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

    override fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        activity.startActivity(Intent.createChooser(send, null))
    }
}

@Composable
actual fun BackHandler(onBack: () -> Unit) = androidx.activity.compose.BackHandler(onBack = onBack)
