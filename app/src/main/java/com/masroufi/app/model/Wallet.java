package com.masroufi.app.model;

/**
 * Represents one money pocket (wallet), like "Cash" or "Bank Card".
 * We store money in millimes (1 TND = 1000 millimes) so decimals never get messy!
 */
public class Wallet {
    public final long id;
    public final String name;
    public final long balanceMillimes;
    public final int colorIndex;
    public final long createdAt;

    public Wallet(long id, String name, long balanceMillimes, int colorIndex, long createdAt) {
        this.id = id;
        this.name = name;
        this.balanceMillimes = balanceMillimes;
        this.colorIndex = colorIndex;
        this.createdAt = createdAt;
    }
}
