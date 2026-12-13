package com.breyde.spring;

import android.app.*;
import android.content.*;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL = "preconditioning_reminders";
    @Override public void onReceive(Context context, Intent intent) {
        createChannel(context);
        String time = intent.getStringExtra("time");
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, CHANNEL)
            : new Notification.Builder(context);
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
         .setContentTitle("BREYDE SPRING · Hora programada")
         .setContentText("Abre My Dacia para activar la calefacción. Este aviso no envía una orden al coche.")
         .setAutoCancel(true)
         .setContentIntent(PendingIntent.getActivity(context, 0,
             new Intent(context, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify((int)(System.currentTimeMillis() & 0x7fffffff), b.build());
        ScheduleStore.rescheduleAll(context);
    }
    static void createChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Avisos de preacondicionamiento", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Recordatorios locales de BREYDE SPRING");
            ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }
}
