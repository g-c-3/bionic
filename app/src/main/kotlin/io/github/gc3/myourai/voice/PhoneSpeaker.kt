package io.github.gc3.myourai.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** The phone's speech engine, limited to voices that need no network. */
class PhoneSpeaker(context: Context) : Speaker {
    private val context = context.applicationContext
    private var engine: TextToSpeech? = null
    private var ready = false
    private var waiting: Pair<String, () -> Unit>? = null

    override fun say(text: String, failed: () -> Unit) {
        waiting = text to failed
        if (engine == null) {
            engine = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ready = true
                    speak()
                } else {
                    val report = waiting?.second
                    close()
                    report?.invoke()
                }
            }
        } else if (ready) {
            speak()
        }
    }

    private fun speak() {
        val (text, failed) = waiting ?: return
        val tts = engine ?: return
        waiting = null
        // Some engines throw instead of returning an error.
        val spoken = runCatching {
            val voices = tts.voices.orEmpty()
            val locale = Locale.getDefault()
            val chosen = pickVoice(
                voices.map {
                    VoiceInfo(
                        it.name,
                        it.locale.language,
                        it.locale.country,
                        it.isNetworkConnectionRequired,
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty(),
                        it.quality,
                    )
                },
                locale.language,
                locale.country,
            )
            val voice = voices.firstOrNull { it.name == chosen?.name }
            voice != null &&
                tts.setVoice(voice) == TextToSpeech.SUCCESS &&
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "name") == TextToSpeech.SUCCESS
        }.getOrDefault(false)
        if (!spoken) failed()
    }

    override fun close() {
        engine?.shutdown()
        engine = null
        ready = false
        waiting = null
    }
}
