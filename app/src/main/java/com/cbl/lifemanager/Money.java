package com.cbl.lifemanager;

import android.content.Context;

import java.util.Locale;

/** The khata currency symbol, picked in Settings, plus the one way amounts are written. */
public final class Money {
    static final String[] SYMBOLS = {"Rs", "$", "₹", "£", "€", "AED", "RM", "TRY"};
    /** Same order as SYMBOLS, because "$" alone does not say which dollar. */
    static final String[] LABELS = {
            "Rs   Pakistani rupee",
            "$   US dollar",
            "₹   Indian rupee",
            "£   Pound sterling",
            "€   Euro",
            "AED   UAE dirham",
            "RM   Malaysian ringgit",
            "TRY   Turkish lira"};

    private static final String PREFS = "cbl_store";

    private Money() {
    }

    static String symbol(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("currency", SYMBOLS[0]);
    }

    static void setSymbol(Context context, String symbol) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("currency", symbol).apply();
    }

    static int indexOf(String symbol) {
        for (int i = 0; i < SYMBOLS.length; i++) {
            if (SYMBOLS[i].equals(symbol)) {
                return i;
            }
        }
        return 0;
    }

    /** Grouping is always English so a balance reads the same on every phone. */
    static String format(Context context, long value) {
        return symbol(context) + " " + String.format(Locale.ENGLISH, "%,d", value);
    }

    /** A narrow column cannot hold a seven-figure balance, so it gets rounded there. */
    static String compact(Context context, long value) {
        if (value >= 1000000) {
            return symbol(context) + " " + trim(value / 1000000f) + "M";
        }
        if (value >= 100000) {
            return symbol(context) + " " + trim(value / 1000f) + "k";
        }
        return format(context, value);
    }

    private static String trim(float value) {
        String text = String.format(Locale.ENGLISH, value >= 10f ? "%.0f" : "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
