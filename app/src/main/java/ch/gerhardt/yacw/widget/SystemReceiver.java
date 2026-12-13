package ch.gerhardt.yacw.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ch.gerhardt.yacw.weather.WeatherJobService;

/** Boot, app update, time / time zone / locale changes, next alarm changes, exact-alarm permission changes. */
public class SystemReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction() == null ? "" : i.getAction();
        WidgetUpdater.inBackground(this, c, WidgetUpdater::updateAll);
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            WeatherJobService.schedule(c);
            WeatherJobService.refreshNow(c, false);
        }
    }
}
