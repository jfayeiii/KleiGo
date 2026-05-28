package com.kleigo.app.util;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.kleigo.app.MainActivity;
import com.kleigo.app.R;

/**
 * Receives the scheduled alarm and posts a reminder notification.
 */
public class ReminderReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "kleigo_reminders";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        long taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, 0);
        String title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE);
        String details = intent.getStringExtra(ReminderScheduler.EXTRA_DETAILS);

        if (title == null) title = "Task reminder";

        ensureChannel(ctx);

        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= android.app.PendingIntent.FLAG_IMMUTABLE;
        }
        android.app.PendingIntent contentPi = android.app.PendingIntent.getActivity(
                ctx, (int) taskId, open, piFlags);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(details == null || details.isEmpty() ? "Scheduled in KleiGo" : details)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi);

        try {
            NotificationManagerCompat.from(ctx).notify((int) taskId, b.build());
        } catch (SecurityException e) {
            // POST_NOTIFICATIONS not granted; nothing else to do.
        }
    }

    static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Task and event reminders from KleiGo");
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }
}
