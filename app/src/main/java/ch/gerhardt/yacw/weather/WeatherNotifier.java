package ch.gerhardt.yacw.weather;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import ch.gerhardt.yacw.App;
import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.ui.WeatherForecastActivity;

/** Weather notification (optional, persistent, with 5-day forecast) and severe weather alert notifications. */
public final class WeatherNotifier {
    private static final int ID_WEATHER = 2001, ID_ALERT = 2002;
    private static final String LAST_ALERT_HASH = "lastAlertHash";

    private WeatherNotifier() {}

    private static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void show(Context c, WeatherData w) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (!Prefs.bool(c, Prefs.WN_ENABLED, false) || !Prefs.bool(c, Prefs.SHOW_WEATHER, true)) {
            nm.cancel(ID_WEATHER);
        } else if (allowed(c)) {
            nm.notify(ID_WEATHER, build(c, w));
        }
        alerts(c, w, nm);
    }

    public static void cancel(Context c) {
        c.getSystemService(NotificationManager.class).cancel(ID_WEATHER);
    }

    private static PendingIntent openForecast(Context c) {
        Intent i = new Intent(c, WeatherForecastActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static Notification build(Context c, WeatherData w) {
        int prio = Prefs.intStr(c, Prefs.WN_PRIORITY, 2);
        Notification.Builder b = new Notification.Builder(c, App.CH_WEATHER_PREFIX + prio);
        Icon small = Prefs.intStr(c, Prefs.WN_TYPE, 0) == 0
                ? Icon.createWithBitmap(tempIcon(Units.temp(c, w.temp)))
                : Icon.createWithResource(c, w.cond.icon(w.isDay));
        b.setSmallIcon(small);
        b.setLargeIcon(WeatherIcons.bitmap(c, w.cond, w.isDay, WeatherIcons.COLOR, Color.WHITE, 128));
        b.setContentTitle(Units.tempWithUnit(c, w.temp) + "  " + c.getString(w.cond.text));
        WeatherData.Day t = w.today();
        String hilo = t == null ? "" : "  ↑" + Units.temp(c, t.max) + " ↓" + Units.temp(c, t.min);
        b.setContentText(w.place + hilo);
        b.setContentIntent(openForecast(c));
        b.setOngoing(Prefs.bool(c, Prefs.WN_PERSISTENT, false));
        b.setShowWhen(true).setWhen(w.fetchedAt);
        b.setOnlyAlertOnce(true);
        if (Prefs.bool(c, Prefs.WN_FORECAST, true) && !w.daily.isEmpty()) {
            Notification.InboxStyle s = new Notification.InboxStyle();
            SimpleDateFormat f = new SimpleDateFormat("EEE", Locale.getDefault());
            f.setTimeZone(TimeZone.getTimeZone(w.tz.isEmpty() ? TimeZone.getDefault().getID() : w.tz));
            for (int i = 0; i < Math.min(5, w.daily.size()); i++) {
                WeatherData.Day d = w.daily.get(i);
                s.addLine(f.format(new Date(d.time + 12 * 3600_000L)) + "   " + d.cond.emoji(true) + "  " + c.getString(d.cond.text)
                        + "   " + Units.temp(c, d.max) + " / " + Units.temp(c, d.min));
            }
            s.setSummaryText(c.getString(R.string.weather_data_by, w.providerName));
            b.setStyle(s);
        }
        return b.build();
    }

    private static Bitmap tempIcon(String text) {
        int s = 96;
        Bitmap bm = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        float size = s;
        p.setTextSize(size);
        while (p.measureText(text) > s * 0.98f && size > 10) p.setTextSize(size -= 2);
        Paint.FontMetrics fm = p.getFontMetrics();
        new Canvas(bm).drawText(text, s / 2f, s / 2f - (fm.ascent + fm.descent) / 2f, p);
        return bm;
    }

    private static void alerts(Context c, WeatherData w, NotificationManager nm) {
        if (!Prefs.bool(c, Prefs.SWA_ENABLED, true) || w.alerts.isEmpty() || !allowed(c)) return;
        StringBuilder key = new StringBuilder();
        for (WeatherData.Alert a : w.alerts) key.append(a.event).append(a.start).append('|');
        String hash = Integer.toHexString(key.toString().hashCode());
        if (hash.equals(Prefs.str(c, LAST_ALERT_HASH, ""))) return;
        Prefs.get(c).edit().putString(LAST_ALERT_HASH, hash).apply();
        WeatherData.Alert a = w.alerts.get(0);
        Notification.Builder b = new Notification.Builder(c, App.CH_ALERTS)
                .setSmallIcon(R.drawable.ic_warning)
                .setContentTitle(a.event.isEmpty() ? c.getString(R.string.weather_alerts_title) : a.event)
                .setContentText(a.headline.isEmpty() ? w.place : a.headline)
                .setStyle(new Notification.BigTextStyle().bigText(a.headline + "\n\n" + a.description))
                .setContentIntent(openForecast(c))
                .setAutoCancel(true);
        if (w.alerts.size() > 1) b.setNumber(w.alerts.size());
        nm.notify(ID_ALERT, b.build());
    }
}
