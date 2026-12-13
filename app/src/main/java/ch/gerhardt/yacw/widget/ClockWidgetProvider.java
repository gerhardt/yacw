package ch.gerhardt.yacw.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

import ch.gerhardt.yacw.weather.WeatherJobService;

/** Common base of all widget providers. */
public abstract class ClockWidgetProvider extends AppWidgetProvider {
    protected abstract WidgetType type();

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        WidgetType t = type();
        WidgetUpdater.inBackground(this, c, ac -> {
            for (int id : ids) WidgetUpdater.update(ac, m, t, id);
        });
        TickScheduler.ensure(c);
        WeatherJobService.schedule(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        WidgetType t = type();
        WidgetUpdater.inBackground(this, c, ac -> WidgetUpdater.update(ac, m, t, id));
    }

    @Override
    public void onEnabled(Context c) {
        TickScheduler.ensure(c);
        WeatherJobService.schedule(c);
        WeatherJobService.refreshNow(c, false);
    }

    @Override
    public void onDisabled(Context c) {
        TickScheduler.ensure(c);
    }
}
