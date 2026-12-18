package dev.volhovm.chimer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/** The chimes, in the shared preferences. */
class Store(context: Context) {
    private val sp = context.getSharedPreferences("chimes", Context.MODE_PRIVATE)

    var chimes: List<Chime>
        get() = Chime.decode(sp.getString(KEY, "").orEmpty())
        set(value) = sp.edit().putString(KEY, Chime.encode(value)).apply()

    private companion object {
        const val KEY = "chimes"
    }
}

/** One exact alarm for each chime. Each alarm sets the next alarm of its chime when it rings. */
object Scheduler {
    const val ACTION_RING = "dev.volhovm.chimer.RING"
    const val EXTRA_ID = "id"

    fun schedule(context: Context, chime: Chime, now: ZonedDateTime = ZonedDateTime.now()) {
        val next = chime.nextAfter(now)
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (next == null) {
            alarms.cancel(alarm(context, chime.id))
        } else {
            // Exact and allowed in Doze: a chime that comes some minutes late is useless.
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), alarm(context, chime.id))
        }
    }

    fun cancel(context: Context, id: Int) = context.getSystemService(AlarmManager::class.java).cancel(alarm(context, id))

    fun scheduleAll(context: Context) = Store(context).chimes.forEach { schedule(context, it) }

    private fun alarm(context: Context, id: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        id,
        Intent(context, ChimeReceiver::class.java).setAction(ACTION_RING).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
