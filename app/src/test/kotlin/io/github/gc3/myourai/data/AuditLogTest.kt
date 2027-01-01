package io.github.gc3.myourai.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditLogTest {
    @Test
    fun comesBackAsSaved() {
        val log = AuditLog()
            .add(LogEntry(1_798_808_700_000, "Alarm at 07:00\n\"Gym\"", Outcome.SENT))
            .add(LogEntry(1_798_808_800_000, "Open Maps", Outcome.CANCELLED))
        assertEquals(log, AuditLog.decode(log.encode()))
    }

    @Test
    fun keepsOnlyTheNewest() {
        var log = AuditLog()
        for (i in 1..MAX_LOG + 5) log = log.add(LogEntry(i.toLong(), "x", Outcome.SENT))
        assertEquals(MAX_LOG, log.entries.size)
        assertEquals(6L, log.entries.first().at)
    }

    @Test
    fun refusesDamagedText() {
        for (text in listOf("{}", "[1]", """[{"at":1,"what":"x","outcome":"maybe"}]""")) {
            assertTrue(text, runCatching { AuditLog.decode(text) }.isFailure)
        }
    }
}
