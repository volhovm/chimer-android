package dev.volhovm.chimer

import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChimeTest {
    private val london = ZoneId.of("Europe/London")
    private fun at(text: String): ZonedDateTime = ZonedDateTime.of(LocalDateTime.parse(text), london)
    private fun chime(time: String, days: Set<DayOfWeek> = DayOfWeek.entries.toSet(), enabled: Boolean = true) =
        Chime(id = 1, time = LocalTime.parse(time), days = days, strikes = 1, enabled = enabled)

    // 2026-12-18 is a Friday.

    @Test
    fun ringsLaterTodayWhenTheTimeIsStillAhead() {
        assertEquals(at("2026-12-18T22:00"), chime("22:00").nextAfter(at("2026-12-18T16:00")))
    }

    @Test
    fun ringsTomorrowWhenTheTimeHasPassedToday() {
        assertEquals(at("2026-12-19T09:00"), chime("09:00").nextAfter(at("2026-12-18T16:00")))
    }

    @Test
    fun ringsStrictlyAfterNowSoThatItDoesNotRingTwiceInOneMinute() {
        assertEquals(at("2026-12-19T09:00"), chime("09:00").nextAfter(at("2026-12-18T09:00")))
    }

    @Test
    fun skipsTheDaysThatAreNotSelected() {
        assertEquals(at("2026-12-21T09:00"), chime("09:00", setOf(MONDAY)).nextAfter(at("2026-12-18T08:00")))
    }

    @Test
    fun ringsOneWeekLaterWhenOnlyTodayIsSelectedAndTheTimeHasPassed() {
        assertEquals(at("2026-12-25T09:00"), chime("09:00", setOf(FRIDAY)).nextAfter(at("2026-12-18T10:00")))
    }

    @Test
    fun neverRingsWhenDisabledOrWithoutDays() {
        assertNull(chime("09:00", enabled = false).nextAfter(at("2026-12-18T08:00")))
        assertNull(chime("09:00", days = emptySet()).nextAfter(at("2026-12-18T08:00")))
    }

    @Test
    fun aTimeInTheDaylightSavingGapMovesForward() {
        // On 2027-03-28 the clocks in London go from 01:00 to 02:00.
        assertEquals(at("2027-03-28T02:30"), chime("01:30").nextAfter(at("2027-03-28T00:00")))
    }

    @Test
    fun aRepeatedTimeAtTheEndOfDaylightSavingRingsOnce() {
        // On 2026-10-25 the clocks in London go from 02:00 back to 01:00, so 01:30 occurs twice.
        val firstRing = ZonedDateTime.ofLocal(LocalDateTime.parse("2026-10-25T01:30"), london, null)
        assertEquals(at("2026-10-26T01:30"), chime("01:30").nextAfter(firstRing.plusMinutes(1)))
    }

    @Test
    fun encodedChimesDecodeToTheSameChimes() {
        val chimes = listOf(
            Chime(id = 3, time = LocalTime.of(22, 5), days = setOf(MONDAY, FRIDAY), strikes = 3, enabled = false),
            Chime(id = 7, time = LocalTime.of(0, 0), days = emptySet(), strikes = 1, enabled = true),
        )
        assertEquals(chimes, Chime.decode(Chime.encode(chimes)))
    }

    @Test
    fun emptyTextDecodesToNoChimes() {
        assertEquals(emptyList<Chime>(), Chime.decode(""))
    }
}
