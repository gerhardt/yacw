package ch.gerhardt.yacw;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;

import com.google.android.material.color.DynamicColors;

public class App extends Application {
    public static final String CH_WEATHER_PREFIX = "weather_p";   // + priority 0..4
    public static final String CH_ALERTS = "alerts";
    public static final String CH_SERVICES = "services";

    @Override
    public void onCreate() {
        super.onCreate();
        initDefaults(false);
        applyTheme(this);
        DynamicColors.applyToActivitiesIfAvailable(this);
        createChannels(this);
    }

    /** Writes the XML defaults of every settings page (only for keys that are not set yet). */
    public void initDefaults(boolean force) {
        int[] xmls = {R.xml.prefs_general, R.xml.prefs_align, R.xml.prefs_font, R.xml.prefs_colors, R.xml.prefs_weather,
                R.xml.prefs_tap, R.xml.prefs_seconds, R.xml.prefs_forecast_widget,
                R.xml.prefs_weather_notifications, R.xml.prefs_weather_severe};
        for (int x : xmls) PreferenceManager.setDefaultValues(this, x, true);
        Prefs.initDynamicDefaults(this);
    }

    public static void applyTheme(Context c) {
        int t = Prefs.intStr(c, Prefs.APP_THEME, 2);
        AppCompatDelegate.setDefaultNightMode(t == 0 ? AppCompatDelegate.MODE_NIGHT_YES
                : t == 1 ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    private static void createChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        int[] imp = {NotificationManager.IMPORTANCE_MIN, NotificationManager.IMPORTANCE_LOW, NotificationManager.IMPORTANCE_DEFAULT,
                NotificationManager.IMPORTANCE_HIGH, NotificationManager.IMPORTANCE_HIGH};
        String[] names = c.getResources().getStringArray(R.array.weather_notifications_priority);
        for (int i = 0; i < 5; i++) {
            NotificationChannel ch = new NotificationChannel(CH_WEATHER_PREFIX + i,
                    c.getString(R.string.channel_weather) + " (" + names[i] + ")", imp[i]);
            ch.setShowBadge(false);
            if (i >= 2) ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        nm.createNotificationChannel(new NotificationChannel(CH_ALERTS, c.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel s = new NotificationChannel(CH_SERVICES, c.getString(R.string.channel_services), NotificationManager.IMPORTANCE_MIN);
        s.setShowBadge(false);
        nm.createNotificationChannel(s);
    }
}
