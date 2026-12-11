package ch.gerhardt.yacw.widget;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.text.format.DateFormat;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.fonts.FontManager;

/** Immutable snapshot of all appearance settings needed to build one widget. */
public final class WidgetStyle {
    public final WidgetType type;
    public final FontManager.FontInfo font;
    public final boolean systemFont, fontEverywhere, bitmapTime, bitmapTexts;
    public final boolean is24, showAmPm, leadingZero, ampmInDate, amCapital;
    public final boolean boldHours, boldMinutes, showColon, boldColon, smallMinutes, shadow;
    public final int smallMinutesAlign;          // 2 top, 0 center, 1 bottom
    public final boolean showSeconds, secondsCentered;
    public final int minSecSep;                  // 0 colon, 3 apostrophe, 1 space, 2 none
    public final int cHours, cMin, cSec, cAmPm, cDate, cAlarm, cBattery, cWeather, cIcon;
    public final boolean backplate, rounded;
    public final int backplateColor;
    /** Not final: WidgetUpdater shrinks them when the widget is too small for its content. */
    public float timeSp, dateSp;
    public final int hGravity, wideVGravity, vPaddingDp;
    public final boolean highlight;
    public final int weatherIcons;
    /** "Clock size": factor on the configured time size; maximal = grow until the widget is full. */
    public final float clockScale;
    public final boolean clockMax;
    /** Font effects (null = off) and the elements drawn with them; those are drawn by the app as bitmaps. */
    public final ch.gerhardt.yacw.widget.fx.FxParams fx;
    public final boolean fxHours, fxMinutes, fxAmPm, fxDate, fxAlarm, fxBattery, fxWeather;
    /** True if some content must be redrawn by the app every minute. */
    public final boolean ticks;

