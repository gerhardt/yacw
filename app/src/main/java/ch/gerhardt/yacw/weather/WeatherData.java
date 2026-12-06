package ch.gerhardt.yacw.weather;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Provider-independent weather snapshot. All values metric: °C, m/s, hPa, mm. NaN = not available. */
public class WeatherData {
    public long fetchedAt;
    public String provider = "", providerName = "", providerUrl = "";
    public String place = "";
    public double lat, lon;
    public String tz = "";

    public double temp = Double.NaN, feels = Double.NaN, humidity = Double.NaN, pressure = Double.NaN,
            wind = Double.NaN, windDir = Double.NaN, pop = Double.NaN;
    public Cond cond = Cond.UNKNOWN;
    public boolean isDay = true;
    public long sunrise, sunset;
    public int aqi = -1;

    public final List<Hour> hourly = new ArrayList<>();
    public final List<Day> daily = new ArrayList<>();
    public final List<Alert> alerts = new ArrayList<>();

    public static class Hour {
        public long time;
        public double temp = Double.NaN, pop = Double.NaN, wind = Double.NaN, windDir = Double.NaN;
        public Cond cond = Cond.UNKNOWN;
        public boolean isDay = true;
    }

    public static class Day {
        public long time;   // local midnight (epoch ms)
        public double min = Double.NaN, max = Double.NaN, pop = Double.NaN;
        public Cond cond = Cond.UNKNOWN;
        public long sunrise, sunset;
    }

    public static class Alert {
        public String event = "", headline = "", description = "", severity = "", source = "";
        public long start, end;
    }

    public Day today() {
        return daily.isEmpty() ? null : daily.get(0);
    }

    // ---------- JSON persistence
    private static double d(JSONObject o, String k) {
        return o.isNull(k) ? Double.NaN : o.optDouble(k, Double.NaN);
    }

    private static void p(JSONObject o, String k, double v) throws JSONException {
        if (!Double.isNaN(v)) o.put(k, v);
    }

    public String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("fetchedAt", fetchedAt).put("provider", provider).put("providerName", providerName).put("providerUrl", providerUrl)
                    .put("place", place).put("lat", lat).put("lon", lon).put("tz", tz).put("cond", cond.name()).put("isDay", isDay)
                    .put("sunrise", sunrise).put("sunset", sunset).put("aqi", aqi);
            p(o, "temp", temp); p(o, "feels", feels); p(o, "humidity", humidity); p(o, "pressure", pressure);
            p(o, "wind", wind); p(o, "windDir", windDir); p(o, "pop", pop);
            JSONArray h = new JSONArray();
            for (Hour x : hourly) {
                JSONObject j = new JSONObject().put("t", x.time).put("c", x.cond.name()).put("d", x.isDay);
                p(j, "temp", x.temp); p(j, "pop", x.pop); p(j, "wind", x.wind); p(j, "dir", x.windDir);
                h.put(j);
            }
            o.put("hourly", h);
            JSONArray da = new JSONArray();
            for (Day x : daily) {
                JSONObject j = new JSONObject().put("t", x.time).put("c", x.cond.name()).put("sr", x.sunrise).put("ss", x.sunset);
                p(j, "min", x.min); p(j, "max", x.max); p(j, "pop", x.pop);
                da.put(j);
            }
            o.put("daily", da);
            JSONArray al = new JSONArray();
            for (Alert a : alerts) {
                al.put(new JSONObject().put("event", a.event).put("headline", a.headline).put("description", a.description)
                        .put("severity", a.severity).put("source", a.source).put("start", a.start).put("end", a.end));
            }
            o.put("alerts", al);
            return o.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    public static WeatherData fromJson(String s) {
        try {
            JSONObject o = new JSONObject(s);
            WeatherData w = new WeatherData();
            w.fetchedAt = o.optLong("fetchedAt");
            w.provider = o.optString("provider"); w.providerName = o.optString("providerName"); w.providerUrl = o.optString("providerUrl");
            w.place = o.optString("place"); w.lat = o.optDouble("lat"); w.lon = o.optDouble("lon"); w.tz = o.optString("tz");
            w.cond = Cond.safe(o.optString("cond")); w.isDay = o.optBoolean("isDay", true);
            w.sunrise = o.optLong("sunrise"); w.sunset = o.optLong("sunset"); w.aqi = o.optInt("aqi", -1);
            w.temp = d(o, "temp"); w.feels = d(o, "feels"); w.humidity = d(o, "humidity"); w.pressure = d(o, "pressure");
            w.wind = d(o, "wind"); w.windDir = d(o, "windDir"); w.pop = d(o, "pop");
            JSONArray h = o.optJSONArray("hourly");
            if (h != null) for (int i = 0; i < h.length(); i++) {
                JSONObject j = h.getJSONObject(i);
                Hour x = new Hour();
                x.time = j.optLong("t"); x.cond = Cond.safe(j.optString("c")); x.isDay = j.optBoolean("d", true);
                x.temp = d(j, "temp"); x.pop = d(j, "pop"); x.wind = d(j, "wind"); x.windDir = d(j, "dir");
                w.hourly.add(x);
            }
            JSONArray da = o.optJSONArray("daily");
            if (da != null) for (int i = 0; i < da.length(); i++) {
                JSONObject j = da.getJSONObject(i);
                Day x = new Day();
                x.time = j.optLong("t"); x.cond = Cond.safe(j.optString("c")); x.sunrise = j.optLong("sr"); x.sunset = j.optLong("ss");
                x.min = d(j, "min"); x.max = d(j, "max"); x.pop = d(j, "pop");
                w.daily.add(x);
            }
            JSONArray al = o.optJSONArray("alerts");
            if (al != null) for (int i = 0; i < al.length(); i++) {
                JSONObject j = al.getJSONObject(i);
                Alert a = new Alert();
                a.event = j.optString("event"); a.headline = j.optString("headline"); a.description = j.optString("description");
                a.severity = j.optString("severity"); a.source = j.optString("source"); a.start = j.optLong("start"); a.end = j.optLong("end");
                w.alerts.add(a);
            }
            return w;
        } catch (Exception e) {
            return null;
        }
    }
}
