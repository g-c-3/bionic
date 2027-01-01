package io.github.gc3.myourai.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import io.github.gc3.myourai.agent.Action
import java.time.ZoneId
import java.time.ZoneOffset

/** An app with an icon on the phone. */
data class PhoneApp(val name: String, val id: String)

/** Hands a confirmed action to another app. The only code that does. */
interface PhoneActions {
    fun apps(): List<PhoneApp>
    /** False when no app on the phone could take it. */
    fun alarm(alarm: Action.Alarm): Boolean
    fun event(event: Action.Event): Boolean
    fun open(app: PhoneApp): Boolean
}

class AndroidActions(private val context: Context) : PhoneActions {
    override fun apps(): List<PhoneApp> {
        val manager = context.packageManager
        val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return manager.queryIntentActivities(launchable, 0)
            .map { PhoneApp(it.loadLabel(manager).toString(), it.activityInfo.packageName) }
            .distinctBy { it.id }
    }

    override fun alarm(alarm: Action.Alarm): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, alarm.time.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, alarm.time.minute)
        if (alarm.label.isNotEmpty()) intent.putExtra(AlarmClock.EXTRA_MESSAGE, alarm.label)
        return start(intent)
    }

    override fun event(event: Action.Event): Boolean {
        val time = event.time
        // All-day events are counted in whole days of UTC.
        val begin = if (time == null) {
            event.day.atStartOfDay(ZoneOffset.UTC)
        } else {
            event.day.atTime(time).atZone(ZoneId.systemDefault())
        }
        val end = if (time == null) begin.plusDays(1) else begin.plusMinutes(event.minutes.toLong())
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, event.title)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin.toInstant().toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end.toInstant().toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, time == null)
        return start(intent)
    }

    override fun open(app: PhoneApp): Boolean =
        context.packageManager.getLaunchIntentForPackage(app.id)?.let { start(it) } ?: false

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
