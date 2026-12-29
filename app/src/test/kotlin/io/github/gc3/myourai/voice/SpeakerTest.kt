package io.github.gc3.myourai.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeakerTest {
    private fun voice(
        name: String,
        language: String = "en",
        country: String = "IN",
        network: Boolean = false,
        installed: Boolean = true,
        quality: Int = 300,
    ) = VoiceInfo(name, language, country, network, installed, quality)

    @Test
    fun theTypedPronunciationIsSaid() {
        assertEquals("Go-cool", spokenName("Gokul", " Go-cool "))
        assertEquals("Gokul", spokenName("Gokul", " "))
        assertEquals("Myour AI", spokenName("", ""))
    }

    @Test
    fun aVoiceThatNeedsTheNetworkOrADownloadIsNeverPicked() {
        val voices = listOf(voice("net", network = true), voice("missing", installed = false))
        assertNull(pickVoice(voices, "en", "IN"))
    }

    @Test
    fun thePhonesCountryComesBeforeQuality() {
        val voices = listOf(voice("us", country = "US", quality = 500), voice("in"))
        assertEquals("in", pickVoice(voices, "en", "IN")?.name)
    }

    @Test
    fun englishIsTheFallback() {
        val voices = listOf(voice("de", language = "de", country = "DE"), voice("en"))
        assertEquals("en", pickVoice(voices, "ta", "IN")?.name)
    }
}
