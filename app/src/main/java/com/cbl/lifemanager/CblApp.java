package com.cbl.lifemanager;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.util.WeakHashMap;

/**
 * The vault has to re-arm when the app leaves the screen, and no single activity owns that
 * moment, so the started/stopped balance is counted here and the PIN screen is put on top of
 * whatever the user is returning to.
 */
public final class CblApp extends Application
        implements Application.ActivityLifecycleCallbacks {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable blankWidget = new Runnable() {
        @Override
        public void run() {
            Widgets.refresh(CblApp.this);
        }
    };

    /** Which palette generation each live screen was built for, so a theme change can rebuild it. */
    private final WeakHashMap<Activity, Integer> builtFor = new WeakHashMap<>();

    private int startedActivities;

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        builtFor.put(activity, Theme.generation());
    }

    @Override
    public void onActivityStarted(Activity activity) {
        startedActivities++;
        handler.removeCallbacks(blankWidget);
    }

    /**
     * Only the resume callback may put the PIN screen up. Starting it from onStart as well used
     * to launch a second copy on top of the first, and unlocking then revealed another lock.
     */
    @Override
    public void onActivityResumed(Activity activity) {
        Integer built = builtFor.get(activity);
        if (built != null && built.intValue() != Theme.generation()) {
            builtFor.put(activity, Theme.generation());
            activity.recreate();
            return;
        }
        showPinIfArmed(activity);
    }

    @Override
    public void onActivityPaused(Activity activity) {
    }

    @Override
    public void onActivityStopped(Activity activity) {
        startedActivities--;
        if (startedActivities <= 0) {
            startedActivities = 0;
            Vault.onBackground();
            Widgets.refresh(this);
            scheduleWidgetBlank();
        }
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        builtFor.remove(activity);
    }

    private void showPinIfArmed(Activity activity) {
        if (activity instanceof UnlockActivity || !Vault.isLocked(this)) {
            return;
        }
        Widgets.refresh(this);
        activity.startActivity(new Intent(activity, UnlockActivity.class));
    }

    /** The widget still shows today's list while the grace countdown runs, so blank it on expiry. */
    private void scheduleWidgetBlank() {
        long remaining = Vault.msUntilArmed(this);
        if (remaining <= 0) {
            return;
        }
        handler.removeCallbacks(blankWidget);
        handler.postDelayed(blankWidget, remaining + 500L);
    }
}
