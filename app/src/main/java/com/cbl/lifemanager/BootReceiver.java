package com.cbl.lifemanager;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!isRearm(action)) {
            return;
        }
        Reminders.rescheduleAll(context);
        KhataDue.schedule(context);
        DriveSync.checkPendingRetry(context);
    }

    /**
     * Alarms are armed against absolute RTC time, so a timezone or clock change leaves every
     * reminder on the old hour until something rewrites it. A reboot is the obvious one, but
     * travel and DST change the clock without rebooting.
     */
    private static boolean isRearm(String action) {
        return Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action);
    }
}
