package ch.gerhardt.yacw.weather;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** Small meteorological helpers. */
public final class Weather {
    private Weather() {}

    /** Location used for weather and (for secondary widgets) the time zone. */
    public static class Loc {
        public double lat, lon;
        public String name = "", tz = "", country = "", admin = "";

        public Loc() {}

        public Loc(double lat, double lon, String name, String tz, String country, String admin) {
            this.lat = lat; this.lon = lon; this.name = name == null ? "" : name; this.tz = tz == null ? "" : tz;
            this.country = country == null ? "" : country; this.admin = admin == null ? "" : admin;
        }

        public String label() {
            StringBuilder b = new StringBuilder(name);
            if (!admin.isEmpty() && !admin.equals(name)) b.append(", ").append(admin);
            if (!country.isEmpty()) b.append(" (").append(country).append(')');
            return b.toString();
        }

        public String tzOrDefault() {
            return tz == null || tz.isEmpty() ? TimeZone.getDefault().getID() : tz;
        }
    }

    public static long localMidnight(long t, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static boolean isDayAt(long t, List<WeatherData.Day> days) {
        for (WeatherData.Day d : days) {
            if (d.sunrise == 0 || d.sunset == 0) continue;
            if (t >= d.time && t < d.time + 86400_000L) return t >= d.sunrise && t < d.sunset;
        }
        return true;
    }

    /** Apparent temperature: wind chill below 10 °C, heat index above 27 °C, otherwise the air temperature. */
    public static double feelsLike(double t, double windMs, double rh) {
        if (Double.isNaN(t)) return Double.NaN;
        double kmh = Double.isNaN(windMs) ? 0 : windMs * 3.6;
        if (t <= 10 && kmh > 4.8) {
            double v = Math.pow(kmh, 0.16);
            return 13.12 + 0.6215 * t - 11.37 * v + 0.3965 * t * v;
        }
        if (t >= 27 && !Double.isNaN(rh)) {
            double f = t * 9 / 5 + 32;
            double hi = -42.379 + 2.04901523 * f + 10.14333127 * rh - 0.22475541 * f * rh - 0.00683783 * f * f
                    - 0.05481717 * rh * rh + 0.00122874 * f * f * rh + 0.00085282 * f * rh * rh - 0.00000199 * f * f * rh * rh;
            return (hi - 32) * 5 / 9;
        }
        return t;
    }

    /** US AQI category index 0..5. */
    public static int aqiCategory(int aqi) {
        if (aqi <= 50) return 0;
        if (aqi <= 100) return 1;
        if (aqi <= 150) return 2;
        if (aqi <= 200) return 3;
        if (aqi <= 300) return 4;
        return 5;
    }
}
