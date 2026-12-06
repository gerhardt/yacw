package ch.gerhardt.yacw.service;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import ch.gerhardt.yacw.App;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.ui.MainActivity;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/** "Time sync service": foreground service listening to ACTION_TIME_TICK, for non-SYSTEM fonts without exact alarms. */
public class TimeSyncService extends Service {
    private BroadcastReceiver receiver;

    public static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, TimeSyncService.class));
        } catch (Exception ignored) {
            // background start not allowed right now; it is retried on the next widget update
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, TimeSyncService.class));
    }

    static Notification notification(Context c, int text) {
        PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c, App.CH_SERVICES)
                .setSmallIcon(R.drawable.ic_schedule)
                .setContentTitle(c.getString(text))
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = notification(this, R.string.pref_timeSyncServiceRunning);
        if (Build.VERSION.SDK_INT >= 34) startForeground(3001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(3001, n);
        if (receiver == null) {
            receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    WidgetUpdater.updateTicking(c);
                }
            };
            IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_SCREEN_ON);
            registerReceiver(receiver, f);
        }
        WidgetUpdater.updateTicking(this);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (receiver != null) unregisterReceiver(receiver);
        receiver = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
