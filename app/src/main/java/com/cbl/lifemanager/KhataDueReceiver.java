package com.cbl.lifemanager;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class KhataDueReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        KhataDue.check(context);
        // Re-armed here as well: some builds drop repeating alarms after a while.
        KhataDue.schedule(context);
    }
}
