package com.masroufi.app.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Helper for Tunisian Dinar (TND) money math.
 * 1 TND = 1,000 millimes. Storing whole millimes avoids decimal rounding bugs!
 */
public final class CurrencyUtils {

    public static final String CURRENCY_CODE = "TND";
    public static final String MASKED_AMOUNT = "•••••• TND";

    private CurrencyUtils() {
    }

    /**
     * Converts a typed TND number like "12.5" or "1,250.000" into millimes (12500 or 1250000).
     * Returns -1 if the text is empty, not a valid number, or negative.
     */
    public static long parseTndToMillimes(String rawInput) {
        if (rawInput == null) {
            return -1L;
        }
        String trimmed = rawInput.trim().replace(" ", "");
        if (trimmed.isEmpty()) {
            return -1L;
        }

        String normalized;
        if (trimmed.contains(".")) {
            normalized = trimmed.replace(",", "");
        } else if (trimmed.contains(",")) {
            int commaCount = trimmed.length() - trimmed.replace(",", "").length();
            int afterComma = trimmed.length() - trimmed.lastIndexOf(',') - 1;
            if (commaCount == 1 && afterComma <= 3) {
                normalized = trimmed.replace(',', '.');
            } else {
                normalized = trimmed.replace(",", "");
            }
        } else {
            normalized = trimmed;
        }

        try {
            BigDecimal tnd = new BigDecimal(normalized);
            if (tnd.compareTo(BigDecimal.ZERO) < 0) {
                return -1L;
            }
            BigDecimal millimes = tnd.multiply(BigDecimal.valueOf(1000L))
                    .setScale(0, RoundingMode.HALF_UP);
            return millimes.longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            return -1L;
        }
    }

    /**
     * Formats millimes into "1,250.000 TND" (or "− 12.500 TND" if negative).
     */
    public static String formatTnd(long millimes) {
        boolean negative = millimes < 0;
        long absMillimes = Math.abs(millimes);
        BigDecimal tnd = BigDecimal.valueOf(absMillimes)
                .divide(BigDecimal.valueOf(1000L), 3, RoundingMode.UNNECESSARY);

        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');
        DecimalFormat formatter = new DecimalFormat("#,##0.000", symbols);

        String formatted = formatter.format(tnd) + " " + CURRENCY_CODE;
        return negative ? "− " + formatted : formatted;
    }

    /**
     * Formats spent amount on Screen 1 as "− 0.000 TND" or "− 15.250 TND".
     */
    public static String formatSpentNegative(long spentMillimes) {
        return "− " + formatTnd(Math.abs(spentMillimes));
    }

    /**
     * Formats millimes into a plain editable string like "1250.000" for input fields.
     */
    public static String formatForInput(long millimes) {
        BigDecimal tnd = BigDecimal.valueOf(Math.max(0L, millimes))
                .divide(BigDecimal.valueOf(1000L), 3, RoundingMode.UNNECESSARY);
        return tnd.toPlainString();
    }

    /**
     * Returns either the formatted amount or masked bullets when the Eye button hides balances.
     */
    public static String formatMaybeHidden(long millimes, boolean hidden) {
        return hidden ? MASKED_AMOUNT : formatTnd(millimes);
    }
}
