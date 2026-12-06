package ch.gerhardt.yacw.service;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;

import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/** "Battery level sync service": keeps the battery level on the widgets up to date. */
public class BatterySyncService extends Service {
    private BroadcastReceiver receiver;
    private int last = -1;

    public static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, BatterySyncService.class));
        } catch (Exception ignored) {
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, BatterySyncService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = TimeSyncService.notification(this, R.string.pref_batterySyncServiceRunning);
        if (Build.VERSION.SDK_INT >= 34) startForeground(3002, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(3002, n);
        if (receiver == null) {
            receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    if (level != last) {
                        last = level;
                        WidgetUpdater.updateTicking(c);
                    }
                }
            };
            registerReceiver(receiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        }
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
