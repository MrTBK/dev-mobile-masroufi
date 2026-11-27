package com.masroufi.app.model;

/**
 * Holds the 6 spending numbers shown in the Overview 3x2 grid.
 */
public class SpendingStats {
    public final long todayMillimes;
    public final long yesterdayMillimes;
    public final long thisWeekMillimes;
    public final long lastWeekMillimes;
    public final long thisMonthMillimes;
    public final long lastMonthMillimes;

    public SpendingStats(
            long todayMillimes,
            long yesterdayMillimes,
            long thisWeekMillimes,
            long lastWeekMillimes,
            long thisMonthMillimes,
            long lastMonthMillimes
    ) {
        this.todayMillimes = todayMillimes;
        this.yesterdayMillimes = yesterdayMillimes;
        this.thisWeekMillimes = thisWeekMillimes;
        this.lastWeekMillimes = lastWeekMillimes;
        this.thisMonthMillimes = thisMonthMillimes;
        this.lastMonthMillimes = lastMonthMillimes;
    }
}
