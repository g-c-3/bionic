package io.github.gc3.myourai.security

/** How a provider key is shown on screen. Short keys show nothing of themselves. */
fun maskKey(key: String): String = if (key.length < 12) "••••" else "••••" + key.takeLast(4)
