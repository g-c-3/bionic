package io.github.gc3.myourai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
            AppTheme { StartScreen(version) }
        }
    }
}

@Composable
private fun StartScreen(version: String) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
}
