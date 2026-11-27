package com.masroufi.app.model;

/**
 * Holds everything needed to show the Monthly Budget card for one month:
 * the base limit, rollover bonus from last month, and total spent so far.
 */
public class MonthlyBudgetSummary {
    public final String monthKey;
    public final long baseLimitMillimes;
    public final boolean rolloverEnabled;
    public final long rolloverAddedMillimes;
    public final long spentMillimes;

    public MonthlyBudgetSummary(
            String monthKey,
            long baseLimitMillimes,
            boolean rolloverEnabled,
            long rolloverAddedMillimes,
            long spentMillimes
    ) {
        this.monthKey = monthKey;
        this.baseLimitMillimes = baseLimitMillimes;
        this.rolloverEnabled = rolloverEnabled;
        this.rolloverAddedMillimes = rolloverAddedMillimes;
        this.spentMillimes = spentMillimes;
    }

    public long getEffectiveLimitMillimes() {
        if (baseLimitMillimes <= 0) {
            return 0L;
        }
        return baseLimitMillimes + (rolloverEnabled ? rolloverAddedMillimes : 0L);
    }

    public long getRemainingMillimes() {
        return getEffectiveLimitMillimes() - spentMillimes;
    }
}
