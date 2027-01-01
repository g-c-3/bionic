package io.github.gc3.myourai

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.gc3.myourai.ui.chat.ChatScreen
import io.github.gc3.myourai.ui.chat.ChatSession
import io.github.gc3.myourai.ui.design.AppTheme
import io.github.gc3.myourai.ui.design.ThemeChoice
import io.github.gc3.myourai.ui.design.ThemeStore
import io.github.gc3.myourai.ui.keys.DailyCheck
import io.github.gc3.myourai.ui.lock.AppLock
import io.github.gc3.myourai.ui.lock.LockPrefs
import io.github.gc3.myourai.ui.lock.LockScreen
import io.github.gc3.myourai.ui.lock.ThreeState
import io.github.gc3.myourai.ui.settings.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) ChatSession.startedAnew(this)
        AppLock.watchScreen(this)
        // No picture of the chat in the list of recent apps (Android 13 and later).
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        val info = packageManager.getPackageInfo(packageName, 0)
        val version = versionLabel(info.versionName, info.longVersionCode)
        val store = ThemeStore(this)
        setContent {
            var theme by remember { mutableStateOf(store.load()) }
            val dark = theme.isDark(isSystemInDarkTheme())
            // The clock and battery icons must contrast with the chosen colours, not the phone's.
            DisposableEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose {}
            }
            AppTheme(dark) {
                val background = MaterialTheme.colorScheme.background.toArgb()
                DisposableEffect(background) {
                    window.setBackgroundDrawable(ColorDrawable(background))
                    onDispose {}
                }
                // The app stays composed under the lock, so a reply on its way is not lost; it is not drawn or read out.
                val hidden = if (AppLock.locked) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier
                Box(hidden) {
                    App(version, theme) {
                        theme = it
                        store.save(it)
                    }
                }
                if (AppLock.locked) LockScreen()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLock.returned(LockPrefs(this).after)
        DailyCheck.run(this)
    }

    /** Leaving the app locks it, at once or after the chosen time; turning the phone does not. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            AppLock.left(LockPrefs(this).after)
            ThreeState.close()
        }
    }
}

@Composable
private fun App(version: String, theme: ThemeChoice, chooseTheme: (ThemeChoice) -> Unit) {
    var settings by rememberSaveable { mutableStateOf(false) }
    var toKeys by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = settings) { settings = false }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            if (settings) {
                SettingsScreen(version, theme, chooseTheme, toKeys) { settings = false }
            } else {
                ChatScreen(onKeys = {
                    toKeys = true
                    settings = true
                }) {
                    toKeys = false
                    settings = true
                }
            }
        }
    }
}
