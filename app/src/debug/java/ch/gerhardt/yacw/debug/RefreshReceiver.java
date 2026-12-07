package ch.gerhardt.yacw.debug;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ch.gerhardt.yacw.widget.WidgetUpdater;

/**
 * Debug builds only: refreshes all widgets, with extra weather=true also the weather (used by the emulator test
 * scripts after editing the preferences). With extra reminderInMin=N it registers an "alarm clock" entry N minutes
 * ahead the way a calendar app does (N=0 removes it), to test how the widget treats calendar reminders.
 */
public class RefreshReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i.hasExtra("reminderInMin")) {
            AlarmManager am = c.getSystemService(AlarmManager.class);
            PendingIntent op = PendingIntent.getBroadcast(c, 4711, new Intent(c, RefreshReceiver.class), PendingIntent.FLAG_IMMUTABLE);
            int min = i.getIntExtra("reminderInMin", 0);
            if (min <= 0) {
                am.cancel(op);
            } else {
                PendingIntent show = PendingIntent.getBroadcast(c, 4712, new Intent(c, RefreshReceiver.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(System.currentTimeMillis() + min * 60_000L, show), op);
            }
        }
        WidgetUpdater.updateAll(c);
        if (i.getBooleanExtra("weather", false)) ch.gerhardt.yacw.weather.WeatherJobService.refreshNow(c, true);
    }
}
