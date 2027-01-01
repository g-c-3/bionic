package io.github.gc3.myourai.agent

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionsTest {
    /** A Friday. */
    private val now = LocalDateTime.of(2027, 1, 1, 10, 0)

    private fun ok(tool: String, arguments: String) = (checkCall(tool, arguments, now) as Checked.Ok).action

    private fun refused(tool: String, arguments: String) =
        assertTrue(arguments, checkCall(tool, arguments, now) is Checked.Refused)

    private fun dayOf(day: String) = (ok("add_event", """{"title":"x","day":"$day"}""") as Action.Event).day

    @Test
    fun readsAnAlarm() =
        assertEquals(Action.Alarm(LocalTime.of(7, 5), "Gym"), ok("set_alarm", """{"time":"7:05","label":"Gym"}"""))

    @Test
    fun worksOutDays() {
        assertEquals(LocalDate.of(2027, 1, 1), dayOf("today"))
        assertEquals(LocalDate.of(2027, 1, 2), dayOf("Tomorrow"))
        assertEquals(LocalDate.of(2027, 1, 4), dayOf("monday"))
        assertEquals(LocalDate.of(2027, 1, 8), dayOf("friday"))
        assertEquals(LocalDate.of(2027, 1, 4), dayOf("in 3 days"))
        assertEquals(LocalDate.of(2027, 3, 9), dayOf("2027-03-09"))
    }

    @Test
    fun readsATimedEvent() = assertEquals(
        Action.Event("Dentist", LocalDate.of(2027, 1, 2), LocalTime.of(17, 0), 30),
        ok("add_event", """{"title":"Dentist","day":"tomorrow","time":"17:00","minutes":30}"""),
    )

    @Test
    fun refusesBadCalls() {
        refused("send_money", "{}")
        refused("set_alarm", "7 am")
        refused("set_alarm", """{"time":"24:00"}""")
        refused("set_alarm", """{"time":7}""")
        refused("set_alarm", """{"time":"07:00","skip_ui":true}""")
        refused("open_app", """{"name":"  "}""")
        refused("add_event", """{"title":"x","day":"2026-12-31"}""")
        refused("add_event", """{"title":"x","day":"today","time":"09:00"}""")
        refused("add_event", """{"title":"x","day":"2027-02-30"}""")
        refused("add_event", """{"title":"x","day":"next week"}""")
        refused("add_event", """{"title":"x","day":"today","minutes":1.5}""")
    }

    @Test
    fun matchesAppNames() {
        val installed = listOf("Maps", "Google Maps Go", "WhatsApp")
        assertEquals(listOf("Maps"), matchingApps("maps", installed))
        assertEquals(listOf("WhatsApp"), matchingApps("whats app", installed))
        assertEquals(emptyList<String>(), matchingApps("?", installed))
    }
}
