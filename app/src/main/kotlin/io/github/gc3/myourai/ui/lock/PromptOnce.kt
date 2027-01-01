package io.github.gc3.myourai.ui.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo

/**
 * Runs [prompt] without a tap, once each time the screen is come to. It waits for the window to be in front, and a
 * cancelled prompt does not come back until the app has been left.
 */
@Composable
fun PromptOnce(prompt: () -> Unit) {
    val focused = LocalWindowInfo.current.isWindowFocused
    var asked by remember(AppLock.visit) { mutableStateOf(false) }
    LaunchedEffect(focused, AppLock.visit) {
        if (focused && !asked) {
            asked = true
            prompt()
        }
    }
}
