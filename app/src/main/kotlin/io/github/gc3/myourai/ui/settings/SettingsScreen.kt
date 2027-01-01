package io.github.gc3.myourai.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.gc3.myourai.R
import io.github.gc3.myourai.security.LockAfter
import io.github.gc3.myourai.ui.chat.ChatSettings
import io.github.gc3.myourai.ui.chat.Licences
import io.github.gc3.myourai.ui.design.Spacing
import io.github.gc3.myourai.ui.design.ThemeChoice
import io.github.gc3.myourai.ui.design.ThemePicker
import io.github.gc3.myourai.ui.keys.KeysSection
import io.github.gc3.myourai.ui.lock.Guarded
import io.github.gc3.myourai.ui.lock.LockPrefs
import io.github.gc3.myourai.ui.lock.ThreeDialog
import io.github.gc3.myourai.ui.lock.ThreeStore
import io.github.gc3.myourai.ui.memory.MemorySection
import io.github.gc3.myourai.update.UpdateSection

private enum class Page(val title: Int, val holds: Int) {
    ASSISTANT(R.string.page_assistant, R.string.page_assistant_holds),
    KEYS(R.string.page_keys, R.string.page_keys_holds),
    MEMORY(R.string.page_memory, R.string.page_memory_holds),
    ACTIVITY(R.string.page_activity, R.string.page_activity_holds),
    CHATS(R.string.page_chats, R.string.page_chats_holds),
    SECURITY(R.string.page_security, R.string.page_security_holds),
    LOOK(R.string.page_look, R.string.page_look_holds),
    ABOUT(R.string.page_about, R.string.page_about_holds),
}

/** A list of categories, each opening its own page. */
@Composable
fun SettingsScreen(version: String, theme: ThemeChoice, chooseTheme: (ThemeChoice) -> Unit, keys: Boolean, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(if (keys) Page.KEYS else null) }
    BackHandler(enabled = page != null) { page = null }
    val open = page

    // Each page starts at its own top.
    key(open) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            TextButton(onClick = { if (open == null) onBack() else page = null }) {
                Text(stringResource(if (open == null) R.string.chat_back else R.string.settings_back))
            }
            Text(
                stringResource(open?.title ?: R.string.chat_settings),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            when (open) {
                null -> Page.entries.forEach { entry ->
                    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { page = entry }.padding(vertical = Spacing.small)) {
                        Text(stringResource(entry.title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(entry.holds), style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider()
                }
                Page.ASSISTANT -> KeysSection(assistant = true)
                Page.KEYS -> KeysSection(assistant = false)
                Page.MEMORY -> Guarded { MemorySection() }
                Page.ACTIVITY -> Guarded { ActivitySection() }
                Page.CHATS -> ChatSettings()
                Page.SECURITY -> {
                    LockChoice()
                    ThreeChoice()
                }
                Page.LOOK -> ThemePicker(theme, chooseTheme)
                Page.ABOUT -> {
                    Text(stringResource(R.string.version, version))
                    UpdateSection()
                    Licences()
                }
            }
        }
    }
}

@Composable
private fun ThreeChoice() {
    val context = LocalContext.current.applicationContext
    var asking by rememberSaveable { mutableStateOf(false) }
    // Unreadable counts as made: replacing it goes through the same checks.
    val made = runCatching { ThreeStore(context).load() != null }.getOrDefault(true)
    Text(stringResource(R.string.three_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.three_about))
    TextButton(onClick = { asking = true }) {
        Text(stringResource(if (made) R.string.three_change else R.string.three_set_up))
    }
    if (asking) ThreeDialog(change = true) { asking = false }
}

@Composable
private fun LockChoice() {
    val context = LocalContext.current.applicationContext
    val prefs = remember { LockPrefs(context) }
    var chosen by remember { mutableStateOf(prefs.after) }
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        Text(stringResource(R.string.lock_after_title), style = MaterialTheme.typography.titleMedium)
        LockAfter.entries.forEach { choice ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = choice == chosen, role = Role.RadioButton) {
                        chosen = choice
                        prefs.after = choice
                    }
                    .padding(vertical = Spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = choice == chosen, onClick = null)
                Text(
                    stringResource(
                        when (choice) {
                            LockAfter.AT_ONCE -> R.string.lock_after_once
                            LockAfter.ONE_MINUTE -> R.string.lock_after_1
                            LockAfter.FIVE_MINUTES -> R.string.lock_after_5
                            LockAfter.FIFTEEN_MINUTES -> R.string.lock_after_15
                            LockAfter.SCREEN_OFF -> R.string.lock_after_screen
                        },
                    ),
                )
            }
        }
        Text(stringResource(R.string.lock_after_note), style = MaterialTheme.typography.bodySmall)
    }
}
