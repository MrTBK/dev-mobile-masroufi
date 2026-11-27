package com.masroufi.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;

public class DateUtilsTest {

    @Test
    public void shiftMonthKey_crossesYearBoundaries() {
        assertEquals("2025-12", DateUtils.shiftMonthKey("2026-01", -1));
        assertEquals("2027-01", DateUtils.shiftMonthKey("2026-12", 1));
    }

    @Test
    public void periodRanges_todayAndYesterdayAreAdjacent24h() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.NOVEMBER, 27, 15, 30, 0);
        long now = cal.getTimeInMillis();

        long[] today = DateUtils.getTodayRangeMs(now);
        long[] yesterday = DateUtils.getYesterdayRangeMs(now);
        assertEquals(today[0], yesterday[1]);
        assertTrue(now >= today[0] && now < today[1]);
        assertEquals("Today", DateUtils.formatShortDay(now, now));
        assertEquals("Yesterday", DateUtils.formatShortDay(DateUtils.daysAgoTimestamp(now, 1), now));
        assertEquals(4, DateUtils.getDaysRemainingInMonth(now)); // Nov 27..30 = 4 days
    }
}
