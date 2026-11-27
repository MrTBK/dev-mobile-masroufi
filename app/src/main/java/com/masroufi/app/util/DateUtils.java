package com.masroufi.app.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Helper for calendar days, weeks, and months so our spending stats
 * and monthly budgets always match the real calendar.
 */
public final class DateUtils {

    private DateUtils() {
    }

    public static String getCurrentMonthKey() {
        return getMonthKey(Calendar.getInstance());
    }

    public static String getMonthKey(Calendar cal) {
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH) + 1;
        return String.format(Locale.US, "%04d-%02d", year, month);
    }

    public static String shiftMonthKey(String monthKey, int deltaMonths) {
        Calendar cal = parseMonthKey(monthKey);
        cal.add(Calendar.MONTH, deltaMonths);
        return getMonthKey(cal);
    }

    public static String formatMonthLabel(String monthKey) {
        Calendar cal = parseMonthKey(monthKey);
        return new SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.getTime());
    }

    public static String formatTransactionDate(long timestampMs) {
        return new SimpleDateFormat("MMM d • HH:mm", Locale.US).format(new Date(timestampMs));
    }

    public static String formatShortDay(long timestampMs, long nowMs) {
        long[] today = getTodayRangeMs(nowMs);
        if (timestampMs >= today[0] && timestampMs < today[1]) {
            return "Today";
        }
        long[] yesterday = getYesterdayRangeMs(nowMs);
        if (timestampMs >= yesterday[0] && timestampMs < yesterday[1]) {
            return "Yesterday";
        }
        return new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(timestampMs));
    }

    public static long daysAgoTimestamp(long nowMs, int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return cal.getTimeInMillis();
    }

    /**
     * Counts how many days are left in the current month including today (at least 1).
     */
    public static int getDaysRemainingInMonth(long nowMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        int today = cal.get(Calendar.DAY_OF_MONTH);
        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        return Math.max(1, maxDay - today + 1);
    }

    public static long[] getMonthRangeMs(String monthKey) {
        Calendar start = parseMonthKey(monthKey);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.MONTH, 1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    public static long[] getTodayRangeMs(long nowMs) {
        Calendar start = startOfDay(nowMs);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_YEAR, 1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    public static long[] getYesterdayRangeMs(long nowMs) {
        Calendar end = startOfDay(nowMs);
        Calendar start = (Calendar) end.clone();
        start.add(Calendar.DAY_OF_YEAR, -1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    public static long[] getThisWeekRangeMs(long nowMs) {
        Calendar start = startOfWeekMonday(nowMs);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.WEEK_OF_YEAR, 1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    public static long[] getLastWeekRangeMs(long nowMs) {
        Calendar end = startOfWeekMonday(nowMs);
        Calendar start = (Calendar) end.clone();
        start.add(Calendar.WEEK_OF_YEAR, -1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    public static long[] getThisMonthRangeMs(long nowMs) {
        Calendar start = startOfMonth(nowMs);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.MONTH, 1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    public static long[] getLastMonthRangeMs(long nowMs) {
        Calendar end = startOfMonth(nowMs);
        Calendar start = (Calendar) end.clone();
        start.add(Calendar.MONTH, -1);
        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    private static Calendar parseMonthKey(String monthKey) {
        String[] parts = monthKey.split("-");
        int year = Integer.parseInt(parts[0]);
        int month = Integer.parseInt(parts[1]) - 1;
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, month);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        clearTime(cal);
        return cal;
    }

    private static Calendar startOfDay(long timeMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(timeMs);
        clearTime(cal);
        return cal;
    }

    private static Calendar startOfWeekMonday(long timeMs) {
        Calendar cal = startOfDay(timeMs);
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int daysFromMonday = (dayOfWeek + 7 - Calendar.MONDAY) % 7;
        cal.add(Calendar.DAY_OF_YEAR, -daysFromMonday);
        return cal;
    }

    private static Calendar startOfMonth(long timeMs) {
        Calendar cal = startOfDay(timeMs);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        return cal;
    }

    private static void clearTime(Calendar cal) {
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
    }
}
