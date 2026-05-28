package com.kleigo.app.util;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.kleigo.app.db.DbHelper;
import com.kleigo.app.model.Task;

import java.util.List;

/**
 * Alarms are cleared when the device reboots, so we re-register every pending
 * reminder on BOOT_COMPLETED to keep notifications reliable offline.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        List<Task> pending = DbHelper.get(ctx).getPendingReminders();
        for (Task t : pending) {
            ReminderScheduler.schedule(ctx, t);
        }
    }
}
