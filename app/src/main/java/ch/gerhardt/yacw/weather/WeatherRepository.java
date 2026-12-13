package ch.gerhardt.yacw.weather;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.TimeZone;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/** Loads, caches and refreshes the weather for the configured location. */
public final class WeatherRepository {
    public static final String LAST_ERROR = "weatherLastError";
    private static final Object LOCK = new Object();

    private WeatherRepository() {}

    // ---------------- locations
    public static Weather.Loc primaryLocation(Context c) {
        SharedPreferences p = Prefs.get(c);
        if (Prefs.intStr(c, Prefs.LOCATION_TYPE, 1) == 0) {
            if (!p.contains(Prefs.CITY_LAT)) return null;
            return new Weather.Loc(Double.parseDouble(p.getString(Prefs.CITY_LAT, "0")), Double.parseDouble(p.getString(Prefs.CITY_LON, "0")),
                    p.getString(Prefs.CITY_NAME, ""), p.getString(Prefs.CITY_TZ, ""), p.getString(Prefs.CITY_CC, ""), p.getString(Prefs.CITY_ADMIN, ""));
        }
        if (!p.contains(Prefs.LAST_LAT)) return null;
        return new Weather.Loc(Double.parseDouble(p.getString(Prefs.LAST_LAT, "0")), Double.parseDouble(p.getString(Prefs.LAST_LON, "0")),
                p.getString(Prefs.LAST_LOC_NAME, ""), TimeZone.getDefault().getID(), p.getString(Prefs.LAST_LOC_CC, ""), p.getString(Prefs.LAST_LOC_ADMIN, ""));
    }

    public static void setCity(Context c, Weather.Loc l) {
        Prefs.get(c).edit().putString(Prefs.CITY_NAME, l.name).putString(Prefs.CITY_LAT, Double.toString(l.lat))
                .putString(Prefs.CITY_LON, Double.toString(l.lon)).putString(Prefs.CITY_TZ, l.tz)
                .putString(Prefs.CITY_CC, l.country).putString(Prefs.CITY_ADMIN, l.admin).apply();
    }


