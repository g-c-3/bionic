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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import io.github.gc3.myourai.ui.chat.ChatScreen
import io.github.gc3.myourai.ui.chat.ChatSession
import io.github.gc3.myourai.ui.chat.ChatSettings
import io.github.gc3.myourai.ui.design.AppTheme
import io.github.gc3.myourai.ui.design.Spacing
import io.github.gc3.myourai.ui.design.ThemeChoice
import io.github.gc3.myourai.ui.design.ThemePicker
import io.github.gc3.myourai.ui.design.ThemeStore
import io.github.gc3.myourai.ui.keys.KeysSection
import io.github.gc3.myourai.ui.lock.AppLock
import io.github.gc3.myourai.ui.lock.LockScreen
import io.github.gc3.myourai.ui.memory.MemorySection
import io.github.gc3.myourai.update.UpdateSection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) ChatSession.startedAnew(this)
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

    /** Leaving the app locks it; turning the phone does not. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.lock()
    }
}

@Composable
private fun App(version: String, theme: ThemeChoice, chooseTheme: (ThemeChoice) -> Unit) {
    var settings by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = settings) { settings = false }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            if (settings) {
                SettingsScreen(version, theme, chooseTheme) { settings = false }
            } else {
                ChatScreen { settings = true }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    version: String,
    theme: ThemeChoice,
    chooseTheme: (ThemeChoice) -> Unit,
    onBack: () -> Unit,
) {
    Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.chat_back)) }
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(stringResource(R.string.setup_note), textAlign = TextAlign.Center)
            ThemePicker(theme, chooseTheme)
            KeysSection()
            MemorySection()
            ChatSettings()
            UpdateSection()
            Text(
                stringResource(R.string.version, version),
                style = MaterialTheme.typography.bodySmall,
            )
    }
}
