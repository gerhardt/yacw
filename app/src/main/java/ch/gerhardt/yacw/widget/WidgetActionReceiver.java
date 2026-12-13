package ch.gerhardt.yacw.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.weather.WeatherRepository;

/** Widget buttons that do not open an activity: refresh weather, switch forecast mode, minute tick. */
public class WidgetActionReceiver extends BroadcastReceiver {
    public static final String ACTION_REFRESH = "ch.gerhardt.yacw.REFRESH_WEATHER";
    public static final String ACTION_SWITCH_MODE = "ch.gerhardt.yacw.CHANGE_FORECAST_MODE";
    public static final String ACTION_TICK = "ch.gerhardt.yacw.TICK";
    public static final String ACTION_HOUR = "ch.gerhardt.yacw.HOUR";

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a == null) return;
        switch (a) {
            case ACTION_REFRESH: {
                Toast.makeText(c, R.string.weather_updating, Toast.LENGTH_SHORT).show();
                PendingResult pr = goAsync();
                Context app = c.getApplicationContext();
                new Thread(() -> {
                    try {
                        WeatherRepository.refresh(app, true);
                    } finally {
                        pr.finish();
                    }
                }).start();
                break;
            }
            case ACTION_SWITCH_MODE: {
                int m = Prefs.intStr(c, Prefs.FW_MODE, 0);
                Prefs.get(c).edit().putString(Prefs.FW_MODE, m == 0 ? "1" : "0").apply();
                WidgetUpdater.inBackground(this, c, WidgetActionReceiver::updateForecasts);
                break;
            }
            case ACTION_HOUR: {
                WidgetUpdater.inBackground(this, c, WidgetActionReceiver::updateForecasts);
                TickScheduler.scheduleHourly(c);
                break;
            }
            case ACTION_TICK:
                WidgetUpdater.inBackground(this, c, WidgetUpdater::updateTicking);
                TickScheduler.scheduleNext(c);
                break;
        }
    }

    private static void updateForecasts(Context c) {
        android.appwidget.AppWidgetManager am = android.appwidget.AppWidgetManager.getInstance(c);
        for (int id : WidgetUpdater.ids(c, WidgetType.FORECAST)) WidgetUpdater.update(c, am, WidgetType.FORECAST, id);
    }
}
