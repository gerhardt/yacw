package ch.gerhardt.yacw.weather;

import ch.gerhardt.yacw.R;

/** Unified weather condition used by all providers. */
public enum Cond {
    CLEAR(R.string.cond_clear, R.drawable.ic_sunny, R.drawable.ic_clear_night, 0xFFFFC107, 0xFFB0BEC5, "☀️", "🌙"),
    MOSTLY_CLEAR(R.string.cond_mostly_clear, R.drawable.ic_partly_cloudy_day, R.drawable.ic_partly_cloudy_night, 0xFFFFD54F, 0xFFB0BEC5, "🌤️", "🌙"),
    PARTLY_CLOUDY(R.string.cond_partly_cloudy, R.drawable.ic_partly_cloudy_day, R.drawable.ic_partly_cloudy_night, 0xFFFFE082, 0xFFB0BEC5, "⛅", "☁️"),
    CLOUDY(R.string.cond_cloudy, R.drawable.ic_cloud, R.drawable.ic_cloud, 0xFFECEFF1, 0xFFCFD8DC, "☁️", "☁️"),
    FOG(R.string.cond_fog, R.drawable.ic_foggy, R.drawable.ic_foggy, 0xFFCFD8DC, 0xFFB0BEC5, "🌫️", "🌫️"),
    DRIZZLE(R.string.cond_drizzle, R.drawable.ic_rainy_light, R.drawable.ic_rainy_light, 0xFF90CAF9, 0xFF90CAF9, "🌦️", "🌧️"),
    RAIN(R.string.cond_rain, R.drawable.ic_rainy, R.drawable.ic_rainy, 0xFF64B5F6, 0xFF64B5F6, "🌧️", "🌧️"),
    HEAVY_RAIN(R.string.cond_heavy_rain, R.drawable.ic_rainy_heavy, R.drawable.ic_rainy_heavy, 0xFF42A5F5, 0xFF42A5F5, "🌧️", "🌧️"),
    SHOWERS(R.string.cond_showers, R.drawable.ic_rainy_light, R.drawable.ic_rainy_light, 0xFF64B5F6, 0xFF64B5F6, "🌦️", "🌧️"),
    SNOW(R.string.cond_snow, R.drawable.ic_weather_snowy, R.drawable.ic_weather_snowy, 0xFFE3F2FD, 0xFFE3F2FD, "🌨️", "🌨️"),
    SLEET(R.string.cond_sleet, R.drawable.ic_weather_mix, R.drawable.ic_weather_mix, 0xFFB3E5FC, 0xFFB3E5FC, "🌨️", "🌨️"),
    THUNDER(R.string.cond_thunder, R.drawable.ic_thunderstorm, R.drawable.ic_thunderstorm, 0xFFFFD54F, 0xFFFFD54F, "⛈️", "⛈️"),
    HAIL(R.string.cond_hail, R.drawable.ic_weather_hail, R.drawable.ic_weather_hail, 0xFFB3E5FC, 0xFFB3E5FC, "🧊", "🧊"),
    WIND(R.string.cond_wind, R.drawable.ic_air, R.drawable.ic_air, 0xFFB2DFDB, 0xFFB2DFDB, "💨", "💨"),
    UNKNOWN(R.string.cond_unknown, R.drawable.ic_help, R.drawable.ic_help, 0xFFE0E0E0, 0xFFE0E0E0, "❔", "❔");

    public final int text, iconDay, iconNight, colorDay, colorNight;
    public final String emojiDay, emojiNight;

    Cond(int text, int iconDay, int iconNight, int colorDay, int colorNight, String emojiDay, String emojiNight) {
        this.text = text; this.iconDay = iconDay; this.iconNight = iconNight;
        this.colorDay = colorDay; this.colorNight = colorNight; this.emojiDay = emojiDay; this.emojiNight = emojiNight;
    }

    public int icon(boolean day) { return day ? iconDay : iconNight; }
    public int color(boolean day) { return day ? colorDay : colorNight; }
    public String emoji(boolean day) { return day ? emojiDay : emojiNight; }

    public static Cond safe(String name) {
        try { return valueOf(name); } catch (Exception e) { return UNKNOWN; }
    }

