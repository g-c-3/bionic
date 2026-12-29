package io.github.gc3.myourai.voice

import io.github.gc3.myourai.agent.assistantName
import io.github.gc3.myourai.agent.cleanName

/** Reads text aloud. Nothing else imports the phone's speech engine. */
interface Speaker {
    /** [failed] is called on the main thread when nothing could be said. */
    fun say(text: String, failed: () -> Unit)

    fun close()
}

/** What is read aloud for the assistant's name. */
fun spokenName(assistant: String, pronunciation: String): String =
    cleanName(pronunciation).ifEmpty { assistantName(assistant) }

data class VoiceInfo(
    val name: String,
    val language: String,
    val country: String,
    val needsNetwork: Boolean,
    val installed: Boolean,
    val quality: Int,
)

/**
 * The best voice that works without a network, so the text stays on the phone:
 * the phone's language and country first, then the language, then English.
 */
fun pickVoice(voices: List<VoiceInfo>, language: String, country: String): VoiceInfo? {
    val offline = voices.filter { !it.needsNetwork && it.installed }.sortedByDescending { it.quality }
    return offline.firstOrNull { it.language == language && it.country == country }
        ?: offline.firstOrNull { it.language == language }
        ?: offline.firstOrNull { it.language == "en" }
}
