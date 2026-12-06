package ch.gerhardt.yacw.weather;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;

/**
 * All weather sources. Keyless: Open-Meteo, MeteoSwiss ICON-CH (via Open-Meteo), MET Norway.
 * API key supplied by the user: OpenWeatherMap, Tomorrow.io, Weather.com.
 */
public final class Providers {
    private Providers() {}

    public interface Provider {
        String id();
        String name();
        String website();
        /** Where a free personal key can be obtained, or null if no key is needed. */
        String keyUrl();
        WeatherData fetch(Context c, double lat, double lon, String tzId, String apiKey) throws Exception;
    }

    public static Provider get(String id) {
        switch (id == null ? "" : id) {
            case "meteoswiss": return new OpenMeteo(true);
            case "yrno": return new MetNorway();
            case "openweathermap": return new OpenWeatherMap();
            case "tomorrowio": return new TomorrowIo();
            case "weathercom": return new WeatherCom();
            default: return new OpenMeteo(false);
        }
    }

    public static boolean needsKey(String id) {
        return get(id).keyUrl() != null || "weathercom".equals(id);
    }

    public static String apiKey(Context c, String id) {
        return Prefs.str(c, Prefs.API_KEY_PREFIX + id, "").trim();
    }

    static String lang() {
        return Locale.getDefault().getLanguage();
    }

    // ------------------------------------------------------------------ Open-Meteo / MeteoSwiss
    static final class OpenMeteo implements Provider {
        final boolean swiss;

        OpenMeteo(boolean swiss) { this.swiss = swiss; }

        public String id() { return swiss ? "meteoswiss" : "openmeteo"; }
        public String name() { return swiss ? "MeteoSwiss (via Open-Meteo)" : "Open-Meteo"; }
        public String website() { return swiss ? "https://www.meteoswiss.admin.ch" : "https://open-meteo.com"; }
        public String keyUrl() { return null; }