    // ---------------- cache
    public static WeatherData load(Context c, String key) {
        File f = new File(c.getFilesDir(), "weather_" + key + ".json");
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0, r;
            while (off < b.length && (r = in.read(b, off, b.length - off)) > 0) off += r;
            return WeatherData.fromJson(new String(b, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    public static WeatherData forWidget(Context c, int widgetId) {
        return load(c, "primary");
    }

    private static void save(Context c, String key, WeatherData w) {
        try (FileOutputStream out = c.openFileOutput("weather_" + key + ".json", Context.MODE_PRIVATE)) {
            out.write(w.toJson().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static final String BREEZY_FILE = "breezy_data.json";

    /** Keeps the record Breezy Weather sent (also while another source is chosen, for a later switch). */
    public static void storeBreezy(Context c, String json) {
        try (FileOutputStream out = c.openFileOutput(BREEZY_FILE, Context.MODE_PRIVATE)) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static String loadBreezy(Context c) {
        File f = new File(c.getFilesDir(), BREEZY_FILE);
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0, r;
            while (off < b.length && (r = in.read(b, off, b.length - off)) > 0) off += r;
            return new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public static void clearAll(Context c) {
        File[] fs = c.getFilesDir().listFiles();
        if (fs != null) for (File f : fs) if (f.getName().startsWith("weather_")) f.delete();
    }

    // ---------------- refresh (blocking, call from a worker thread)
    public static boolean refresh(Context c, boolean force) {
        synchronized (LOCK) {
            if (!Prefs.bool(c, Prefs.SHOW_WEATHER, true)) return false;
            boolean ok = true;
            String error = "";
            try {
                if (Breezy.selected(c)) {
                    // sent by the Breezy Weather app: read again, so past hours and days drop out
                    String raw = loadBreezy(c);
                    if (raw == null) throw new Exception(c.getString(ch.gerhardt.yacw.R.string.breezy_waiting));
                    save(c, "primary", Breezy.parse(raw, System.currentTimeMillis()));
                    Prefs.get(c).edit().putString(LAST_ERROR, "").apply();
                    WidgetUpdater.updateAll(c);
                    WeatherData w = load(c, "primary");
                    if (w != null) WeatherNotifier.show(c, w);
                    return true;
                }
                Weather.Loc loc = resolvePrimary(c);
                if (loc == null) throw new Exception(c.getString(ch.gerhardt.yacw.R.string.weather_no_location));
                WeatherData old = load(c, "primary");
                if (force || old == null || System.currentTimeMillis() - old.fetchedAt > 10 * 60_000L
                        || Math.abs(old.lat - loc.lat) > 0.02 || Math.abs(old.lon - loc.lon) > 0.02
                        || !Prefs.str(c, Prefs.WEATHER_SOURCE, "openmeteo").equals(old.provider)) {
                    save(c, "primary", fetch(c, loc));
                }
            } catch (Exception e) {
                ok = false;
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            Prefs.get(c).edit().putString(LAST_ERROR, error).apply();
            WidgetUpdater.updateAll(c);
            WeatherData w = load(c, "primary");
            if (w != null) WeatherNotifier.show(c, w);
            return ok;
        }
    }

    private static WeatherData fetch(Context c, Weather.Loc loc) throws Exception {
        String src = Prefs.str(c, Prefs.WEATHER_SOURCE, "openmeteo");
        Providers.Provider p = Providers.get(src);
        WeatherData w = p.fetch(c, loc.lat, loc.lon, loc.tzOrDefault(), Providers.apiKey(c, src));
        w.fetchedAt = System.currentTimeMillis();
        w.place = loc.name.isEmpty() ? String.format(Locale.US, "%.2f, %.2f", loc.lat, loc.lon) : loc.name;
        w.lat = loc.lat; w.lon = loc.lon;
        if (w.tz == null || w.tz.isEmpty()) w.tz = loc.tzOrDefault();
        if (Prefs.bool(c, Prefs.SHOW_AQI, false) || Prefs.bool(c, Prefs.FW_AQI, false)) w.aqi = Extras.usAqi(loc.lat, loc.lon);
        if (Prefs.bool(c, Prefs.SWA_ENABLED, true) || Prefs.bool(c, Prefs.SWA_ICON, true)) {
            w.alerts.addAll(Extras.alerts(loc, Prefs.intStr(c, Prefs.SWA_ENGLISH, 0) == 1));
        }
        return w;
    }

    /** Determines the primary location; for automatic mode a fresh fix is requested and its name looked up. */
    private static Weather.Loc resolvePrimary(Context c) {
        if (Prefs.intStr(c, Prefs.LOCATION_TYPE, 1) == 0) return primaryLocation(c);
        Location l = LocationHelper.current(c, 12000);
        Weather.Loc saved = primaryLocation(c);
        if (l == null) return saved;
        double lat = Http.round2(l.getLatitude()), lon = Http.round2(l.getLongitude());
        if (saved != null && Math.abs(saved.lat - lat) < 0.015 && Math.abs(saved.lon - lon) < 0.015 && !saved.name.isEmpty()) return saved;
        Weather.Loc named;
        try {
            named = Geo.reverse(lat, lon);
        } catch (Exception e) {
            named = new Weather.Loc(lat, lon, "", "", "", "");
        }
        named.lat = lat; named.lon = lon; named.tz = TimeZone.getDefault().getID();
        Prefs.get(c).edit().putString(Prefs.LAST_LAT, Double.toString(lat)).putString(Prefs.LAST_LON, Double.toString(lon))
                .putString(Prefs.LAST_LOC_NAME, named.name).putString(Prefs.LAST_LOC_CC, named.country)
                .putString(Prefs.LAST_LOC_ADMIN, named.admin).apply();
        return named;
    }
}
