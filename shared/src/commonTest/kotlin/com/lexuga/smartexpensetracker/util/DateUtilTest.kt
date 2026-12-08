package com.lexuga.smartexpensetracker.util

import com.lexuga.smartexpensetracker.domain.util.parseIsoDate
import com.lexuga.smartexpensetracker.domain.util.startOfDayMillis
import com.lexuga.smartexpensetracker.domain.util.startOfNextDayMillis
import com.lexuga.smartexpensetracker.domain.util.toLocalDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateUtilsTest {

    // Mexico City has been fixed at UTC-6 since DST was abolished in 2022.
    private val tz = TimeZone.of("America/Mexico_City")
    private val dec7 = LocalDate(2026, 12, 7)

    @Test
    fun parsesIsoDates() {
        assertEquals(dec7, parseIsoDate("2026-12-07"))
        assertEquals(dec7, parseIsoDate("  2026-12-07 "))
    }

    @Test
    fun rejectsAnythingThatIsNotAnIsoDate() {
        assertNull(parseIsoDate(null))
        assertNull(parseIsoDate(""))
        assertNull(parseIsoDate("yesterday"))
        assertNull(parseIsoDate("2026-13-40"))
        assertNull(parseIsoDate("12/07/2026"))
    }

    @Test
    fun startOfDayIsLocalMidnight() {
        // 2026-12-07 00:00 at UTC-6 == 2026-12-07 06:00 UTC
        assertEquals(1_796_623_200_000L, dec7.startOfDayMillis(tz))
    }

    @Test
    fun endExclusiveBoundIsExactlyOneDayLater() {
        assertEquals(24L * 60 * 60 * 1000, dec7.startOfNextDayMillis(tz) - dec7.startOfDayMillis(tz))
    }

    @Test
    fun lastMillisecondOfTheDayStillBelongsToThatDay() {
        val lastMilli = dec7.startOfNextDayMillis(tz) - 1
        assertEquals(dec7, lastMilli.toLocalDate(tz))
        assertEquals(LocalDate(2026, 12, 8), (lastMilli + 1).toLocalDate(tz))
    }
}
