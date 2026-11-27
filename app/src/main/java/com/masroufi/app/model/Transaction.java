package com.masroufi.app.model;

/**
 * Represents one money move: spending money (EXPENSE), getting money (INCOME),
 * or moving money between two wallets (TRANSFER_OUT / TRANSFER_IN).
 */
public class Transaction {
    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_INCOME = "INCOME";
    public static final String TYPE_TRANSFER_OUT = "TRANSFER_OUT";
    public static final String TYPE_TRANSFER_IN = "TRANSFER_IN";

    public final long id;
    public final long walletId;
    public final String walletName;
    public final String type;
    public final long amountMillimes;
    public final String category;
    public final String note;
    public final long timestampMs;

    public Transaction(
            long id,
            long walletId,
            String walletName,
            String type,
            long amountMillimes,
            String category,
            String note,
            long timestampMs
    ) {
        this.id = id;
        this.walletId = walletId;
        this.walletName = walletName;
        this.type = type;
        this.amountMillimes = amountMillimes;
        this.category = category;
        this.note = note;
        this.timestampMs = timestampMs;
    }

    public boolean isExpense() {
        return TYPE_EXPENSE.equals(type);
    }

    public boolean isIncome() {
        return TYPE_INCOME.equals(type);
    }

    public boolean isTransfer() {
        return TYPE_TRANSFER_IN.equals(type) || TYPE_TRANSFER_OUT.equals(type);
    }
}
