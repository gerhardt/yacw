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
        for (int id : ids) WidgetUpdater.update(c, m, type(), id);
        TickScheduler.ensure(c);
        WeatherJobService.schedule(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        WidgetUpdater.update(c, m, type(), id);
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
