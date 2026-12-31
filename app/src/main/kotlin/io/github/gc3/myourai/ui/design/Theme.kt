package io.github.gc3.myourai.ui.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Design tokens. Screens take colour and spacing from here only. */
object Spacing {
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
    val key = 64.dp
    val swatch = 48.dp
    val line = 1.dp
    val keypad = 320.dp
}

private val Light = lightColorScheme(
    primary = Color(0xFF3D3A8C),
    background = Color(0xFFFFFBFF),
    surface = Color(0xFFFFFBFF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC3C0FF),
    background = Color(0xFF141218),
    surface = Color(0xFF141218),
)

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        content = content,
    )
}
