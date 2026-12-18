package dev.volhovm.chimer

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/** The bell rings [strikes] times at [time] on each day in [days]. */
data class Chime(
    val id: Int,
    val time: LocalTime,
    val days: Set<DayOfWeek>,
    val strikes: Int,
    val enabled: Boolean,
) {
    /**
     * The first ring strictly after [now], or null if the chime never rings. A time that a daylight saving change skips
     * moves forward by the length of the gap. A time that occurs twice rings at its first occurrence only.
     */
    fun nextAfter(now: ZonedDateTime): ZonedDateTime? {
        if (!enabled || days.isEmpty()) return null
        // 8 days: if only today is selected and its time has passed, the next ring is one week later.
        return (0L..7L).asSequence()
            .map { now.toLocalDate().plusDays(it) }
            .filter { it.dayOfWeek in days }
            .map { ZonedDateTime.of(it, time, now.zone) }
            .firstOrNull { it.isAfter(now) }
    }

    companion object {
        /** One line for each chime: "id hour minute days strikes enabled". The days are a bit mask, Monday is bit 0. */
        fun encode(chimes: List<Chime>): String = chimes.joinToString("\n") { c ->
            val mask = c.days.sumOf { 1 shl (it.value - 1) }
            "${c.id} ${c.time.hour} ${c.time.minute} $mask ${c.strikes} ${c.enabled}"
        }

        fun decode(text: String): List<Chime> = text.lines().filter { it.isNotBlank() }.map { line ->
            val f = line.split(' ')
            val mask = f[3].toInt()
            Chime(
                id = f[0].toInt(),
                time = LocalTime.of(f[1].toInt(), f[2].toInt()),
                days = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet(),
                strikes = f[4].toInt(),
                enabled = f[5].toBooleanStrict(),
            )
        }
    }
}
