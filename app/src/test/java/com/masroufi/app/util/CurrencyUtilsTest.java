package com.masroufi.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CurrencyUtilsTest {

    @Test
    public void parseTndToMillimes_handlesValidFormats() {
        assertEquals(0L, CurrencyUtils.parseTndToMillimes("0"));
        assertEquals(12500L, CurrencyUtils.parseTndToMillimes("12.5"));
        assertEquals(1250000L, CurrencyUtils.parseTndToMillimes("1,250.000"));
        assertEquals(5250L, CurrencyUtils.parseTndToMillimes("5,25"));
    }

    @Test
    public void parseTndToMillimes_rejectsInvalidOrNegative() {
        assertEquals(-1L, CurrencyUtils.parseTndToMillimes(""));
        assertEquals(-1L, CurrencyUtils.parseTndToMillimes("-10"));
        assertEquals(-1L, CurrencyUtils.parseTndToMillimes("abc"));
    }

    @Test
    public void formatTnd_formatsThreeDecimalsAndNegativeSign() {
        assertEquals("0.000 TND", CurrencyUtils.formatTnd(0L));
        assertEquals("1,250.000 TND", CurrencyUtils.formatTnd(1250000L));
        assertEquals("− 4.750 TND", CurrencyUtils.formatTnd(-4750L));
        assertEquals(CurrencyUtils.MASKED_AMOUNT, CurrencyUtils.formatMaybeHidden(1250000L, true));
    }
}
