package it.federicoraponi.yatzo

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.core.content.edit

class AndroidLocalStore(context: Context) : LocalStore {
    private val preferences = context.getSharedPreferences("yatzo", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) = preferences.edit { putString(key, value) }
}

@Composable
actual fun BackHandler(onBack: () -> Unit) = androidx.activity.compose.BackHandler(onBack = onBack)
