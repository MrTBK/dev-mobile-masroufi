package com.masroufi.app.util;

import static org.junit.Assert.assertTrue;

import com.masroufi.app.model.SpendingStats;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.model.Wallet;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SummaryFormatterTest {

    @Test
    public void buildShareReport_includesBalanceWalletsAndTransactions() {
        SpendingStats stats = new SpendingStats(25500L, 0L, 25500L, 0L, 25500L, 0L);
        Wallet cash = new Wallet(1L, "Cash", 1224500L, 0, 1000L);
        Transaction tx = new Transaction(1L, 1L, "Cash", Transaction.TYPE_EXPENSE,
                25500L, "Food", "Lunch", 2000L);

        String report = SummaryFormatter.buildShareReport(
                1224500L,
                stats,
                Collections.singletonList(cash),
                Arrays.asList(tx)
        );

        assertTrue(report.contains("1,224.500 TND"));
        assertTrue(report.contains("Cash: 1,224.500 TND"));
        assertTrue(report.contains("Food (Lunch): -25.500 TND"));
    }
}
