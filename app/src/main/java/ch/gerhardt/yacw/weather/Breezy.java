package ch.gerhardt.yacw.weather;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.TimeZone;

import ch.gerhardt.yacw.Prefs;

/**
 * Weather sent by the Breezy Weather app ("Send Gadgetbridge data"), which hands its forecast to other apps on the
 * phone. With this source YACW itself uses no network and no location for the weather.
 * <p>
 * The data is the Gadgetbridge weather record: temperatures in Kelvin, wind in km/h, OpenWeatherMap condition
 * codes, times in Unix seconds; the daily forecasts start the day after the record was sent.
 */
public final class Breezy {
    private Breezy() {}

    public static final String ID = "breezy";
    public static final String ACTION = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER";
    public static final String EXTRA = "WeatherJson";
    public static final String PACKAGE = "org.breezyweather";
    public static final String WEBSITE = "https://github.com/breezy-weather/breezy-weather";

    public static boolean selected(Context c) {
        return ID.equals(Prefs.str(c, Prefs.WEATHER_SOURCE, "openmeteo"));
    }

    /** Whether the Breezy Weather app is installed. */
    public static boolean installed(Context c) {
        try {
            c.getPackageManager().getPackageInfo(PACKAGE, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static double num(JSONObject o, String k) {
        if (o == null || !o.has(k) || o.isNull(k)) return Double.NaN;
        return o.optDouble(k, Double.NaN);
    }

    /** °C from Kelvin (the record's unit); a value that is plainly Celsius already is kept. */
    private static double temp(JSONObject o, String k) {
        double v = num(o, k);
        return Double.isNaN(v) ? v : v > 150 ? v - 273.15 : v;
    }

    /** m/s from km/h. */
    private static double wind(JSONObject o, String k) {
        double v = num(o, k);
        return Double.isNaN(v) ? v : v / 3.6;
    }

    private static long secs(JSONObject o, String k) {
        long v = o == null ? 0 : o.optLong(k, 0);
        return v > 0 ? v * 1000L : 0;
    }

    private static long midnight(long t, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static long plusDays(long midnight, int days, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(midnight);
        c.add(Calendar.DAY_OF_YEAR, days);
        return c.getTimeInMillis();
    }

    /** Daylight at {@code t}, from the sunrise and sunset of its day (their time of day if the day is unknown). */
    private static boolean isDay(long t, long rise, long set, TimeZone tz) {
        if (rise <= 0 || set <= 0) return true;
        long day = midnight(t, tz);
        long r = day + (rise - midnight(rise, tz)), s = day + (set - midnight(set, tz));
        return t >= r && t < s;
    }

    public static WeatherData parse(String json, long now) throws JSONException {
        JSONObject o = new JSONObject(json);
        TimeZone tz = TimeZone.getDefault();
        WeatherData w = new WeatherData();
        w.provider = ID;
        w.providerName = "Breezy Weather";
        w.providerUrl = WEBSITE;
        long sent = secs(o, "timestamp");
        w.fetchedAt = sent > 0 && sent <= now + 3600_000L ? sent : now;
        w.place = o.optString("location", "");
        w.tz = tz.getID();
        w.temp = temp(o, "currentTemp");
        w.feels = temp(o, "feelsLikeTemp");
        w.humidity = num(o, "currentHumidity");
        w.pressure = num(o, "pressure");
        w.wind = wind(o, "windSpeed");
        w.windDir = num(o, "windDirection");
        w.pop = num(o, "precipProbability");
        w.cond = o.has("currentConditionCode") ? Cond.fromOwm(o.optInt("currentConditionCode", -1)) : Cond.UNKNOWN;
        w.sunrise = secs(o, "sunRise");
        w.sunset = secs(o, "sunSet");
        w.isDay = isDay(now, w.sunrise, w.sunset, tz);

        // days: the day the record was sent, then its forecasts; days already past are left out
        long today = midnight(now, tz), first = midnight(w.fetchedAt, tz);
        WeatherData.Day d0 = new WeatherData.Day();
        d0.time = first;
        d0.min = temp(o, "todayMinTemp");
        d0.max = temp(o, "todayMaxTemp");
        d0.cond = w.cond;
        d0.pop = w.pop;
        d0.sunrise = w.sunrise;
        d0.sunset = w.sunset;
        if (d0.time >= today) w.daily.add(d0);
        JSONArray fc = o.optJSONArray("forecasts");
        if (fc != null) for (int i = 0; i < fc.length(); i++) {
            JSONObject f = fc.optJSONObject(i);
            if (f == null) continue;
            WeatherData.Day d = new WeatherData.Day();
            d.time = plusDays(first, i + 1, tz);
            if (d.time < today) continue;
            d.min = temp(f, "minTemp");
            d.max = temp(f, "maxTemp");
            d.cond = f.has("conditionCode") ? Cond.fromOwm(f.optInt("conditionCode", -1)) : Cond.UNKNOWN;
            d.pop = num(f, "precipProbability");
            d.sunrise = secs(f, "sunRise");
            d.sunset = secs(f, "sunSet");
            w.daily.add(d);
        }
        // an old record: today's sun times come from its forecast for today
        if (!w.daily.isEmpty() && w.daily.get(0).time == today && w.daily.get(0) != d0) {
            w.sunrise = w.daily.get(0).sunrise;
            w.sunset = w.daily.get(0).sunset;
            w.isDay = isDay(now, w.sunrise, w.sunset, tz);
        }

        JSONArray hr = o.optJSONArray("hourly");
        if (hr != null) for (int i = 0; i < hr.length(); i++) {
            JSONObject h = hr.optJSONObject(i);
            if (h == null) continue;
            WeatherData.Hour x = new WeatherData.Hour();
            x.time = secs(h, "timestamp");
            if (x.time <= 0 || x.time < now - 3600_000L) continue;
            x.temp = temp(h, "temp");
            x.pop = num(h, "precipProbability");
            x.wind = wind(h, "windSpeed");
            x.windDir = num(h, "windDirection");
            x.cond = h.has("conditionCode") ? Cond.fromOwm(h.optInt("conditionCode", -1)) : Cond.UNKNOWN;
            x.isDay = isDay(x.time, w.sunrise, w.sunset, tz);
            w.hourly.add(x);
        }
        return w;
    }
}
