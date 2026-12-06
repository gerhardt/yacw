package ch.gerhardt.yacw.debug;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ch.gerhardt.yacw.widget.WidgetUpdater;

/** Debug builds only: refreshes all widgets, with extra weather=true also the weather (used by the emulator test scripts after editing the preferences). */
public class RefreshReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        WidgetUpdater.updateAll(c);
        if (i.getBooleanExtra("weather", false)) ch.gerhardt.yacw.weather.WeatherJobService.refreshNow(c, true);
    }
}
