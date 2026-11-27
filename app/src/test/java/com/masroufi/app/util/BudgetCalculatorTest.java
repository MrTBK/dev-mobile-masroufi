package com.masroufi.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BudgetCalculatorTest {

    @Test
    public void computeRolloverMillimes_returnsUnusedOrZero() {
        assertEquals(30000L, BudgetCalculator.computeRolloverMillimes(100000L, 70000L));
        assertEquals(0L, BudgetCalculator.computeRolloverMillimes(100000L, 125000L));
        assertEquals(0L, BudgetCalculator.computeRolloverMillimes(0L, 50000L));
    }

    @Test
    public void computeProgressPercent_capsBarAt100ButDisplayUncapped() {
        assertEquals(75, BudgetCalculator.computeProgressPercent(75000L, 100000L));
        assertEquals(100, BudgetCalculator.computeProgressPercent(150000L, 100000L));
        assertEquals(150, BudgetCalculator.computeDisplayPercent(150000L, 100000L));
        assertEquals(0, BudgetCalculator.computeProgressPercent(50000L, 0L));
    }
}
