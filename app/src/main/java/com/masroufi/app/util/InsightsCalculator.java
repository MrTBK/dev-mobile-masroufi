package com.masroufi.app.util;

/**
 * Pure math helpers for smart financial insights:
 * 1. Daily Safe-to-Spend (how much you can spend per day without breaking your budget).
 * 2. Month-over-Month spending trend (% higher or lower than last month).
 * 3. Income vs Expense ratio for the Dashboard comparison bar.
 */
public final class InsightsCalculator {

    private InsightsCalculator() {
    }

    /**
     * Divides positive remaining budget by days left in the month.
     * Returns 0 if over budget or no budget is set.
     */
    public static long computeDailySafeToSpendMillimes(long remainingMillimes, int daysLeft) {
        if (remainingMillimes <= 0 || daysLeft <= 0) {
            return 0L;
        }
        return remainingMillimes / daysLeft;
    }

    /**
     * Compares this month's spending to last month's spending.
     * Returns a short friendly message like "12% less than last month".
     */
    public static String formatMonthComparison(long thisMonthMillimes, long lastMonthMillimes) {
        if (lastMonthMillimes <= 0 && thisMonthMillimes <= 0) {
            return "No spending recorded yet";
        }
        if (lastMonthMillimes <= 0) {
            return "First spending month";
        }
        long diff = thisMonthMillimes - lastMonthMillimes;
        if (diff == 0) {
            return "Same as last month";
        }
        int pct = (int) Math.round((Math.abs(diff) * 100.0) / lastMonthMillimes);
        return diff < 0
                ? pct + "% less than last month"
                : pct + "% more than last month";
    }

    /**
     * Computes Income share (0..100) for a dual Income vs Expense comparison bar.
     */
    public static int computeIncomeSharePercent(long incomeMillimes, long expenseMillimes) {
        long safeInc = Math.max(0L, incomeMillimes);
        long safeExp = Math.max(0L, expenseMillimes);
        long total = safeInc + safeExp;
        if (total <= 0) {
            return 50;
        }
        return (int) Math.round((safeInc * 100.0) / total);
    }
}
