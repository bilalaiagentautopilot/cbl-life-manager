package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/**
 * There is no AppCompat in this build, so the night palette is chosen by rewriting the
 * configuration of the base context before every activity is attached. Light is the default
 * and stays that way until the user picks another look in Settings.
 */
final class Theme {
    static final int LIGHT = 0;
    static final int DARK = 1;
    static final int SYSTEM = 2;

    private static final String PREFS = "cbl_store";
    private static final String KEY_MODE = "theme_mode";

    /** Bumped on every change so activities that were built for the old palette can rebuild. */
    private static int generation;

    private Theme() {
    }

    static int mode(Context context) {
        return prefs(context).getInt(KEY_MODE, LIGHT);
    }

    static void setMode(Context context, int mode) {
        prefs(context).edit().putInt(KEY_MODE, mode).apply();
        generation++;
    }

    static int generation() {
        return generation;
    }

    static Context wrap(Context context) {
        int wanted;
        if (mode(context) == DARK) {
            wanted = Configuration.UI_MODE_NIGHT_YES;
        } else if (mode(context) == LIGHT) {
            wanted = Configuration.UI_MODE_NIGHT_NO;
        } else {
            return context;
        }
        Configuration config = context.getResources().getConfiguration();
        if ((config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == wanted) {
            return context;
        }
        Configuration copied = new Configuration(config);
        copied.uiMode = (copied.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | wanted;
        return context.createConfigurationContext(copied);
    }

    static String stateLabel(Context context) {
        int mode = mode(context);
        if (mode == DARK) {
            return context.getString(R.string.theme_dark);
        }
        if (mode == SYSTEM) {
            return context.getString(R.string.theme_system);
        }
        return context.getString(R.string.theme_light);
    }

    static String subLabel(Context context) {
        int mode = mode(context);
        if (mode == DARK) {
            return context.getString(R.string.theme_sub_dark);
        }
        if (mode == SYSTEM) {
            return context.getString(R.string.theme_sub_system);
        }
        return context.getString(R.string.theme_sub_light);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
