package com.t4kash.app.ui

import java.util.Date
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityDatesTest {
    private val managua = TimeZone.getTimeZone("America/Managua")
    private val madrid = TimeZone.getTimeZone("Europe/Madrid")

    // Jueves 24 de diciembre de 2026, 10:00 en Nicaragua.
    private val now: Date = checkNotNull(apiInstant("2026-12-24T10:00:00"))

    @Test
    fun messageTime_showsOnlyTheHour() {
        assertEquals("15:04", messageTime("2026-12-24T15:04:59.123", managua))
        assertEquals("15:04", messageTime("2026-12-24T15:04", managua))
        assertEquals("", messageTime("ayer por la tarde", managua))
        assertEquals("", messageTime(null, managua))
    }

    @Test
    fun messageTime_usesTheZoneOfThePhone() {
        assertEquals("22:04", messageTime("2026-12-24T15:04:00", madrid))
    }

    @Test
    fun dayLabel_namesTodayYesterdayAndOlderDays() {
        assertEquals("Hoy", messageDayLabel("2026-12-24T00:01:00", now, managua))
        assertEquals("Ayer", messageDayLabel("2026-12-23T23:59:00", now, managua))
        assertEquals("Lunes 21 de diciembre", messageDayLabel("2026-12-21T08:00:00", now, managua))
        assertEquals("30 de diciembre de 2025", messageDayLabel("2025-12-30T08:00:00", now, managua))
        assertEquals("Fecha desconocida", messageDayLabel(null, now, managua))
    }

    @Test
    fun days_changeAtMidnightOfThePhone() {
        // 18:00 y 16:30 del 23 en Nicaragua son el 24 y el 23 en Madrid.
        assertTrue(isSameLocalDay("2026-12-23T16:30:00", "2026-12-23T18:00:00", managua))
        assertFalse(isSameLocalDay("2026-12-23T16:30:00", "2026-12-23T18:00:00", madrid))
        assertFalse(isSameLocalDay("2026-12-23T16:30:00", null, managua))
    }

    @Test
    fun activityStamp_isShort() {
        assertEquals("09:30", activityStamp("2026-12-24T09:30:00", now, managua))
        assertEquals("Ayer", activityStamp("2026-12-23T09:30:00", now, managua))
        assertEquals("05/12", activityStamp("2026-12-05T09:30:00", now, managua))
        assertEquals("05/12/2025", activityStamp("2025-12-05T09:30:00", now, managua))
        assertEquals("", activityStamp("", now, managua))
    }

    @Test
    fun relativeTime_countsBackFromNow() {
        assertEquals("Ahora", relativeTime("2026-12-24T10:00:30", now, managua))
        assertEquals("Hace 5 min", relativeTime("2026-12-24T09:55:00", now, managua))
        assertEquals("Hace 11 h", relativeTime("2026-12-23T23:00:00", now, managua))
        assertEquals("Ayer", relativeTime("2026-12-23T09:00:00", now, managua))
    }

    @Test
    fun monthAndYear_dropsTheDay() {
        assertEquals("Julio de 2026", monthAndYear("2026-07-03T09:00:00", managua))
        assertEquals("Sin dato", monthAndYear("?", managua))
    }

    @Test
    fun apiInstant_rejectsWhatIsNotADate() {
        assertNull(apiInstant("2026-15-99T18:30:00"))
        assertNull(apiInstant("2026-12-24"))
    }
}
