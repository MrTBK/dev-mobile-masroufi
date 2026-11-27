package com.masroufi.app.util;

/**
 * Pure math helper for budget rollover and progress bars.
 */
public final class BudgetCalculator {

    private BudgetCalculator() {
    }

    /**
     * If last month had a budget and spent less than its limit,
     * the leftover money can roll over into this month! Never negative.
     */
    public static long computeRolloverMillimes(long previousLimitMillimes, long previousSpentMillimes) {
        if (previousLimitMillimes <= 0) {
            return 0L;
        }
        return Math.max(0L, previousLimitMillimes - Math.max(0L, previousSpentMillimes));
    }

    /**
     * Returns progress from 0 to 100 (capped at 100 for the progress bar width).
     */
    public static int computeProgressPercent(long spentMillimes, long limitMillimes) {
        if (limitMillimes <= 0 || spentMillimes <= 0) {
            return 0;
        }
        long raw = (spentMillimes * 100L) / limitMillimes;
        return (int) Math.min(100L, raw);
    }

    /**
     * Returns uncapped percentage for display text (for example 115% when over budget).
     */
    public static int computeDisplayPercent(long spentMillimes, long limitMillimes) {
        if (limitMillimes <= 0 || spentMillimes <= 0) {
            return 0;
        }
        return (int) Math.round((spentMillimes * 100.0) / limitMillimes);
    }
}
