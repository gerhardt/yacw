package ch.gerhardt.yacw.widget;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.ui.MainActivity;
import ch.gerhardt.yacw.ui.WeatherForecastActivity;

/** Resolves the tap-action settings into PendingIntents. */
public final class TapActions {
    // what the user selected, normalised over the different lists
    public static final int ALARM = 0, CALENDAR = 1, SETTINGS = 2, NOTHING = 3, OTHER_APP = 4,
            POWER = 5, FORECAST = 6, REFRESH = 7, WEATHER_APP = 8, SWITCH_MODE = 9;

    private TapActions() {}

    /** Maps the stored list value of {@code key} to one of the constants above. */
    public static int action(Context c, String key) {
        switch (key) {
            case Prefs.TAP_TIME: return clockList(Prefs.intStr(c, key, 0));
            case Prefs.TAP_DATE: return clockList(Prefs.intStr(c, key, 1));
            case Prefs.TAP_BATTERY: {
                int v = Prefs.intStr(c, key, 0);
                return v == 0 ? POWER : clockList(v - 1);
            }
            case Prefs.TAP_WEATHER: {
                int[] m = {FORECAST, REFRESH, WEATHER_APP, SETTINGS, NOTHING, OTHER_APP};
                int v = Prefs.intStr(c, key, 0);
                return v >= 0 && v < m.length ? m[v] : FORECAST;
            }
            case Prefs.FW_TAP_TOP:
            case Prefs.FW_TAP_BOTTOM: {
                int[] m = {FORECAST, SWITCH_MODE, REFRESH, WEATHER_APP, SETTINGS, NOTHING};
                int v = Prefs.intStr(c, key, Prefs.FW_TAP_TOP.equals(key) ? 0 : 1);
                return v >= 0 && v < m.length ? m[v] : FORECAST;
            }
        }
        return NOTHING;
    }

    private static int clockList(int v) {
        int[] m = {ALARM, CALENDAR, SETTINGS, NOTHING, OTHER_APP};
        return v >= 0 && v < m.length ? m[v] : NOTHING;
    }

