package io.github.gc3.myourai

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionTest {
    @Test
    fun showsNameAndCode() = assertEquals("0.1.2 (12)", versionLabel("0.1.2", 12))

    @Test
    fun handlesMissingName() = assertEquals("? (1)", versionLabel(null, 1))
}
