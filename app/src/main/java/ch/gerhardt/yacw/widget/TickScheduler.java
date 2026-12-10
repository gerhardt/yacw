package ch.gerhardt.yacw.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.service.BatterySyncService;
import ch.gerhardt.yacw.service.TimeSyncService;

/**
 * Minute ticks are only needed when the app draws the time itself (non-SYSTEM font or "bitmap" display method).
 * Order of preference: Time sync service (if enabled) → exact non-waking alarm → inexact alarm (may lag).
 */
public final class TickScheduler {
    private TickScheduler() {}

    public static boolean needsTicks(Context c) {
        if (WidgetUpdater.allClockWidgetIds(c).length == 0) return false;
        return new WidgetStyle(c, WidgetType.SMALL).bitmapTime;
    }

    public static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static PendingIntent tick(Context c) {
        return PendingIntent.getBroadcast(c, 4711, new Intent(c, WidgetActionReceiver.class).setAction(WidgetActionReceiver.ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent hourTick(Context c) {
        return PendingIntent.getBroadcast(c, 4713, new Intent(c, WidgetActionReceiver.class).setAction(WidgetActionReceiver.ACTION_HOUR),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /**
     * Forecast widgets list the coming hours and days from the downloaded forecast; they are re-drawn shortly after
     * every full hour (not waking the device), so past hours and yesterday disappear also between downloads.
     */
    public static void scheduleHourly(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (WidgetUpdater.ids(c, WidgetType.FORECAST).length == 0) {
            am.cancel(hourTick(c));
            return;
        }
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 30);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        cal.add(java.util.Calendar.HOUR_OF_DAY, 1);
        am.setWindow(AlarmManager.RTC, cal.getTimeInMillis(), 5 * 60_000L, hourTick(c));
    }

    public static void ensure(Context c) {
        scheduleHourly(c);
        boolean ticks = needsTicks(c);
        boolean service = ticks && Prefs.bool(c, Prefs.TIME_SYNC, false);
        if (service) TimeSyncService.start(c);
        else TimeSyncService.stop(c);
        if (ticks && !service) scheduleNext(c);
        else c.getSystemService(AlarmManager.class).cancel(tick(c));
        if (Prefs.bool(c, Prefs.BATTERY_SYNC, false) && Prefs.bool(c, Prefs.SHOW_BATTERY, false)
                && WidgetUpdater.allClockWidgetIds(c).length > 0) BatterySyncService.start(c);
        else BatterySyncService.stop(c);
    }

    public static void scheduleNext(Context c) {
        if (Prefs.bool(c, Prefs.TIME_SYNC, false) || !needsTicks(c)) return;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long now = System.currentTimeMillis();
        long next = (now / 60_000L + 1) * 60_000L;
        try {
            if (canExact(c)) am.setExact(AlarmManager.RTC, next, tick(c));
            else am.setWindow(AlarmManager.RTC, next, 15_000L, tick(c));
        } catch (SecurityException e) {
            am.setWindow(AlarmManager.RTC, next, 15_000L, tick(c));
        }
    }
}
