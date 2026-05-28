package com.kleigo.app.util;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.kleigo.app.model.Task;

/**
 * Schedules and cancels exact alarms for task reminders via AlarmManager.
 * Works fully offline — no network or push service involved.
 */
public final class ReminderScheduler {

    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_TITLE = "task_title";
    public static final String EXTRA_DETAILS = "task_details";

    private ReminderScheduler() {}

    public static void schedule(Context ctx, Task t) {
        if (!t.hasReminder || t.dueAt <= System.currentTimeMillis() || t.isDone) {
            return;
        }
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent pi = buildPendingIntent(ctx, t);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.dueAt, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, t.dueAt, pi);
            }
        } catch (SecurityException e) {
            // Falls back to inexact if exact-alarm permission is unavailable.
            am.set(AlarmManager.RTC_WAKEUP, t.dueAt, pi);
        }
    }

    public static void cancel(Context ctx, Task t) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(buildPendingIntent(ctx, t));
    }

    private static PendingIntent buildPendingIntent(Context ctx, Task t) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.putExtra(EXTRA_TASK_ID, t.id);
        i.putExtra(EXTRA_TITLE, t.title);
        i.putExtra(EXTRA_DETAILS, t.details);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(ctx, (int) t.id, i, flags);
    }
}
