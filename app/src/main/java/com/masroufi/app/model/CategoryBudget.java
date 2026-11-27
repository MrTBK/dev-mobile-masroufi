package com.masroufi.app.model;

/**
 * Holds a spending limit for one category (like "Food") in one month,
 * plus how much has already been spent in that category.
 */
public class CategoryBudget {
    public final long id;
    public final String monthKey;
    public final String category;
    public final long limitMillimes;
    public final long spentMillimes;

    public CategoryBudget(
            long id,
            String monthKey,
            String category,
            long limitMillimes,
            long spentMillimes
    ) {
        this.id = id;
        this.monthKey = monthKey;
        this.category = category;
        this.limitMillimes = limitMillimes;
        this.spentMillimes = spentMillimes;
    }
}