    /** @return null for "do nothing" */
    public static PendingIntent pending(Context c, String key, int widgetId) {
        int a = action(c, key);
        int req = (key.hashCode() & 0xffff) * 1000 + (widgetId % 1000);
        int fl = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        switch (a) {
            case NOTHING:
                return null;
            case REFRESH:
                return PendingIntent.getBroadcast(c, req, new Intent(c, WidgetActionReceiver.class)
                        .setAction(WidgetActionReceiver.ACTION_REFRESH), fl);
            case SWITCH_MODE:
                return PendingIntent.getBroadcast(c, req, new Intent(c, WidgetActionReceiver.class)
                        .setAction(WidgetActionReceiver.ACTION_SWITCH_MODE), fl);
            default:
                Intent i = intent(c, a, key, widgetId);
                if (i == null) return null;
                return PendingIntent.getActivity(c, req, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), fl);
        }
    }

    public static Intent intent(Context c, int action, String key, int widgetId) {
        switch (action) {
            case ALARM: return appOr(c, Prefs.str(c, Prefs.ALARM_APP, ""), defaultAlarm(c));
            case CALENDAR: return appOr(c, Prefs.str(c, Prefs.CALENDAR_APP, ""), defaultCalendar(c));
            case SETTINGS: return new Intent(c, MainActivity.class).putExtra(MainActivity.EXTRA_WIDGET_ID, widgetId)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            case OTHER_APP: return appOr(c, Prefs.str(c, Prefs.OTHER_APP_PREFIX + key, ""), new Intent(c, MainActivity.class));
            case POWER: return new Intent(Intent.ACTION_POWER_USAGE_SUMMARY);
            case WEATHER_APP: return appOr(c, Prefs.str(c, Prefs.WEATHER_APP, ""), forecast(c, widgetId));
            case FORECAST: return forecast(c, widgetId);
        }
        return null;
    }

    public static Intent forecast(Context c, int widgetId) {
        return new Intent(c, WeatherForecastActivity.class).putExtra(MainActivity.EXTRA_WIDGET_ID, widgetId)
                .setData(Uri.parse("yacw://forecast/" + widgetId));
    }

    /** Known clock apps, tried in this order; the generic intent is the last resort. */
    private static final String[] CLOCK_PACKAGES = {
            "com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock",
            "com.huawei.deskclock", "com.oneplus.deskclock", "com.coloros.alarmclock", "com.oplus.alarmclock",
            "com.asus.deskclock", "com.lge.clock", "com.motorola.blur.alarmclock", "com.sonymobile.clock",
            "com.htc.android.worldclock"};
    private static final String[] CALENDAR_PACKAGES = {
            "com.samsung.android.calendar", "com.google.android.calendar", "com.android.calendar",
            "com.huawei.calendar", "com.oneplus.calendar", "com.coloros.calendar", "com.xiaomi.calendar"};

    /**
     * Whether an entry in Android's "next alarm clock" was set by an alarm app (true) or by a calendar or reminder
     * app (false): a known clock app, the app chosen as alarm app, an app handling the alarm intents, or a package
     * whose name says "clock". Unknown creators count as alarms.
     */
    public static boolean isAlarmApp(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        for (String p : CLOCK_PACKAGES) if (p.equals(pkg)) return true;
        String chosen = Prefs.str(c, Prefs.ALARM_APP, "");
        if (!chosen.isEmpty()) {
            android.content.ComponentName cn = android.content.ComponentName.unflattenFromString(chosen);
            if (pkg.equals(cn != null ? cn.getPackageName() : chosen)) return true;
        }
        PackageManager pm = c.getPackageManager();
        for (String action : new String[]{AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM}) {
            if (!pm.queryIntentActivities(new Intent(action).setPackage(pkg), 0).isEmpty()) return true;
        }
        return pkg.toLowerCase(java.util.Locale.ROOT).contains("clock");
    }

    public static Intent defaultAlarm(Context c) {
        // Launch the clock app itself: OEM handlers of SHOW_ALARMS can be invisible stubs
        // (Samsung: AlarmCTSHandleActivity), so the action is only the fallback.
        return preferKnown(c, new Intent(AlarmClock.ACTION_SHOW_ALARMS), CLOCK_PACKAGES, true);
    }

    public static Intent defaultCalendar(Context c) {
        Uri.Builder b = CalendarContract.CONTENT_URI.buildUpon().appendPath("time");
        ContentUris.appendId(b, System.currentTimeMillis());
        return preferKnown(c, new Intent(Intent.ACTION_VIEW).setData(b.build()), CALENDAR_PACKAGES, false);
    }

    /**
     * Sends {@code generic} to the first installed known app that handles it (or, with {@code launcherFirst}, simply
     * opens that app), else opens that app's launcher activity;
     * if none of the known apps is installed the generic (implicit) intent is used. An implicit intent alone is not
     * reliable: several handlers show a chooser, and some OEM apps do not export the action at all.
     */
    private static Intent preferKnown(Context c, Intent generic, String[] packages, boolean launcherFirst) {
        PackageManager pm = c.getPackageManager();
        for (String pkg : packages) {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) continue;   // not installed (or disabled)
            if (launcherFirst) return launch;
            Intent t = new Intent(generic).setPackage(pkg);
            if (pm.resolveActivity(t, 0) != null) return t;
            return launch;
        }
        return generic;
    }

    /** A stored app is a flattened ComponentName or a bare package name; falls back if it is no longer installed. */
    public static Intent appOr(Context c, String stored, Intent fallback) {
        Intent i = launchIntent(c, stored);
        return i != null ? i : fallback;
    }

    public static Intent launchIntent(Context c, String stored) {
        if (stored == null || stored.isEmpty()) return null;
        PackageManager pm = c.getPackageManager();
        ComponentName cn = ComponentName.unflattenFromString(stored);
        if (cn != null) {
            try {
                pm.getActivityInfo(cn, 0);
                return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(cn)
                        .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            } catch (PackageManager.NameNotFoundException e) {
                return null;
            }
        }
        return pm.getLaunchIntentForPackage(stored);
    }

    public static String appLabel(Context c, String stored) {
        if (stored == null || stored.isEmpty()) return null;
        PackageManager pm = c.getPackageManager();
        try {
            ComponentName cn = ComponentName.unflattenFromString(stored);
            if (cn != null) return pm.getActivityInfo(cn, 0).loadLabel(pm).toString();
            return pm.getApplicationInfo(stored, 0).loadLabel(pm).toString();
        } catch (Exception e) {
            return null;
        }
    }

}
