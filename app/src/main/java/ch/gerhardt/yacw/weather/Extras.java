package ch.gerhardt.yacw.weather;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Air quality (Open-Meteo, keyless) and severe weather alerts (US NWS, MeteoAlarm Europe). */
public final class Extras {
    private Extras() {}

    public static int usAqi(double lat, double lon) {
        try {
            String url = String.format(Locale.US, "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.2f&longitude=%.2f&current=us_aqi",
                    Http.round2(lat), Http.round2(lon));
            JSONObject o = new JSONObject(Http.get(url));
            JSONObject c = o.optJSONObject("current");
            if (c == null || c.isNull("us_aqi")) return -1;
            return (int) Math.round(c.getDouble("us_aqi"));
        } catch (Exception e) {
            return -1;
        }
    }

    /** @param english prefer English descriptions where the source offers several languages */
    public static List<WeatherData.Alert> alerts(Weather.Loc loc, boolean english) {
        List<WeatherData.Alert> out = new ArrayList<>();
        String cc = loc.country == null ? "" : loc.country.toUpperCase(Locale.ROOT);
        try {
            if ("US".equals(cc) || "PR".equals(cc) || "GU".equals(cc)) nws(loc, out);
            else if (!cc.isEmpty()) meteoAlarm(loc, cc, english, out);
        } catch (Exception ignored) {
            // alerts are best effort; weather must not fail because of them
        }
        return out;
    }

    private static void nws(Weather.Loc loc, List<WeatherData.Alert> out) throws Exception {
        String url = String.format(Locale.US, "https://api.weather.gov/alerts/active?point=%.2f,%.2f", Http.round2(loc.lat), Http.round2(loc.lon));
        JSONArray f = new JSONObject(Http.get(url)).optJSONArray("features");
        if (f == null) return;
        for (int i = 0; i < f.length(); i++) {
            JSONObject p = f.getJSONObject(i).getJSONObject("properties");
            WeatherData.Alert a = new WeatherData.Alert();
            a.event = p.optString("event"); a.headline = p.optString("headline"); a.description = p.optString("description");
            a.severity = p.optString("severity"); a.source = p.optString("senderName", "NWS");
            a.start = Providers.iso(p.optString("onset", p.optString("effective")));
            a.end = Providers.iso(p.optString("ends", p.optString("expires")));
            out.add(a);
        }
    }

    /**
     * MeteoAlarm publishes one feed per country. Areas are matched by name against the place and its region
     * (best effort, MeteoAlarm areas do not carry coordinates in this feed).
     */
    private static void meteoAlarm(Weather.Loc loc, String cc, boolean english, List<WeatherData.Alert> out) throws Exception {
        String country = new Locale("", cc).getDisplayCountry(Locale.ENGLISH).toLowerCase(Locale.ROOT).replace(' ', '-');
        String url = "https://feeds.meteoalarm.org/api/v1/warnings/feeds-" + country;
        JSONArray ws = new JSONObject(Http.get(url)).optJSONArray("warnings");
        if (ws == null) return;
        String place = norm(loc.name), admin = norm(loc.admin);
        long now = System.currentTimeMillis();
        for (int i = 0; i < ws.length(); i++) {
            JSONObject alert = ws.getJSONObject(i).optJSONObject("alert");
            if (alert == null) continue;
            JSONArray infos = alert.optJSONArray("info");
            if (infos == null || infos.length() == 0) continue;
            JSONObject chosen = infos.getJSONObject(0);
            for (int j = 0; j < infos.length(); j++) {
                String lang = infos.getJSONObject(j).optString("language").toLowerCase(Locale.ROOT);
                if (english && lang.startsWith("en")) { chosen = infos.getJSONObject(j); break; }
                if (!english && lang.startsWith(Locale.getDefault().getLanguage())) chosen = infos.getJSONObject(j);
            }
            JSONArray areas = chosen.optJSONArray("area");
            boolean match = false;
            if (areas != null) for (int k = 0; k < areas.length() && !match; k++) {
                String ad = norm(areas.getJSONObject(k).optString("areaDesc"));
                if (ad.isEmpty()) continue;
                match = (!place.isEmpty() && (ad.contains(place) || place.contains(ad)))
                        || (!admin.isEmpty() && (ad.contains(admin) || admin.contains(ad)));
            }
            if (!match) continue;
            WeatherData.Alert a = new WeatherData.Alert();
            a.event = chosen.optString("event"); a.headline = chosen.optString("headline");
            a.description = chosen.optString("description"); a.severity = chosen.optString("severity");
            a.source = chosen.optString("senderName", "MeteoAlarm");
            a.start = Providers.iso(chosen.optString("onset", chosen.optString("effective")));
            a.end = Providers.iso(chosen.optString("expires"));
            if (a.end != 0 && a.end < now) continue;
            out.add(a);
        }
    }

    private static String norm(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }
}
