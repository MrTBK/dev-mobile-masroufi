package com.masroufi.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class InsightsCalculatorTest {

    @Test
    public void computeDailySafeToSpendMillimes_calculatesCorrectly() {
        assertEquals(30000L, InsightsCalculator.computeDailySafeToSpendMillimes(300000L, 10));
        assertEquals(0L, InsightsCalculator.computeDailySafeToSpendMillimes(-5000L, 10));
        assertEquals(0L, InsightsCalculator.computeDailySafeToSpendMillimes(100000L, 0));
    }

    @Test
    public void formatMonthComparison_handlesIncreaseDecreaseAndFirstMonth() {
        assertEquals("20% less than last month",
                InsightsCalculator.formatMonthComparison(80000L, 100000L));
        assertEquals("50% more than last month",
                InsightsCalculator.formatMonthComparison(150000L, 100000L));
        assertEquals("First spending month",
                InsightsCalculator.formatMonthComparison(25000L, 0L));
    }

    @Test
    public void computeIncomeSharePercent_balancesZeroAndCalculatesRatio() {
        assertEquals(50, InsightsCalculator.computeIncomeSharePercent(0L, 0L));
        assertEquals(75, InsightsCalculator.computeIncomeSharePercent(300000L, 100000L));
        assertEquals(0, InsightsCalculator.computeIncomeSharePercent(0L, 100000L));
    }
}
