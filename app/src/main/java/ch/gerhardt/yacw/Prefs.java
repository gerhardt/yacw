package ch.gerhardt.yacw;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.preference.PreferenceManager;

import java.util.Locale;

/**
 * All preference keys and defaults.
 */
public final class Prefs {
    private Prefs() {}

    // ---- General
    public static final String APP_THEME = "appTheme";                 // 0 dark, 1 light, 2 system
    public static final String SHOW_DATE = "showDate";
    public static final String SHOW_ALARM = "showAlarm";
    public static final String SHOW_REMINDERS = "showCalendarReminders"; // calendar/reminder entries in the alarm row
    public static final String SHOW_BATTERY = "showBattery";
    public static final String SHOW_WEATHER = "showWeather";
    public static final String SHOW_BACKPLATE = "showBackplate";
    public static final String M3_COLORS = "m3colors";                 // "0" off, "1" on
    public static final String TIME_FORMAT = "timeFormat2";            // 0 system, 1 12h, 2 24h
    public static final String SHOW_AMPM = "showAmPm";
    public static final String LEADING_ZERO = "showLeadingZero";
    public static final String DATE_FORMAT = "dateFormat";
    public static final String MIUI_ALARM_FIX = "miuiAlarmFix";
    public static final String BACKPLATE_COLOR = "backplateColor";
    public static final String BACKPLATE_ROUNDED = "backplateRounded";
    public static final String H_ALIGN = "hAlign";
    public static final String WIDE_V_ALIGN = "wideWidgetVertAlign";
    public static final String ITEM_V_PADDING = "itemVerticalPadding";
    /** 0 small, 1 normal, 2 big, 3 bigger, 4 maximal (fills the widget) - new in this app. */
    public static final String CLOCK_SIZE = "clockSize";
    public static final String BATTERY_SYNC = "batterySyncService";
    public static final String TIME_SYNC = "timeSyncService";
    public static final String DISPLAY_METHOD = "widgetDisplayMethod";      // 0 auto, 1 TextClock, 2 bitmap

    // ---- Font
    public static final String TIME_FONT = "timeFont";
    public static final String FONT_EVERYWHERE = "useTimeFontEvr";
    public static final String TEXT_OPACITY = "textOpacity";
    public static final String SW_TIME = "sW_textSizeTime", SW_DATE = "sW_textSize";
    public static final String BW_TIME = "bW_textSizeTime", BW_DATE = "bW_textSize";
    public static final String TW_TIME = "tW_textSizeTime", TW_DATE = "tW_textSize";
    public static final String BOLD_HOURS = "boldHours";
    public static final String BOLD_MINUTES = "boldMinutes";
    public static final String SHOW_COLON = "showColon";
    public static final String BOLD_COLON = "boldColon";
    public static final String SMALL_MINUTES = "smallMinutes";
    public static final String SMALL_MINUTES_ALIGN = "smallMinutesAlign";   // 2 top, 0 center, 1 bottom
    public static final String TEXT_SHADOW = "showTextShadow";
    public static final String AM_CAPITAL = "amCapital";
    public static final String AMPM_POS = "systemFontsAmpmPos";            // 0 time area, 1 date area

    // ---- Colors
    public static final String COLOR_HOURS = "color";
    public static final String SINGLE_COLOR = "useSingleColor";
    public static final String COLOR_MIN = "colorMin";
    public static final String COLOR_SEC = "colorSec";
    public static final String COLOR_AMPM = "colorAmPm";
    public static final String COLOR_DATE = "color2";
    public static final String COLOR_ALARM = "color2a";
    public static final String COLOR_BATTERY = "color2b";
    public static final String COLOR_WEATHER = "color2w";

    // ---- Seconds
    public static final String SHOW_SECONDS = "showSeconds";
    public static final String SECONDS_ALIGN = "secondsTimeAlignment";
    public static final String MIN_SEC_SEP = "min_sec_separator";          // 0 colon, 3 apostrophe, 1 space, 2 none

