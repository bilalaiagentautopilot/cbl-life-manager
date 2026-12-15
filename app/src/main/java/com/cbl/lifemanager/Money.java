package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/**
 * Currency configuration and intelligent number formatting.
 * Supports multi-currency codes & symbols (PKR, USD, EUR, etc.)
 * and configurable placement (Suffix "15,000 Rs" vs Prefix "Rs 15,000").
 */
public final class Money {
    static final String[] SYMBOLS = {
            "Rs", "PKR", "$", "USD", "₹", "INR", "£", "GBP", "€", "EUR",
            "AED", "SAR", "RM", "TRY", "CAD", "AUD"
    };

    static final String[] LABELS = {
            "Rs   Pakistani rupee (Symbol)",
            "PKR   Pakistani rupee (ISO)",
            "$   US dollar (Symbol)",
            "USD   US dollar (ISO)",
            "₹   Indian rupee (Symbol)",
            "INR   Indian rupee (ISO)",
            "£   Pound sterling (Symbol)",
            "GBP   British pound (ISO)",
            "€   Euro (Symbol)",
            "EUR   Euro (ISO)",
            "AED   UAE dirham",
            "SAR   Saudi riyal",
            "RM   Malaysian ringgit",
            "TRY   Turkish lira",
            "CAD   Canadian dollar",
            "AUD   Australian dollar"
    };

    public static final String POSITION_SUFFIX = "suffix";
    public static final String POSITION_PREFIX = "prefix";

    private static final String PREFS = "cbl_store";
    private static final String KEY_CURRENCY = "currency";
    private static final String KEY_POSITION = "currency_position";

    private Money() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String symbol(Context context) {
        return prefs(context).getString(KEY_CURRENCY, SYMBOLS[0]);
    }

    public static void setSymbol(Context context, String symbol) {
        prefs(context).edit().putString(KEY_CURRENCY, symbol).apply();
    }

    public static boolean isSuffix(Context context) {
        return POSITION_SUFFIX.equals(prefs(context).getString(KEY_POSITION, POSITION_SUFFIX));
    }

    public static void setPosition(Context context, String position) {
        prefs(context).edit().putString(KEY_POSITION, position).apply();
    }

    public static String positionLabel(Context context) {
        String sym = symbol(context);
        return isSuffix(context)
                ? "15,000 " + sym + " (Suffix)"
                : sym + " 15,000 (Prefix)";
    }

    public static int indexOf(String symbol) {
        for (int i = 0; i < SYMBOLS.length; i++) {
            if (SYMBOLS[i].equalsIgnoreCase(symbol)) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Formats integer amounts with localized group separators and chosen placement.
     * e.g., "15,000 Rs" or "Rs 15,000" or "-15,000 Rs".
     */
    public static String format(Context context, long value) {
        String sign = value < 0 ? "-" : "";
        String num = String.format(numberLocale(), "%,d", Math.abs(value));
        String sym = symbol(context);
        if (isSuffix(context)) {
            return sign + num + " " + sym;
        }
        return sign + sym + " " + num;
    }

    /**
     * Compact representation for tight spaces (e.g., tables, summaries).
     * e.g., "15k Rs" or "Rs 15k", "1.5M Rs".
     */
    public static String compact(Context context, long value) {
        long abs = Math.abs(value);
        if (abs < 100000) {
            return format(context, value);
        }
        String sign = value < 0 ? "-" : "";
        String sym = symbol(context);
        String num;
        if (abs >= 1000000) {
            num = trim(abs / 1000000f) + "M";
        } else {
            num = trim(abs / 1000f) + "k";
        }

        if (isSuffix(context)) {
            return sign + num + " " + sym;
        }
        return sign + sym + " " + num;
    }

    private static String trim(float value) {
        String text = String.format(numberLocale(), value >= 10f ? "%.0f" : "%.1f", value);
        return text.endsWith(".0") || text.endsWith(",0")
                ? text.substring(0, text.length() - 2) : text;
    }

    private static Locale numberLocale() {
        return Locale.getDefault(Locale.Category.FORMAT);
    }
}
