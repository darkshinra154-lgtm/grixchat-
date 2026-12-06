package com.darkshinra.amdarkchat.services.calls;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.darkshinra.amdarkchat.ui.screens.CallActivity;
import com.darkshinra.amdarkchat.utils.NotificationHelper;
import com.darkshinra.amdarkchat.R;

public class CallForegroundService extends Service {
    private static final int NOTIFICATION_ID = 4401;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String peerName = intent != null ? intent.getStringExtra("peer_name") : "مكالمة";
        Intent openIntent = new Intent(this, CallActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(this, NotificationHelper.CHANNEL_CALLS)
                .setSmallIcon(R.drawable.ic_calls_24)
                .setContentTitle("مكالمة AM-DARK-CHAT جارية")
                .setContentText(peerName)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();

        startForeground(NOTIFICATION_ID, notification);
        return START_NOT_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        stopForeground(true);
        super.onDestroy();
    }
}