    // ---- Weather
    public static final String WEATHER_SOURCE = "weatherSource";
    public static final String API_KEY_PREFIX = "apiKey_";
    public static final String WEATHER_INTERVAL = "weatherUpdateInterval";
    public static final String LOCATION_TYPE = "weatherLocationType";      // 0 city, 1 auto
    public static final String CITY_NAME = "weatherCityName";
    public static final String CITY_LAT = "weatherCityLat";
    public static final String CITY_LON = "weatherCityLon";
    public static final String CITY_TZ = "weatherCityTz";
    public static final String CITY_CC = "weatherCityCountry";
    public static final String CITY_ADMIN = "weatherCityAdmin";
    public static final String LAST_LAT = "lastLocLat", LAST_LON = "lastLocLon", LAST_LOC_NAME = "lastLocName",
            LAST_LOC_CC = "lastLocCountry", LAST_LOC_ADMIN = "lastLocAdmin";
    public static final String UNIT_TEMP = "weatherUnit";
    public static final String UNIT_WIND = "weatherWindSpeedUnit";
    public static final String UNIT_PRESSURE = "weatherAirPressureUnit";
    public static final String UNIT_PRECIP = "weatherPrecipitationUnit";
    public static final String WEATHER_ICONS = "weatherIcons";             // 0 mono, 1 color, 2 emoji
    public static final String SHOW_AQI = "showAQI";
    public static final String INVERT_LOW_HIGH = "weatherInvertLowHighTemp";
    public static final String SHOW_COND_TEXT = "weatherShowCurrentConditionText";
    public static final String WIDE_SHOW_LOCATION = "wideWidgetShowWeatherLocation";
    public static final String WIDE_SHOW_UPDATE_TIME = "wideWidgetShowWeatherUpdateTime";
    public static final String SEMI_TRANSPARENT_FORECAST = "semitransparentForecast";
    public static final String FORECAST_UNITS_BUTTON = "forecastShowChangeUnitsButton";
    // notifications
    public static final String WN_ENABLED = "weatherNotifications";
    public static final String WN_TYPE = "weatherNotificationType";
    public static final String WN_FORECAST = "weatherNotificationShowForecast";
    public static final String WN_PERSISTENT = "weatherNotificationPersistent";
    public static final String WN_PRIORITY = "weatherNotificationPriority";
    public static final String SWA_ENABLED = "weatherSevereNotifications2";
    public static final String SWA_ICON = "weatherSevereAlertsIconInForecast";
    public static final String SWA_ENGLISH = "weatherSevereAlertsEngDescr";
    // forecast widget
    public static final String FW_COLORS = "fw_forecastWidgetColors";
    public static final String FW_BACKPLATE = "fw_showBackplate";
    public static final String FW_OPACITY = "fw_textOpacity";
    public static final String FW_ICONS = "fw_weatherIcons";
    public static final String FW_FEELS = "fw_showFeelsLike";
    public static final String FW_WIND = "fw_showWind";
    public static final String FW_HUMIDITY = "fw_showHumidity";
    public static final String FW_PRESSURE = "fw_showPressure";
    public static final String FW_AQI = "fw_showAQI";
    public static final String FW_TAP_TOP = "fw_clickActionTop";
    public static final String FW_TAP_BOTTOM = "fw_clickActionBottom";
    public static final String FW_MODE = "fw_mode";                         // 0 daily, 1 hourly

    // ---- App links

    // ---- Tap actions
    public static final String TAP_TIME = "clickAction";
    public static final String TAP_DATE = "clickAction2";
    public static final String TAP_BATTERY = "clickActionB";
    public static final String TAP_WEATHER = "clickActionW";
    public static final String HIGHLIGHT_TAP = "highlightTap";
    public static final String ALARM_APP = "alarmApp";
    public static final String CALENDAR_APP = "calendarApp";
    public static final String WEATHER_APP = "weatherApp";
    public static final String OTHER_APP_PREFIX = "tapOtherApp_";           // + tap key

    // ---- misc state
    public static final String FIRST_RUN_DONE = "firstRunDone";
    public static final String PREVIEW_TYPE = "previewType";

    public static SharedPreferences get(Context c) {
        return PreferenceManager.getDefaultSharedPreferences(c);
    }

    public static boolean usesImperialDefault() {
        String cc = Locale.getDefault().getCountry();
        return "US".equals(cc) || "LR".equals(cc) || "MM".equals(cc);
    }

    public static boolean dynamicColorsSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }

    public static String str(Context c, String key, String def) {
        return get(c).getString(key, def);
    }

    public static int intStr(Context c, String key, int def) {
        try {
            return Integer.parseInt(get(c).getString(key, Integer.toString(def)));
        } catch (Exception e) {
            return def;
        }
    }

    public static boolean bool(Context c, String key, boolean def) {
        return get(c).getBoolean(key, def);
    }

    public static int integer(Context c, String key, int def) {
        try {
            return get(c).getInt(key, def);
        } catch (ClassCastException e) {
            return def;
        }
    }

    /** Writes defaults that cannot be expressed statically in the preference XML files. */
    public static void initDynamicDefaults(Context c) {
        SharedPreferences p = get(c);
        SharedPreferences.Editor e = p.edit();
        boolean imperial = usesImperialDefault();
        if (!p.contains(UNIT_TEMP)) e.putString(UNIT_TEMP, imperial ? "f" : "c");
        if (!p.contains(UNIT_WIND)) e.putString(UNIT_WIND, imperial ? "mph" : "kph");
        if (!p.contains(UNIT_PRESSURE)) e.putString(UNIT_PRESSURE, imperial ? "in" : "hPa");
        if (!p.contains(UNIT_PRECIP)) e.putString(UNIT_PRECIP, imperial ? "in" : "mm");
        if (!p.contains(M3_COLORS)) e.putString(M3_COLORS, dynamicColorsSupported() ? "1" : "0");
        e.apply();
    }

    // ---- defaults (shared between XML, renderer and reset)
    public static final String DEF_FONT = "sys:sans-serif-light";
    public static final int DEF_COLOR = 0xffffffff;
    public static final int DEF_BACKPLATE = 0x99000000;
}
