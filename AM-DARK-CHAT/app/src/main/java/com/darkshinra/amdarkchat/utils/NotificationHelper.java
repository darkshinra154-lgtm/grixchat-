package com.darkshinra.amdarkchat.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.darkshinra.amdarkchat.R;
import com.darkshinra.amdarkchat.ui.screens.MainActivity;

public final class NotificationHelper {
    public static final String CHANNEL_MESSAGES = "am_messages";
    public static final String CHANNEL_GROUPS = "am_groups";
    public static final String CHANNEL_CALLS = "am_calls";
    public static final String CHANNEL_STATUS = "am_status";

    private NotificationHelper() {}

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm == null) return;

            NotificationChannel msg = new NotificationChannel(
                    CHANNEL_MESSAGES, "الرسائل الفردية", NotificationManager.IMPORTANCE_HIGH);
            msg.setDescription("إشعارات الرسائل المباشرة الجديدة");

            NotificationChannel grp = new NotificationChannel(
                    CHANNEL_GROUPS, "رسائل المجموعات", NotificationManager.IMPORTANCE_DEFAULT);
            grp.setDescription("إشعارات المجموعات والمجتمعات");

            NotificationChannel calls = new NotificationChannel(
                    CHANNEL_CALLS, "المكالمات الواردة", NotificationManager.IMPORTANCE_HIGH);
            calls.setDescription("تنبيهات المكالمات الصوتية والمرئية");

            NotificationChannel status = new NotificationChannel(
                    CHANNEL_STATUS, "الحالات والقنوات", NotificationManager.IMPORTANCE_LOW);
            status.setDescription("تحديثات الحالات والقنوات");

            nm.createNotificationChannel(msg);
            nm.createNotificationChannel(grp);
            nm.createNotificationChannel(calls);
            nm.createNotificationChannel(status);
        }
    }

    public static void showMessageNotification(Context context, String title, String body, int id, boolean isGroup) {
        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Intent intent = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context, isGroup ? CHANNEL_GROUPS : CHANNEL_MESSAGES)
                .setSmallIcon(R.drawable.ic_chat_24)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi);

        NotificationManagerCompat.from(context).notify(id, builder.build());
    }
}