    public WidgetStyle(Context c, WidgetType type) {
        this.type = type;
        font = FontManager.current(c);
        systemFont = font.isSystem();
        fontEverywhere = Prefs.bool(c, Prefs.FONT_EVERYWHERE, false);
        int tf = Prefs.intStr(c, Prefs.TIME_FORMAT, 0);
        is24 = tf == 0 ? DateFormat.is24HourFormat(c) : tf == 2;
        showAmPm = !is24 && Prefs.bool(c, Prefs.SHOW_AMPM, true);
        leadingZero = Prefs.bool(c, Prefs.LEADING_ZERO, false);
        ampmInDate = Prefs.intStr(c, Prefs.AMPM_POS, 1) == 1;

        fx = ch.gerhardt.yacw.widget.fx.FxParams.load(c);
        boolean on = fx != null;
        fxHours = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_HOURS);
        fxMinutes = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_MIN);
        fxAmPm = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_AMPM);
        fxDate = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_DATE);
        fxAlarm = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_ALARM);
        fxBattery = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_BATTERY);
        fxWeather = on && el(c, ch.gerhardt.yacw.widget.fx.FxParams.EL_WEATHER);
        boolean fxTime = fxHours || fxMinutes || (fxAmPm && showAmPm && !ampmInDate);
        bitmapTime = !systemFont || Prefs.intStr(c, Prefs.DISPLAY_METHOD, 0) == 2 || fxTime;
        bitmapTexts = bitmapTime && fontEverywhere && !systemFont;
        ticks = bitmapTime || fxDate;
        amCapital = Prefs.bool(c, Prefs.AM_CAPITAL, false);
        boldHours = Prefs.bool(c, Prefs.BOLD_HOURS, false);
        boldMinutes = Prefs.bool(c, Prefs.BOLD_MINUTES, false);
        showColon = Prefs.bool(c, Prefs.SHOW_COLON, true);
        boldColon = Prefs.bool(c, Prefs.BOLD_COLON, false);
        smallMinutes = Prefs.bool(c, Prefs.SMALL_MINUTES, false) && type != WidgetType.TALL;
        smallMinutesAlign = Prefs.intStr(c, Prefs.SMALL_MINUTES_ALIGN, 0);
        // dynamic (wallpaper) colors are dark-on-light, so they are drawn without shadow
        boolean dynColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Prefs.intStr(c, Prefs.M3_COLORS, 0) == 1;
        shadow = Prefs.bool(c, Prefs.TEXT_SHADOW, true) && !dynColors;
        showSeconds = Prefs.bool(c, Prefs.SHOW_SECONDS, false) && !bitmapTime && type != WidgetType.TALL;
        secondsCentered = Prefs.intStr(c, Prefs.SECONDS_ALIGN, 0) == 1;
        minSecSep = Prefs.intStr(c, Prefs.MIN_SEC_SEP, 0);

        int transparency = Prefs.integer(c, Prefs.TEXT_OPACITY, 0);
        int alpha = Math.round(255 * (100 - Math.min(90, transparency)) / 100f);
        boolean dyn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Prefs.intStr(c, Prefs.M3_COLORS, 0) == 1;
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int bp = Prefs.integer(c, Prefs.BACKPLATE_COLOR, Prefs.DEF_BACKPLATE);
        if (dyn) {
            int text = c.getColor(night ? android.R.color.system_accent1_100 : android.R.color.system_accent1_700);
            int plate = c.getColor(night ? android.R.color.system_neutral1_900 : android.R.color.system_accent2_10);
            cHours = cMin = cSec = cAmPm = cDate = cAlarm = cBattery = cWeather = withAlpha(text, alpha);
            backplateColor = (Color.alpha(bp) << 24) | (plate & 0xFFFFFF);
        } else {
            int h = Prefs.integer(c, Prefs.COLOR_HOURS, Prefs.DEF_COLOR);
            boolean single = Prefs.bool(c, Prefs.SINGLE_COLOR, false);
            cHours = withAlpha(h, alpha);
            cMin = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_MIN, Prefs.DEF_COLOR), alpha);
            cSec = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_SEC, Prefs.DEF_COLOR), alpha);
            cAmPm = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_AMPM, Prefs.DEF_COLOR), alpha);
            cDate = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_DATE, Prefs.DEF_COLOR), alpha);
            cAlarm = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_ALARM, Prefs.DEF_COLOR), alpha);
            cBattery = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_BATTERY, Prefs.DEF_COLOR), alpha);
            cWeather = withAlpha(single ? h : Prefs.integer(c, Prefs.COLOR_WEATHER, Prefs.DEF_COLOR), alpha);
            backplateColor = bp;
        }
        cIcon = cWeather;
        backplate = Prefs.bool(c, Prefs.SHOW_BACKPLATE, true);
        rounded = Prefs.bool(c, Prefs.BACKPLATE_ROUNDED, true);

        switch (type) {
            case BIG: timeSp = Prefs.integer(c, Prefs.BW_TIME, 100); dateSp = Prefs.integer(c, Prefs.BW_DATE, 19); break;
            case TALL: timeSp = Prefs.integer(c, Prefs.TW_TIME, 85); dateSp = Prefs.integer(c, Prefs.TW_DATE, 13); break;
            default: timeSp = Prefs.integer(c, Prefs.SW_TIME, 50); dateSp = Prefs.integer(c, Prefs.SW_DATE, 13);
        }
        hGravity = Prefs.intStr(c, Prefs.H_ALIGN, 1);
        int va = Prefs.intStr(c, Prefs.WIDE_V_ALIGN, 2);
        wideVGravity = va == 2 ? android.view.Gravity.TOP : va == 1 ? android.view.Gravity.BOTTOM : android.view.Gravity.CENTER_VERTICAL;
        vPaddingDp = Prefs.integer(c, Prefs.ITEM_V_PADDING, 0);
        highlight = Prefs.bool(c, Prefs.HIGHLIGHT_TAP, true);
        weatherIcons = Prefs.intStr(c, Prefs.WEATHER_ICONS, 1);
        int cs = Prefs.intStr(c, Prefs.CLOCK_SIZE, 1);
        clockMax = cs >= 4;
        clockScale = cs <= 0 ? 0.8f : cs == 2 ? 1.25f : cs == 3 ? 1.5f : 1f;
    }

    private static boolean el(Context c, String key) {
        return Prefs.bool(c, key, (Boolean) ch.gerhardt.yacw.widget.fx.FxParams.DEF.get(key));
    }

    static int withAlpha(int color, int alpha) {
        return (Color.alpha(color) * alpha / 255 << 24) | (color & 0xFFFFFF);
    }

    /** Pattern for the hours, honouring 12/24 h and the leading-zero option. */
    public String hourPattern() {
        if (is24) return leadingZero ? "HH" : "H";
        return leadingZero ? "hh" : "h";
    }

    public String secSeparator() {
        switch (minSecSep) {
            case 3: return "'";
            case 1: return " ";
            case 2: return "";
            default: return ":";
        }
    }
}
