package ch.gerhardt.yacw.weather;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** City search (Open-Meteo geocoding, keyless) and reverse geocoding (OpenStreetMap Nominatim). */
public final class Geo {
    private Geo() {}

    public static List<Weather.Loc> search(String query) throws Exception {
        String url = "https://geocoding-api.open-meteo.com/v1/search?count=15&format=json&language="
                + Locale.getDefault().getLanguage() + "&name=" + Http.enc(query.trim());
        JSONObject o = new JSONObject(Http.get(url));
        List<Weather.Loc> out = new ArrayList<>();
        JSONArray r = o.optJSONArray("results");
        if (r == null) return out;
        for (int i = 0; i < r.length(); i++) {
            JSONObject e = r.getJSONObject(i);
            out.add(new Weather.Loc(e.getDouble("latitude"), e.getDouble("longitude"), e.optString("name"),
                    e.optString("timezone"), e.optString("country_code"), e.optString("admin1")));
        }
        return out;
    }

    /** Returns a place for the (rounded) coordinates. Time zone is left empty (caller uses the device zone). */
    public static Weather.Loc reverse(double lat, double lon) throws Exception {
        String url = String.format(Locale.US, "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=10&lat=%.2f&lon=%.2f&accept-language=%s",
                Http.round2(lat), Http.round2(lon), Locale.getDefault().getLanguage());
        JSONObject o = new JSONObject(Http.get(url));
        JSONObject a = o.optJSONObject("address");
        String name = o.optString("name");
        String cc = "", admin = "";
        if (a != null) {
            for (String k : new String[]{"city", "town", "village", "municipality", "suburb", "county"}) {
                if (a.has(k)) { name = a.optString(k); break; }
            }
            cc = a.optString("country_code").toUpperCase(Locale.ROOT);
            admin = a.optString("state");
        }
        return new Weather.Loc(lat, lon, name, "", cc, admin);
    }
}
