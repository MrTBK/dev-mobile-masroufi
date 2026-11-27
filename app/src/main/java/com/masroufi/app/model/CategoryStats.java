package com.masroufi.app.model;

/**
 * Holds spending totals for one category in the Dashboard tab.
 */
public class CategoryStats {
    public final String category;
    public final long spentMillimes;
    public final int percent;

    public CategoryStats(String category, long spentMillimes, int percent) {
        this.category = category;
        this.spentMillimes = spentMillimes;
        this.percent = percent;
    }
}
