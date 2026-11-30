package com.fongmi.android.tv.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.server.Server;
import com.github.catvod.utils.Util;

/**
 * Keeps the process alive while a browser is using the built-in web tools.
 *
 * The tools are served by this app, so once the user leaves for a browser the
 * process becomes cached and the whole HTTP port stops answering on devices
 * that freeze background apps. The service must therefore be started while an
 * activity is still in front of the user, which is exactly when the page is
 * opened or its address is handed over through a QR code. The in-app WebView
 * needs none of this; it is the fallback for pages opened elsewhere.
 */
public class WebToolService extends Service {

    private static final String ACTION_STOP = "com.fongmi.android.tv.action.STOP_WEB_TOOL";
    private static final String CHANNEL = "web_tool";
    private static final int ID = 9530;

    public static void start(Context context) {
        try {
            ContextCompat.startForegroundService(context, new Intent(context, WebToolService.class));
        } catch (Exception ignored) {
            // The platform refuses foreground starts from the background; the
            // caller always sits in a visible activity, so this is unexpected.
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        try {
            ServiceCompat.startForeground(this, ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } catch (Exception e) {
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onTimeout(int startId) {
        stopSelf();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL, getString(R.string.web_tool_channel), NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification notification() {
        String address = address();
        String text = getString(R.string.web_tool_running_text, address);
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent content = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, WebToolService.class).setAction(ACTION_STOP);
        PendingIntent action = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.web_tool_running))
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(content)
                .addAction(0, getString(R.string.web_tool_stop), action)
                .build();
    }

    private static String address() {
        return Util.getIp().isEmpty() ? Server.get().getAddress(true) : Server.get().getAddress();
    }
}
