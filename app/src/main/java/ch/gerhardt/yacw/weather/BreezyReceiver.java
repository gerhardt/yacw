package ch.gerhardt.yacw.weather;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ch.gerhardt.yacw.widget.WidgetUpdater;

/** Receives the weather the Breezy Weather app sends ("Send Gadgetbridge data"). */
public class BreezyReceiver extends BroadcastReceiver {
    /** A forecast record is a few kB; anything far larger is not one. */
    private static final int MAX_CHARS = 512 * 1024;

    @Override
    public void onReceive(Context c, Intent i) {
        if (!Breezy.ACTION.equals(i.getAction())) return;
        String json = i.getStringExtra(Breezy.EXTRA);
        if (json == null || json.isEmpty() || json.length() > MAX_CHARS) return;
        WidgetUpdater.inBackground(this, c, ac -> {
            try {
                Breezy.parse(json, System.currentTimeMillis());
            } catch (Exception e) {
                android.util.Log.w("YACW", "unreadable weather from Breezy Weather", e);
                return;
            }
            WeatherRepository.storeBreezy(ac, json);
            if (Breezy.selected(ac)) WeatherRepository.refresh(ac, true);
        });
    }
}
