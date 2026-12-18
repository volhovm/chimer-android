package dev.volhovm.chimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/** Rings the bell when an alarm comes. After a reboot, an update or a change of the clock, it sets all alarms again. */
class ChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Scheduler.ACTION_RING) {
            Scheduler.scheduleAll(context)
            return
        }
        val id = intent.getIntExtra(Scheduler.EXTRA_ID, -1)
        val chime = Store(context).chimes.find { it.id == id && it.enabled } ?: return
        BellService.ring(context, chime.strikes)
        // One minute after now: an alarm that comes some milliseconds early must not select the same minute again.
        Scheduler.schedule(context, chime, ZonedDateTime.now().plusMinutes(1))
    }
}
