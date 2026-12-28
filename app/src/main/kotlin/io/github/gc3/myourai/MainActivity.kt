package io.github.gc3.myourai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.gc3.myourai.ui.chat.ChatScreen
import io.github.gc3.myourai.ui.design.AppTheme
import io.github.gc3.myourai.ui.design.Spacing
import io.github.gc3.myourai.ui.keys.KeysSection
import io.github.gc3.myourai.update.UpdateSection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val info = packageManager.getPackageInfo(packageName, 0)
        val version = versionLabel(info.versionName, info.longVersionCode)
        setContent {
            AppTheme { App(version) }
        }
    }
}

@Composable
private fun App(version: String) {
    var settings by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = settings) { settings = false }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            if (settings) SettingsScreen(version) { settings = false } else ChatScreen { settings = true }
        }
    }
}

@Composable
private fun SettingsScreen(version: String, onBack: () -> Unit) {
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
            KeysSection()
            UpdateSection()
            Text(
                stringResource(R.string.version, version),
                style = MaterialTheme.typography.bodySmall,
            )
    }
}
