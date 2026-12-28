package it.federicoraponi.yatzo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    private lateinit var platform: Platform

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        platform = object : AndroidPlatform(this, BuildConfig.BASE_URL) {
            override val version = BuildConfig.VERSION_NAME
            override val repository = BuildConfig.REPOSITORY

            /** The app theme can differ from the system one. */
            override fun onDarkTheme(dark: Boolean) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
        }
        // After a rotation the link has already been used.
        if (savedInstanceState == null) openInvite(intent)
        setContent { App(platform) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openInvite(intent)
    }

    private fun openInvite(intent: Intent) {
        val link = intent.dataString ?: return
        inviteCode(link)?.let { platform.invite = it }
        groupInvite(link)?.let { platform.groupInvite = it }
    }
}