        public WeatherData fetch(Context c, double lat, double lon, String tzId, String key) throws Exception {
            String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                    + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,pressure_msl,wind_speed_10m,wind_direction_10m,weather_code,is_day,precipitation"
                    + "&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,wind_direction_10m,is_day"
                    + "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max"
                    + "&wind_speed_unit=ms&timezone=auto&timeformat=unixtime&forecast_days=%d%s",
                    Http.round2(lat), Http.round2(lon), swiss ? 5 : 7, swiss ? "&models=meteoswiss_icon_seamless" : "");
            JSONObject o = new JSONObject(Http.get(url));
            WeatherData w = new WeatherData();
            w.provider = id(); w.providerName = name(); w.providerUrl = website();
            w.tz = o.optString("timezone", tzId);
            JSONObject cur = o.getJSONObject("current");
            w.temp = num(cur, "temperature_2m"); w.feels = num(cur, "apparent_temperature");
            w.humidity = num(cur, "relative_humidity_2m"); w.pressure = num(cur, "pressure_msl");
            w.wind = num(cur, "wind_speed_10m"); w.windDir = num(cur, "wind_direction_10m");
            w.cond = Cond.fromWmo(cur.optInt("weather_code", -1)); w.isDay = cur.optInt("is_day", 1) == 1;
            JSONObject h = o.getJSONObject("hourly");
            JSONArray ht = h.getJSONArray("time");
            long now = System.currentTimeMillis();
            for (int i = 0; i < ht.length(); i++) {
                long t = ht.getLong(i) * 1000;
                if (t < now - 3600_000L) continue;
                WeatherData.Hour x = new WeatherData.Hour();
                x.time = t;
                x.temp = numAt(h, "temperature_2m", i); x.pop = numAt(h, "precipitation_probability", i);
                x.wind = numAt(h, "wind_speed_10m", i); x.windDir = numAt(h, "wind_direction_10m", i);
                x.cond = Cond.fromWmo(intAt(h, "weather_code", i)); x.isDay = intAt(h, "is_day", i) != 0;
                w.hourly.add(x);
                if (w.hourly.size() >= 48) break;
            }
            if (!w.hourly.isEmpty()) w.pop = w.hourly.get(0).pop;
            JSONObject d = o.getJSONObject("daily");
            JSONArray dt = d.getJSONArray("time");
            for (int i = 0; i < dt.length(); i++) {
                WeatherData.Day x = new WeatherData.Day();
                x.time = dt.getLong(i) * 1000;
                x.min = numAt(d, "temperature_2m_min", i); x.max = numAt(d, "temperature_2m_max", i);
                x.pop = numAt(d, "precipitation_probability_max", i);
                x.cond = Cond.fromWmo(intAt(d, "weather_code", i));
                x.sunrise = (long) (numAt(d, "sunrise", i) * 1000); x.sunset = (long) (numAt(d, "sunset", i) * 1000);
                w.daily.add(x);
            }
            if (!w.daily.isEmpty()) { w.sunrise = w.daily.get(0).sunrise; w.sunset = w.daily.get(0).sunset; }
            return w;
        }
    }

    // ------------------------------------------------------------------ MET Norway
    static final class MetNorway implements Provider {
        public String id() { return "yrno"; }
        public String name() { return "MET Norway"; }
        public String website() { return "https://www.yr.no"; }
        public String keyUrl() { return null; }

        public WeatherData fetch(Context c, double lat, double lon, String tzId, String key) throws Exception {
            String url = String.format(Locale.US, "https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=%.2f&lon=%.2f",
                    Http.round2(lat), Http.round2(lon));
            JSONObject o = new JSONObject(Http.get(url));
            JSONArray ts = o.getJSONObject("properties").getJSONArray("timeseries");
            WeatherData w = new WeatherData();
            w.provider = id(); w.providerName = name(); w.providerUrl = website(); w.tz = tzId;
            TimeZone tz = TimeZone.getTimeZone(tzId);
            long now = System.currentTimeMillis();
            Map<Long, WeatherData.Day> days = new LinkedHashMap<>();
            Map<Long, Integer> dayCondPrio = new LinkedHashMap<>();
            boolean first = true;
            for (int i = 0; i < ts.length(); i++) {
                JSONObject e = ts.getJSONObject(i);
                long t = iso(e.getString("time"));
                JSONObject data = e.getJSONObject("data");
                JSONObject det = data.getJSONObject("instant").getJSONObject("details");
                JSONObject n1 = data.optJSONObject("next_1_hours");
                JSONObject n6 = data.optJSONObject("next_6_hours");
                JSONObject n = n1 != null ? n1 : n6;
                String sym = n != null ? n.getJSONObject("summary").optString("symbol_code") : null;
                double temp = num(det, "air_temperature");
                if (t < now - 3600_000L) continue;
                if (first) {
                    first = false;
                    w.temp = temp; w.humidity = num(det, "relative_humidity"); w.pressure = num(det, "air_pressure_at_sea_level");
                    w.wind = num(det, "wind_speed"); w.windDir = num(det, "wind_from_direction");
                    w.cond = Cond.fromMet(sym); w.isDay = sym == null || !sym.endsWith("_night");
                    w.feels = Weather.feelsLike(w.temp, w.wind, w.humidity);
                    if (n1 != null && n1.has("details")) w.pop = num(n1.getJSONObject("details"), "probability_of_precipitation");
                }
                if (n1 != null && w.hourly.size() < 48) {
                    WeatherData.Hour x = new WeatherData.Hour();
                    x.time = t; x.temp = temp; x.wind = num(det, "wind_speed"); x.windDir = num(det, "wind_from_direction");
                    x.cond = Cond.fromMet(sym); x.isDay = sym == null || !sym.endsWith("_night");
                    if (n1.has("details")) x.pop = num(n1.getJSONObject("details"), "probability_of_precipitation");
                    w.hourly.add(x);
                }
                long day = Weather.localMidnight(t, tz);
                WeatherData.Day dd = days.get(day);
                if (dd == null) { dd = new WeatherData.Day(); dd.time = day; days.put(day, dd); }
                if (!Double.isNaN(temp)) {
                    dd.min = Double.isNaN(dd.min) ? temp : Math.min(dd.min, temp);
                    dd.max = Double.isNaN(dd.max) ? temp : Math.max(dd.max, temp);
                }
                if (n != null && n.has("details")) {
                    double p = num(n.getJSONObject("details"), "probability_of_precipitation");
                    if (!Double.isNaN(p)) dd.pop = Double.isNaN(dd.pop) ? p : Math.max(dd.pop, p);
                }
                // representative condition: the one closest to 12:00 local time
                Calendar cal = Calendar.getInstance(tz);
                cal.setTimeInMillis(t);
                int prio = Math.abs(cal.get(Calendar.HOUR_OF_DAY) - 12);
                Integer old = dayCondPrio.get(day);
                if (sym != null && (old == null || prio < old)) { dd.cond = Cond.fromMet(sym); dayCondPrio.put(day, prio); }
            }
            for (WeatherData.Day dd : days.values()) {
                long[] ss = SunCalc.sunriseSunset(dd.time + 12 * 3600_000L, lat, lon);
                dd.sunrise = ss[0]; dd.sunset = ss[1];
                w.daily.add(dd);
                if (w.daily.size() >= 7) break;
            }
            if (!w.daily.isEmpty()) { w.sunrise = w.daily.get(0).sunrise; w.sunset = w.daily.get(0).sunset; }
            return w;
        }
    }

    // ------------------------------------------------------------------ OpenWeatherMap (free 2.5 API)
    static final class OpenWeatherMap implements Provider {
        public String id() { return "openweathermap"; }
        public String name() { return "OpenWeatherMap"; }
        public String website() { return "https://openweathermap.org"; }
        public String keyUrl() { return "https://home.openweathermap.org/users/sign_up"; }

        public WeatherData fetch(Context c, double lat, double lon, String tzId, String key) throws Exception {
            if (key.isEmpty()) throw new IOException(c.getString(R.string.api_key_missing, name()));
            String q = String.format(Locale.US, "lat=%.2f&lon=%.2f&units=metric&lang=%s&appid=%s", Http.round2(lat), Http.round2(lon), lang(), Http.enc(key));
            JSONObject cur = new JSONObject(Http.get("https://api.openweathermap.org/data/2.5/weather?" + q));
            JSONObject fc = new JSONObject(Http.get("https://api.openweathermap.org/data/2.5/forecast?" + q));
            WeatherData w = new WeatherData();
            w.provider = id(); w.providerName = name(); w.providerUrl = website() + "/city/" + cur.optLong("id"); w.tz = tzId;
            JSONObject m = cur.getJSONObject("main");
            w.temp = num(m, "temp"); w.feels = num(m, "feels_like"); w.humidity = num(m, "humidity");
            w.pressure = m.has("sea_level") ? num(m, "sea_level") : num(m, "pressure");
            JSONObject wi = cur.optJSONObject("wind");
            if (wi != null) { w.wind = num(wi, "speed"); w.windDir = num(wi, "deg"); }
            JSONObject wx = cur.getJSONArray("weather").getJSONObject(0);
            w.cond = Cond.fromOwm(wx.optInt("id")); w.isDay = !wx.optString("icon").endsWith("n");
            JSONObject sys = cur.optJSONObject("sys");
            if (sys != null) { w.sunrise = sys.optLong("sunrise") * 1000; w.sunset = sys.optLong("sunset") * 1000; }
            TimeZone tz = TimeZone.getTimeZone(tzId);
            JSONArray list = fc.getJSONArray("list");
            Map<Long, WeatherData.Day> days = new LinkedHashMap<>();
            for (int i = 0; i < list.length(); i++) {
                JSONObject e = list.getJSONObject(i);
                long t = e.getLong("dt") * 1000;
                JSONObject em = e.getJSONObject("main");
                JSONObject ew = e.getJSONArray("weather").getJSONObject(0);
                WeatherData.Hour x = new WeatherData.Hour();
                x.time = t; x.temp = num(em, "temp"); x.pop = num(e, "pop") * 100; x.cond = Cond.fromOwm(ew.optInt("id"));
                x.isDay = !ew.optString("icon").endsWith("n");
                JSONObject ewi = e.optJSONObject("wind");
                if (ewi != null) { x.wind = num(ewi, "speed"); x.windDir = num(ewi, "deg"); }
                if (w.hourly.size() < 16) w.hourly.add(x);
                long day = Weather.localMidnight(t, tz);
                WeatherData.Day dd = days.get(day);
                if (dd == null) { dd = new WeatherData.Day(); dd.time = day; days.put(day, dd); }
                dd.min = Double.isNaN(dd.min) ? x.temp : Math.min(dd.min, num(em, "temp_min"));
                dd.max = Double.isNaN(dd.max) ? x.temp : Math.max(dd.max, num(em, "temp_max"));
                dd.pop = Double.isNaN(dd.pop) ? x.pop : Math.max(dd.pop, x.pop);
                Calendar cal = Calendar.getInstance(tz); cal.setTimeInMillis(t);
                int hr = cal.get(Calendar.HOUR_OF_DAY);
                if (dd.cond == Cond.UNKNOWN || (hr >= 11 && hr <= 14)) dd.cond = x.cond;
            }
            for (WeatherData.Day dd : days.values()) {
                long[] ss = SunCalc.sunriseSunset(dd.time + 12 * 3600_000L, lat, lon);
                dd.sunrise = ss[0]; dd.sunset = ss[1];
                w.daily.add(dd);
            }
            if (!w.hourly.isEmpty()) w.pop = w.hourly.get(0).pop;
            return w;
        }
    }

    // ------------------------------------------------------------------ Tomorrow.io
    static final class TomorrowIo implements Provider {
        public String id() { return "tomorrowio"; }
        public String name() { return "Tomorrow.io"; }
        public String website() { return "https://www.tomorrow.io/weather/"; }
        public String keyUrl() { return "https://app.tomorrow.io/signup"; }

        public WeatherData fetch(Context c, double lat, double lon, String tzId, String key) throws Exception {
            if (key.isEmpty()) throw new IOException(c.getString(R.string.api_key_missing, name()));
            String url = String.format(Locale.US, "https://api.tomorrow.io/v4/timelines?location=%.2f,%.2f"
                    + "&fields=temperature,temperatureApparent,temperatureMin,temperatureMax,windSpeed,windDirection,pressureSurfaceLevel,humidity,weatherCode,sunriseTime,sunsetTime,precipitationProbability"
                    + "&timesteps=current,1h,1d&units=metric&timezone=%s&apikey=%s", Http.round2(lat), Http.round2(lon), Http.enc(tzId), Http.enc(key));
            JSONObject o = new JSONObject(Http.get(url));
            JSONArray tls = o.getJSONObject("data").getJSONArray("timelines");
            WeatherData w = new WeatherData();
            w.provider = id(); w.providerName = name(); w.providerUrl = website(); w.tz = tzId;
            for (int i = 0; i < tls.length(); i++) {
                JSONObject tl = tls.getJSONObject(i);
                String step = tl.optString("timestep");
                JSONArray iv = tl.getJSONArray("intervals");
                for (int j = 0; j < iv.length(); j++) {
                    JSONObject e = iv.getJSONObject(j);
                    long t = iso(e.getString("startTime"));
                    JSONObject v = e.getJSONObject("values");
                    switch (step) {
                        case "current":
                            w.temp = num(v, "temperature"); w.feels = num(v, "temperatureApparent"); w.humidity = num(v, "humidity");
                            w.pressure = num(v, "pressureSurfaceLevel"); w.wind = num(v, "windSpeed"); w.windDir = num(v, "windDirection");
                            w.cond = Cond.fromTomorrow(v.optInt("weatherCode")); w.pop = num(v, "precipitationProbability");
                            break;
                        case "1h":
                            if (w.hourly.size() >= 48) break;
                            WeatherData.Hour x = new WeatherData.Hour();
                            x.time = t; x.temp = num(v, "temperature"); x.pop = num(v, "precipitationProbability");
                            x.wind = num(v, "windSpeed"); x.windDir = num(v, "windDirection"); x.cond = Cond.fromTomorrow(v.optInt("weatherCode"));
                            w.hourly.add(x);
                            break;
                        case "1d":
                            WeatherData.Day d = new WeatherData.Day();
                            d.time = Weather.localMidnight(t + 3600_000L, TimeZone.getTimeZone(tzId));
                            d.min = num(v, "temperatureMin"); d.max = num(v, "temperatureMax"); d.pop = num(v, "precipitationProbability");
                            d.cond = Cond.fromTomorrow(v.optInt("weatherCode"));
                            d.sunrise = v.has("sunriseTime") ? iso(v.getString("sunriseTime")) : 0;
                            d.sunset = v.has("sunsetTime") ? iso(v.getString("sunsetTime")) : 0;
                            w.daily.add(d);
                            break;
                    }
                }
            }
            if (!w.daily.isEmpty()) { w.sunrise = w.daily.get(0).sunrise; w.sunset = w.daily.get(0).sunset; }
            long now = System.currentTimeMillis();
            w.isDay = w.sunrise == 0 || (now >= w.sunrise && now < w.sunset);
            for (WeatherData.Hour x : w.hourly) x.isDay = Weather.isDayAt(x.time, w.daily);
            return w;
        }
    }

    // ------------------------------------------------------------------ Weather.com (The Weather Company v3)
    static final class WeatherCom implements Provider {
        public String id() { return "weathercom"; }
        public String name() { return "Weather.com"; }
        public String website() { return "https://weather.com"; }
        public String keyUrl() { return "https://www.wunderground.com/member/api-keys"; }

        public WeatherData fetch(Context c, double lat, double lon, String tzId, String key) throws Exception {
            if (key.isEmpty()) throw new IOException(c.getString(R.string.api_key_missing, name()));
            String lang = Locale.getDefault().toLanguageTag();
            String common = String.format(Locale.US, "geocode=%.2f,%.2f&units=m&language=%s&format=json&apiKey=%s",
                    Http.round2(lat), Http.round2(lon), Http.enc(lang), Http.enc(key));
            JSONObject daily = new JSONObject(Http.get("https://api.weather.com/v3/wx/forecast/daily/5day?" + common));
            WeatherData w = new WeatherData();
            w.provider = id(); w.providerName = name(); w.providerUrl = String.format(Locale.US, "https://weather.com/weather/today/l/%.2f,%.2f", lat, lon);
            w.tz = tzId;
            try {
                JSONObject cur = new JSONObject(Http.get("https://api.weather.com/v3/wx/observations/current?" + common));
                w.temp = num(cur, "temperature"); w.feels = num(cur, "temperatureFeelsLike"); w.humidity = num(cur, "relativeHumidity");
                w.pressure = num(cur, "pressureMeanSeaLevel"); w.wind = num(cur, "windSpeed") / 3.6; w.windDir = num(cur, "windDirection");
                w.cond = Cond.fromTwc(cur.optInt("iconCode", 44)); w.isDay = !"N".equals(cur.optString("dayOrNight"));
            } catch (Exception ignored) {
                // some keys are not entitled to observations; fall back to the forecast below
            }
            try {
                JSONObject hr = new JSONObject(Http.get("https://api.weather.com/v3/wx/forecast/hourly/2day?" + common));
                JSONArray t = hr.getJSONArray("validTimeUtc");
                for (int i = 0; i < t.length() && i < 48; i++) {
                    WeatherData.Hour x = new WeatherData.Hour();
                    x.time = t.getLong(i) * 1000; x.temp = numAt(hr, "temperature", i); x.pop = numAt(hr, "precipChance", i);
                    x.wind = numAt(hr, "windSpeed", i) / 3.6; x.windDir = numAt(hr, "windDirection", i);
                    x.cond = Cond.fromTwc(intAt(hr, "iconCode", i));
                    JSONArray dn = hr.optJSONArray("dayOrNight");
                    x.isDay = dn == null || !"N".equals(dn.optString(i));
                    w.hourly.add(x);
                }
            } catch (Exception ignored) {
            }
            JSONArray vt = daily.getJSONArray("validTimeUtc");
            JSONArray dp = daily.optJSONArray("daypart");
            JSONObject part = dp != null && dp.length() > 0 ? dp.getJSONObject(0) : null;
            for (int i = 0; i < vt.length(); i++) {
                WeatherData.Day d = new WeatherData.Day();
                d.time = Weather.localMidnight(vt.getLong(i) * 1000, TimeZone.getTimeZone(tzId));
                d.max = numAt(daily, "calendarDayTemperatureMax", i); d.min = numAt(daily, "calendarDayTemperatureMin", i);
                d.sunrise = (long) numAt(daily, "sunriseTimeUtc", i) * 1000; d.sunset = (long) numAt(daily, "sunsetTimeUtc", i) * 1000;
                if (part != null) {
                    // daypart arrays hold day/night pairs; the day part may be null for the current day in the evening
                    int di = 2 * i;
                    JSONArray ic = part.optJSONArray("iconCode");
                    JSONArray pc = part.optJSONArray("precipChance");
                    if (ic != null) {
                        int code = ic.isNull(di) ? ic.optInt(di + 1, 44) : ic.optInt(di, 44);
                        d.cond = Cond.fromTwc(code);
                    }
                    if (pc != null) d.pop = pc.isNull(di) ? pc.optDouble(di + 1) : pc.optDouble(di);
                }
                w.daily.add(d);
            }
            if (!w.daily.isEmpty()) { w.sunrise = w.daily.get(0).sunrise; w.sunset = w.daily.get(0).sunset; }
            if (Double.isNaN(w.temp) && !w.hourly.isEmpty()) {
                WeatherData.Hour h0 = w.hourly.get(0);
                w.temp = h0.temp; w.cond = h0.cond; w.isDay = h0.isDay; w.wind = h0.wind; w.windDir = h0.windDir;
            }
            return w;
        }
    }

    // ------------------------------------------------------------------ helpers
    static double num(JSONObject o, String k) {
        return o == null || o.isNull(k) ? Double.NaN : o.optDouble(k, Double.NaN);
    }

    static double numAt(JSONObject o, String k, int i) {
        JSONArray a = o.optJSONArray(k);
        return a == null || i >= a.length() || a.isNull(i) ? Double.NaN : a.optDouble(i, Double.NaN);
    }

    static int intAt(JSONObject o, String k, int i) {
        JSONArray a = o.optJSONArray(k);
        return a == null || i >= a.length() || a.isNull(i) ? -1 : a.optInt(i, -1);
    }

    static long iso(String s) {
        String[] patterns = {"yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mmX"};
        for (String p : patterns) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
                Date d = f.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) {
            }
        }
        return 0;
    }
}
