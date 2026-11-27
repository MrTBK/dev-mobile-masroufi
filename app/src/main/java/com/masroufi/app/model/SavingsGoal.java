package com.masroufi.app.model;

/**
 * Represents one savings goal (like "New Bike" or "Vacation")
 * with a target amount and how much money has been saved toward it so far.
 */
public class SavingsGoal {
    public final long id;
    public final String title;
    public final long targetMillimes;
    public final long savedMillimes;
    public final long createdAt;

    public SavingsGoal(
            long id,
            String title,
            long targetMillimes,
            long savedMillimes,
            long createdAt
    ) {
        this.id = id;
        this.title = title;
        this.targetMillimes = targetMillimes;
        this.savedMillimes = savedMillimes;
        this.createdAt = createdAt;
    }
}
