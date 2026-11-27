package com.masroufi.app.util;

import com.masroufi.app.model.SpendingStats;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.model.Wallet;

import java.util.List;

/**
 * Builds a clean, readable text report of Masroufi balances and recent transactions
 * so the user can share or save a quick snapshot.
 */
public final class SummaryFormatter {

    private SummaryFormatter() {
    }

    public static String buildShareReport(
            long totalBalanceMillimes,
            SpendingStats stats,
            List<Wallet> wallets,
            List<Transaction> transactions
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Masroufi Finance Summary\n");
        sb.append("========================\n");
        sb.append("Total Balance: ").append(CurrencyUtils.formatTnd(totalBalanceMillimes)).append("\n");
        sb.append("Spent Today: ").append(CurrencyUtils.formatTnd(stats.todayMillimes)).append("\n");
        sb.append("Spent This Month: ").append(CurrencyUtils.formatTnd(stats.thisMonthMillimes)).append("\n\n");

        sb.append("Wallets (").append(wallets.size()).append("):\n");
        for (Wallet w : wallets) {
            sb.append("• ").append(w.name).append(": ")
                    .append(CurrencyUtils.formatTnd(w.balanceMillimes)).append("\n");
        }

        sb.append("\nTransactions (").append(transactions.size()).append("):\n");
        if (transactions.isEmpty()) {
            sb.append("• No transactions recorded yet.\n");
        } else {
            int limit = Math.min(20, transactions.size());
            for (int i = 0; i < limit; i++) {
                Transaction tx = transactions.get(i);
                String sign = tx.isIncome() ? "+" : "-";
                sb.append("• ").append(tx.category);
                if (tx.note != null && !tx.note.isEmpty()) {
                    sb.append(" (").append(tx.note).append(")");
                }
                sb.append(": ").append(sign).append(CurrencyUtils.formatTnd(tx.amountMillimes))
                        .append(" [").append(tx.walletName).append("]\n");
            }
            if (transactions.size() > limit) {
                sb.append("...and ").append(transactions.size() - limit).append(" more.\n");
            }
        }
        return sb.toString();
    }
}
