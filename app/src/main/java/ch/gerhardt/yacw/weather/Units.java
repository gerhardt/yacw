package ch.gerhardt.yacw.weather;

import android.content.Context;

import java.util.Locale;

import ch.gerhardt.yacw.Prefs;

/** Unit conversion and formatting according to the user's unit settings. */
public final class Units {
    private Units() {}

    public static boolean fahrenheit(Context c) {
        return "f".equals(Prefs.str(c, Prefs.UNIT_TEMP, "c"));
    }

    public static String temp(Context c, double celsius) {
        if (Double.isNaN(celsius)) return "–";
        double v = fahrenheit(c) ? celsius * 9 / 5 + 32 : celsius;
        return Math.round(v) + "°";
    }

    public static String tempWithUnit(Context c, double celsius) {
        if (Double.isNaN(celsius)) return "–";
        return temp(c, celsius) + (fahrenheit(c) ? "F" : "C");
    }

    public static String wind(Context c, double ms) {
        if (Double.isNaN(ms)) return "–";
        String u = Prefs.str(c, Prefs.UNIT_WIND, "kph");
        switch (u) {
            case "mph": return Math.round(ms * 2.23694) + " mph";
            case "mps": return Math.round(ms) + " m/s";
            case "kn": return Math.round(ms * 1.94384) + " kn";
            default: return Math.round(ms * 3.6) + " km/h";
        }
    }

    public static String windDir(double deg) {
        if (Double.isNaN(deg)) return "";
        String[] d = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return d[(int) Math.round(((deg % 360) + 360) % 360 / 45.0) % 8];
    }

    public static String pressure(Context c, double hpa) {
        if (Double.isNaN(hpa)) return "–";
        String u = Prefs.str(c, Prefs.UNIT_PRESSURE, "hPa");
        switch (u) {
            case "in": return String.format(Locale.getDefault(), "%.2f inHg", hpa * 0.0295300);
            case "mmHg": return Math.round(hpa * 0.750062) + " mmHg";
            case "mBar": return Math.round(hpa) + " mbar";
            default: return Math.round(hpa) + " hPa";
        }
    }

    public static String precip(Context c, double mm) {
        if (Double.isNaN(mm)) return "–";
        if ("in".equals(Prefs.str(c, Prefs.UNIT_PRECIP, "mm"))) return String.format(Locale.getDefault(), "%.2f in", mm / 25.4);
        return mm >= 10 ? String.format(Locale.getDefault(), "%.1f cm", mm / 10) : String.format(Locale.getDefault(), "%.1f mm", mm);
    }

    public static String percent(double p) {
        if (Double.isNaN(p)) return "–";
        return Math.round(p) + "%";
    }

    /** Short summary used by the units preference, e.g. "°C, km/h, hPa, mm / cm". */
    public static String summary(Context c) {
        String t = fahrenheit(c) ? "Fahrenheit (°F)" : "Celsius (°C)";
        String w = Prefs.str(c, Prefs.UNIT_WIND, "kph");
        w = w.equals("kph") ? "km/h" : w.equals("mps") ? "m/s" : w;
        String p = Prefs.str(c, Prefs.UNIT_PRESSURE, "hPa");
        p = p.equals("in") ? "inHg" : p.equals("mBar") ? "mbar" : p;
        String r = c.getResources().getStringArray(ch.gerhardt.yacw.R.array.weatherPrecipitationFormats)[
                "in".equals(Prefs.str(c, Prefs.UNIT_PRECIP, "mm")) ? 0 : 1];
        return t + ", " + w + ", " + p + ", " + r;
    }
}