    /** WMO weather interpretation codes (Open-Meteo, MeteoSwiss ICON). */
    public static Cond fromWmo(int c) {
        switch (c) {
            case 0: return CLEAR;
            case 1: return MOSTLY_CLEAR;
            case 2: return PARTLY_CLOUDY;
            case 3: return CLOUDY;
            case 45: case 48: return FOG;
            case 51: case 53: case 55: return DRIZZLE;
            case 56: case 57: case 66: case 67: return SLEET;
            case 61: case 63: return RAIN;
            case 65: case 82: return HEAVY_RAIN;
            case 71: case 73: case 75: case 77: case 85: case 86: return SNOW;
            case 80: case 81: return SHOWERS;
            case 95: return THUNDER;
            case 96: case 99: return HAIL;
            default: return UNKNOWN;
        }
    }

    /** MET Norway symbol codes, e.g. "partlycloudy_day", "heavyrainshowersandthunder_night". */
    public static Cond fromMet(String s) {
        if (s == null) return UNKNOWN;
        s = s.replace("_day", "").replace("_night", "").replace("_polartwilight", "");
        if (s.contains("thunder")) return THUNDER;
        if (s.contains("sleet")) return SLEET;
        if (s.contains("snow")) return SNOW;
        if (s.startsWith("heavyrain")) return HEAVY_RAIN;
        if (s.startsWith("lightrain")) return s.contains("showers") ? SHOWERS : DRIZZLE;
        if (s.contains("rainshowers")) return SHOWERS;
        if (s.contains("rain")) return RAIN;
        switch (s) {
            case "clearsky": return CLEAR;
            case "fair": return MOSTLY_CLEAR;
            case "partlycloudy": return PARTLY_CLOUDY;
            case "cloudy": return CLOUDY;
            case "fog": return FOG;
            default: return UNKNOWN;
        }
    }

    /** OpenWeatherMap condition ids. */
    public static Cond fromOwm(int id) {
        if (id >= 200 && id < 300) return THUNDER;
        if (id >= 300 && id < 400) return DRIZZLE;
        if (id == 500 || id == 501) return RAIN;
        if (id >= 502 && id <= 504) return HEAVY_RAIN;
        if (id == 511) return SLEET;
        if (id >= 520 && id < 600) return SHOWERS;
        if (id >= 611 && id <= 616) return SLEET;
        if (id >= 600 && id < 700) return SNOW;
        if (id == 771 || id == 781) return WIND;
        if (id >= 700 && id < 800) return FOG;
        if (id == 800) return CLEAR;
        if (id == 801) return MOSTLY_CLEAR;
        if (id == 802) return PARTLY_CLOUDY;
        if (id == 803 || id == 804) return CLOUDY;
        return UNKNOWN;
    }

    /** Tomorrow.io weather codes. */
    public static Cond fromTomorrow(int c) {
        switch (c) {
            case 1000: return CLEAR;
            case 1100: return MOSTLY_CLEAR;
            case 1101: return PARTLY_CLOUDY;
            case 1102: case 1001: return CLOUDY;
            case 2000: case 2100: return FOG;
            case 4000: case 4200: return DRIZZLE;
            case 4001: return RAIN;
            case 4201: return HEAVY_RAIN;
            case 5000: case 5001: case 5100: case 5101: return SNOW;
            case 6000: case 6001: case 6200: case 6201: return SLEET;
            case 7000: case 7101: case 7102: return HAIL;
            case 8000: return THUNDER;
            default: return UNKNOWN;
        }
    }

    /** The Weather Company icon codes 0..47. */
    public static Cond fromTwc(int c) {
        switch (c) {
            case 0: case 1: case 2: case 23: case 24: return WIND;
            case 3: case 4: case 37: case 38: case 47: return THUNDER;
            case 5: case 6: case 7: case 10: case 18: return SLEET;
            case 8: case 9: return DRIZZLE;
            case 11: case 39: case 45: return SHOWERS;
            case 12: return RAIN;
            case 40: return HEAVY_RAIN;
            case 13: case 14: case 15: case 16: case 41: case 42: case 43: case 46: return SNOW;
            case 17: case 35: return HAIL;
            case 19: case 20: case 21: case 22: return FOG;
            case 25: case 26: case 27: case 28: return CLOUDY;
            case 29: case 30: return PARTLY_CLOUDY;
            case 33: case 34: return MOSTLY_CLEAR;
            case 31: case 32: case 36: return CLEAR;
            default: return UNKNOWN;
        }
    }
}
