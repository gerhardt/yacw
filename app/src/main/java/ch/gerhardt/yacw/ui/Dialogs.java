package ch.gerhardt.yacw.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.text.Html;
import android.text.InputType;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import ch.gerhardt.yacw.BuildConfig;
import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.weather.Cond;
import ch.gerhardt.yacw.weather.Providers;
import ch.gerhardt.yacw.weather.WeatherIcons;

/** The custom dialogs behind the dlg_* preferences. */
public final class Dialogs {
    public static final String REPO = "https://github.com/gerhardt/yacw";

    private Dialogs() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static LinearLayout box(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(c, 24), dp(c, 8), dp(c, 24), 0);
        return l;
    }

    static MaterialSwitch sw(Context c, LinearLayout parent, int title, String key, boolean def) {
        MaterialSwitch s = new MaterialSwitch(c);
        s.setText(title);
        s.setTextSize(17);
        s.setThumbIconDrawable(c.getDrawable(R.drawable.switch_thumb_icon));
        s.setChecked(Prefs.bool(c, key, def));
        s.setMinHeight(dp(c, 56));
        s.setOnCheckedChangeListener((b, v) -> Prefs.get(c).edit().putBoolean(key, v).apply());
        parent.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    static void radio(Context c, CharSequence title, String[] entries, int checked, java.util.function.IntConsumer r) {
        new MaterialAlertDialogBuilder(c).setTitle(title)
                .setSingleChoiceItems(entries, checked, (d, w) -> {
                    r.accept(w);
                    d.dismiss();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    // ------------------------------------------------------------------ dispatch
    public static void open(SettingsFragment f, String key) {
        Context c = f.requireContext();
        BaseActivity a = f.base();
        if (key.startsWith("dlg_fx")) {
            FxScreen.click(f, key);
            return;
        }
        switch (key) {
            case "dlg_widgetElements": widgetElements(a); break;
            case "dlg_m3colors": m3(c); break;
            case "dlg_timeFormat": timeFormat(c); break;
            case "dlg_alignment": SubSettingsActivity.open(c, R.xml.prefs_align, R.string.pref_widget_alignment, true); break;
            case "dlg_timeFont": FontDialog.show(a); break;
            case "dlg_textColors": textColors(c); break;
            case "dlg_size_small": fontSize(c, R.string.pref_smallWTStitle, Prefs.SW_TIME, 15, 50, 50, Prefs.SW_DATE, 10, 20, 13); break;
            case "dlg_size_big": fontSize(c, R.string.pref_bigWTStitle, Prefs.BW_TIME, 30, 128, 100, Prefs.BW_DATE, 10, 25, 19); break;
            case "dlg_size_tall": fontSize(c, R.string.pref_tallWTStitle, Prefs.TW_TIME, 34, 128, 85, Prefs.TW_DATE, 10, 25, 13); break;
            case "dlg_forecastWidget": SubSettingsActivity.open(c, R.xml.prefs_forecast_widget, R.string.pref_weather_forecast_widget_settings, true); break;
            case "dlg_units": units(c); break;
            case "dlg_weatherIcons": weatherIcons(c); break;
            case "dlg_weatherNotifications": SubSettingsActivity.open(c, R.xml.prefs_weather_notifications, R.string.pref_weather_notifications, false); break;
            case "dlg_severeNotifications": SubSettingsActivity.open(c, R.xml.prefs_weather_severe, R.string.pref_weather_notifications_severe_weather, false); break;
            case "dlg_alarmApp": AppListActivity.pickApp(f, Prefs.ALARM_APP, c.getString(R.string.app_default_clock)); break;
            case "dlg_calendarApp": AppListActivity.pickApp(f, Prefs.CALENDAR_APP, c.getString(R.string.app_default_calendar)); break;
            case "dlg_weatherApp": AppListActivity.pickApp(f, Prefs.WEATHER_APP, c.getString(R.string.none)); break;
            case "dlg_backup": f.base().backup(); break;
            case "dlg_restore": f.base().restore(); break;
            case "dlg_about": about(c); break;
            case "dlg_help": c.startActivity(new Intent(c, TutorialActivity.class)); break;
            case "dlg_email": browse(c, REPO + "/issues"); break;
            case "dlg_privacy": privacy(c); break;
            case "dlg_rate": browse(c, REPO); break;
            case "dlg_licenses": licenses(c); break;
        }
    }

    public static void browse(Context c, String url) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(c, url, Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------------ General
    static void widgetElements(BaseActivity a) {
        LinearLayout l = box(a);
        sw(a, l, R.string.pref_showDateTitle, Prefs.SHOW_DATE, true);
        sw(a, l, R.string.pref_showAlarmTitle, Prefs.SHOW_ALARM, true);
        sw(a, l, R.string.pref_showRemindersTitle, Prefs.SHOW_REMINDERS, true);
        sw(a, l, R.string.pref_showBatteryTitle, Prefs.SHOW_BATTERY, false);
        sw(a, l, R.string.pref_showWeatherTitle, Prefs.SHOW_WEATHER, true);
        sw(a, l, R.string.pref_showBackplateTitle, Prefs.SHOW_BACKPLATE, true);
        View div = new View(a);
        div.setBackgroundColor(0x33888888);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1));
        dlp.topMargin = dp(a, 12);
        l.addView(div, dlp);
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER);
        androidx.appcompat.app.AlertDialog[] dlg = new androidx.appcompat.app.AlertDialog[1];
        int[][] buttons = {{R.string.sub_seconds, 0}, {R.string.pref_section_taps, 2}};
        for (int[] b : buttons) {
            MaterialButton mb = new MaterialButton(a, null, androidx.appcompat.R.attr.borderlessButtonStyle);
            mb.setText(b[0]);
            mb.setTextSize(15);
            mb.setMaxLines(1);
            mb.setPadding(0, 0, 0, 0);
            mb.setOnClickListener(v -> {
                if (b[1] == 0) SubSettingsActivity.open(a, R.xml.prefs_seconds, R.string.pref_section_seconds, true);
                else if (a instanceof MainActivity) ((MainActivity) a).showTab(MainActivity.TAB_TAPS);
                if (dlg[0] != null) dlg[0].dismiss();
            });
            row.addView(mb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        l.addView(row);
        View div2 = new View(a);
        div2.setBackgroundColor(0x33888888);
        l.addView(div2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        ScrollView sv = new ScrollView(a);
        sv.addView(l);
        dlg[0] = new MaterialAlertDialogBuilder(a).setTitle(R.string.pref_widget_elements_title).setView(sv)
                .setPositiveButton(R.string.ok, null).show();
    }

    static void m3(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            new MaterialAlertDialogBuilder(c).setTitle(R.string.pref_wallpaperColors)
                    .setMessage(R.string.pref_wallpaperColorsUnsupported).setPositiveButton(R.string.ok, null).show();
            return;
        }
        LinearLayout l = box(c);
        RadioGroup g = new RadioGroup(c);
        int cur = Prefs.intStr(c, Prefs.M3_COLORS, 0);
        int[] labels = {R.string.m3_off, R.string.m3_on};
        for (int i = 0; i < 2; i++) {
            RadioButton rb = new RadioButton(c);
            rb.setText(labels[i]);
            rb.setTextSize(17);
            rb.setId(View.generateViewId());
            rb.setMinHeight(dp(c, 52));
            int v = i;
            rb.setOnClickListener(x -> Prefs.get(c).edit().putString(Prefs.M3_COLORS, Integer.toString(v)).apply());
            g.addView(rb);
            if (i == cur) rb.setChecked(true);
        }
        l.addView(g);
        sw(c, l, R.string.pref_showBackplateTitle, Prefs.SHOW_BACKPLATE, true);
        sw(c, l, R.string.pref_showTextShadowTitle, Prefs.TEXT_SHADOW, true);
        MaterialButton bp = new MaterialButton(c);
        bp.setText(R.string.pref_backplateTransparency);
        bp.setOnClickListener(v -> {
            int def = Prefs.DEF_BACKPLATE;
            ColorPickerDialog.show(c, c.getString(R.string.pref_colorBackplateTitle), Prefs.integer(c, Prefs.BACKPLATE_COLOR, def), def, true,
                    col -> Prefs.get(c).edit().putInt(Prefs.BACKPLATE_COLOR, col).apply());
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(c, 8);
        l.addView(bp, blp);
        LinearLayout noteRow = new LinearLayout(c);
        noteRow.setPadding(0, dp(c, 12), 0, 0);
        ImageView ic = new ImageView(c);
        ic.setImageResource(R.drawable.ic_info);
        ic.setColorFilter(com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF444444));
        noteRow.addView(ic, new LinearLayout.LayoutParams(dp(c, 20), dp(c, 20)));
        TextView note = new TextView(c);
        note.setText(Html.fromHtml(c.getString(R.string.pref_wallpaperColorsNote), Html.FROM_HTML_MODE_LEGACY));
        note.setPadding(dp(c, 10), 0, 0, 0);
        noteRow.addView(note);
        l.addView(noteRow);
        new MaterialAlertDialogBuilder(c).setTitle(R.string.pref_wallpaperColors).setView(l).setPositiveButton(R.string.ok, null).show();
    }

    static void timeFormat(Context c) {
        LinearLayout l = box(c);
        RadioGroup g = new RadioGroup(c);
        String[] e = c.getResources().getStringArray(R.array.timeFormats);
        int cur = Prefs.intStr(c, Prefs.TIME_FORMAT, 0);
        for (int i = 0; i < e.length; i++) {
            RadioButton rb = new RadioButton(c);
            rb.setText(e[i]);
            rb.setTextSize(17);
            rb.setId(View.generateViewId());
            rb.setMinHeight(dp(c, 52));
            int v = i;
            rb.setOnClickListener(x -> Prefs.get(c).edit().putString(Prefs.TIME_FORMAT, Integer.toString(v)).apply());
            g.addView(rb);
            if (i == cur) rb.setChecked(true);
        }
        l.addView(g);
        sw(c, l, R.string.pref_showAmPm, Prefs.SHOW_AMPM, true);
        sw(c, l, R.string.pref_showLeadingZero, Prefs.LEADING_ZERO, false);
        new MaterialAlertDialogBuilder(c).setTitle(R.string.pref_timeFormatTitle).setView(l).setPositiveButton(R.string.ok, null).show();
    }

    // ------------------------------------------------------------------ Font
    static void fontSize(Context c, int title, String kt, int tMin, int tMax, int tDef, String kd, int dMin, int dMax, int dDef) {
        LinearLayout l = box(c);
        Slider st = slider(c, l, R.string.fnt_size_time, tMin, tMax, Prefs.integer(c, kt, tDef));
        Slider sd = slider(c, l, R.string.fnt_size_date, dMin, dMax, Prefs.integer(c, kd, dDef));
        new MaterialAlertDialogBuilder(c).setTitle(title).setView(l)
                .setPositiveButton(R.string.ok, (d, w) -> Prefs.get(c).edit().putInt(kt, (int) st.getValue()).putInt(kd, (int) sd.getValue()).apply())
                .setNeutralButton(R.string.use_defaults, (d, w) -> Prefs.get(c).edit().putInt(kt, tDef).putInt(kd, dDef).apply())
                .setNegativeButton(R.string.cancel, null).show();
    }

    static Slider slider(Context c, LinearLayout l, int label, int min, int max, int val) {
        TextView t = new TextView(c);
        t.setTextSize(16);
        t.setPadding(0, dp(c, 12), 0, 0);
        l.addView(t);
        Slider s = new Slider(c);
        s.setValueFrom(min);
        s.setValueTo(max);
        s.setStepSize(1);
        s.setValue(Math.max(min, Math.min(max, val)));
        String name = c.getString(label);
        t.setText(name + ": " + (int) s.getValue());
        s.addOnChangeListener((x, v, u) -> t.setText(name + ": " + (int) v));
        l.addView(s);
        return s;
    }

    // ------------------------------------------------------------------ Weather
    /** Units: one segmented row per unit; changes apply immediately. */
    static void units(Context c) {
        LinearLayout l = box(c);
        l.setPadding(dp(c, 24), dp(c, 20), dp(c, 24), 0);
        segmented(c, l, R.string.weather_unit_temperature, R.array.weatherTempFormats, R.array.weatherTempFormats_values, Prefs.UNIT_TEMP);
        segmented(c, l, R.string.weather_unit_wind_speed, R.array.weatherWindSpeedFormats, R.array.weatherWindSpeedFormats_values, Prefs.UNIT_WIND);
        segmented(c, l, R.string.weather_unit_air_pressure, R.array.weatherAirPressureFormats, R.array.weatherAirPressureFormats_values, Prefs.UNIT_PRESSURE);
        segmented(c, l, R.string.weather_unit_precipitation, R.array.weatherPrecipitationFormats, R.array.weatherPrecipitationFormats_values, Prefs.UNIT_PRECIP);
        new MaterialAlertDialogBuilder(c).setView(l).setPositiveButton(R.string.ok, null).show();
    }

    private static void segmented(Context c, LinearLayout l, int label, int entries, int values, String key) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(18);
        t.setTextColor(com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, 0xFF000000));
        t.setPadding(0, dp(c, 8), 0, dp(c, 4));
        l.addView(t);
        LinearLayout row = new LinearLayout(c);
        String[] e = c.getResources().getStringArray(entries), v = c.getResources().getStringArray(values);
        int primary = com.google.android.material.color.MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, 0xFF4A5C92);
        int onPrimary = com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimary, 0xFFFFFFFF);
        int fg = com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, 0xFF000000);
        TextView[] cells = new TextView[e.length];
        Runnable paint = () -> {
            String cur = Prefs.str(c, key, v[0]);
            for (int i = 0; i < cells.length; i++) {
                boolean sel = v[i].equals(cur);
                cells[i].setBackgroundColor(sel ? primary : 0);
                cells[i].setTextColor(sel ? onPrimary : fg);
            }
        };
        for (int i = 0; i < e.length; i++) {
            TextView b = new TextView(c);
            b.setText(e[i]);
            b.setGravity(Gravity.CENTER);
            b.setTextSize(14);
            b.setSingleLine();
            b.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
            int idx = i;
            b.setOnClickListener(x -> {
                Prefs.get(c).edit().putString(key, v[idx]).apply();
                paint.run();
            });
            cells[i] = b;
            row.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        paint.run();
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        l.addView(hs);
    }

    // ------------------------------------------------------------------ Text colors dialog
    static void textColors(Context c) {
        LinearLayout l = box(c);
        ScrollView sv = new ScrollView(c);
        sv.addView(l);
        Object[][] rows = {{R.string.pref_colorHoursTitle, Prefs.COLOR_HOURS}, {R.string.pref_colorSingleTitle, Prefs.SINGLE_COLOR},
                {R.string.pref_colorMinutesTitle, Prefs.COLOR_MIN}, {R.string.pref_colorSecondsTitle, Prefs.COLOR_SEC},
                {R.string.pref_colorAmPmTitle, Prefs.COLOR_AMPM}, {R.string.pref_color2_date, Prefs.COLOR_DATE},
                {R.string.pref_color2_alarm, Prefs.COLOR_ALARM}, {R.string.pref_color2_battery, Prefs.COLOR_BATTERY},
                {R.string.pref_color2_weather, Prefs.COLOR_WEATHER}};
        Runnable[] build = new Runnable[1];
        build[0] = () -> {
            l.removeAllViews();
            boolean dyn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Prefs.intStr(c, Prefs.M3_COLORS, 0) == 1;
            int dynColor = new ch.gerhardt.yacw.widget.WidgetStyle(c, ch.gerhardt.yacw.widget.WidgetType.SMALL).cHours | 0xFF000000;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                LinearLayout r = row(c, l, c.getString(R.string.pref_wallpaperColors), c.getString(R.string.current_s,
                        c.getString(dyn ? R.string.m3_on : R.string.m3_off)));
                r.setOnClickListener(v -> {
                    Prefs.get(c).edit().putString(Prefs.M3_COLORS, dyn ? "0" : "1").apply();
                    build[0].run();
                });
            }
            boolean single = Prefs.bool(c, Prefs.SINGLE_COLOR, false);
            boolean fxOn = Prefs.bool(c, ch.gerhardt.yacw.widget.fx.FxParams.ON, false);
            if (fxOn) {
                TextView hint = new TextView(c);
                hint.setText(R.string.fx_textcolors_hint);
                hint.setTextSize(13);
                hint.setPadding(0, dp(c, 4), 0, dp(c, 4));
                l.addView(hint);
            }
            for (Object[] o : rows) {
                String key = (String) o[1];
                if (key.equals(Prefs.SINGLE_COLOR)) {
                    LinearLayout r = row(c, l, c.getString((Integer) o[0]), null);
                    TextView sum = new TextView(c);
                    sum.setText(c.getText(R.string.pref_colorSingleSummary));
                    sum.setTextSize(13);
                    ((LinearLayout) r.getChildAt(0)).addView(sum);
                    MaterialSwitch ms = new MaterialSwitch(c);
                    ms.setThumbIconDrawable(c.getDrawable(R.drawable.switch_thumb_icon));
                    ms.setChecked(single);
                    ms.setClickable(false);
                    r.addView(ms);
                    r.setOnClickListener(v -> {
                        Prefs.get(c).edit().putBoolean(Prefs.SINGLE_COLOR, !single).apply();
                        build[0].run();
                    });
                    continue;
                }
                int def = 0xFFFFFFFF;
                int col = dyn ? dynColor : Prefs.integer(c, key, def);
                LinearLayout r = row(c, l, c.getString((Integer) o[0]), null);
                String fxKey = fxElement(key);
                if (fxOn && fxKey != null) {
                    // "Effect": draw this element with the font effects
                    com.google.android.material.checkbox.MaterialCheckBox cb = new com.google.android.material.checkbox.MaterialCheckBox(c);
                    cb.setText(R.string.fx_short);
                    cb.setTextSize(13);
                    cb.setChecked(Prefs.bool(c, fxKey, (Boolean) ch.gerhardt.yacw.widget.fx.FxParams.DEF.get(fxKey)));
                    cb.setOnCheckedChangeListener((b, v) -> Prefs.get(c).edit().putBoolean(fxKey, v).apply());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMarginEnd(dp(c, 8));
                    r.addView(cb, lp);
                }
                ImageView sw = new ImageView(c);
                sw.setImageDrawable(ch.gerhardt.yacw.ui.pref.ColorPreference.swatch(c, col));
                r.addView(sw, new LinearLayout.LayoutParams(dp(c, 30), dp(c, 30)));
                boolean enabled = key.equals(Prefs.COLOR_HOURS) || !single;
                // dim the title and the swatch only: the effect box stays usable with "one colour for everything"
                if (fxOn && fxKey != null) {
                    r.getChildAt(0).setAlpha(enabled ? 1f : 0.4f);
                    sw.setAlpha(enabled ? 1f : 0.4f);
                } else {
                    r.setAlpha(enabled ? 1f : 0.4f);    // as before the font effects
                }
                r.setEnabled(enabled);
                r.setOnClickListener(v -> {
                    if (!enabled) return;
                    Runnable pick = () -> ColorPickerDialog.show(c, c.getString((Integer) o[0]), Prefs.integer(c, key, def), def, false, nc -> {
                        Prefs.get(c).edit().putInt(key, nc).apply();
                        build[0].run();
                    });
                    if (Prefs.intStr(c, Prefs.M3_COLORS, 0) == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        new MaterialAlertDialogBuilder(c).setMessage(R.string.color_dynamic_active)
                                .setPositiveButton(R.string.ok, (d, w) -> {
                                    Prefs.get(c).edit().putString(Prefs.M3_COLORS, "0").apply();
                                    build[0].run();
                                    pick.run();
                                })
                                .setNegativeButton(R.string.cancel, null).show();
                    } else {
                        pick.run();
                    }
                });
            }
        };
        build[0].run();
        new MaterialAlertDialogBuilder(c).setTitle(R.string.pref_textColorsTitle).setView(sv).setPositiveButton(R.string.ok, null).show();
    }

    /** The font-effect element switched in the Text colours dialog next to a colour (null: seconds, no effects). */
    private static String fxElement(String colorKey) {
        switch (colorKey) {
            case Prefs.COLOR_HOURS: return ch.gerhardt.yacw.widget.fx.FxParams.EL_HOURS;
            case Prefs.COLOR_MIN: return ch.gerhardt.yacw.widget.fx.FxParams.EL_MIN;
            case Prefs.COLOR_AMPM: return ch.gerhardt.yacw.widget.fx.FxParams.EL_AMPM;
            case Prefs.COLOR_DATE: return ch.gerhardt.yacw.widget.fx.FxParams.EL_DATE;
            case Prefs.COLOR_ALARM: return ch.gerhardt.yacw.widget.fx.FxParams.EL_ALARM;
            case Prefs.COLOR_BATTERY: return ch.gerhardt.yacw.widget.fx.FxParams.EL_BATTERY;
            case Prefs.COLOR_WEATHER: return ch.gerhardt.yacw.widget.fx.FxParams.EL_WEATHER;
            default: return null;
        }
    }

    private static LinearLayout row(Context c, LinearLayout parent, String title, String summary) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, 52));
        r.setBackgroundResource(R.drawable.tap_highlight);
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(16);
        t.setTextColor(com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, 0xFF000000));
        texts.addView(t);
        if (summary != null) {
            TextView s = new TextView(c);
            s.setText(summary);
            s.setTextSize(13);
            texts.addView(s);
        }
        r.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        parent.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    static void weatherIcons(Context c) {
        LinearLayout l = box(c);
        RadioGroup g = new RadioGroup(c);
        String[] e = c.getResources().getStringArray(R.array.weatherIconStyles);
        int cur = Prefs.intStr(c, Prefs.WEATHER_ICONS, 1);
        Cond[] sample = {Cond.CLEAR, Cond.PARTLY_CLOUDY, Cond.RAIN, Cond.SNOW, Cond.THUNDER};
        int fg = com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, 0xFF000000);
        for (int i = 0; i < e.length; i++) {
            RadioButton rb = new RadioButton(c);
            rb.setText(e[i]);
            rb.setTextSize(17);
            rb.setId(View.generateViewId());
            int v = i;
            rb.setOnClickListener(x -> Prefs.get(c).edit().putString(Prefs.WEATHER_ICONS, Integer.toString(v)).apply());
            g.addView(rb);
            if (i == cur) rb.setChecked(true);
            LinearLayout icons = new LinearLayout(c);
            icons.setPadding(dp(c, 32), 0, 0, dp(c, 10));
            for (Cond cd : sample) {
                ImageView iv = new ImageView(c);
                iv.setImageBitmap(WeatherIcons.bitmap(c, cd, true, i, fg, dp(c, 28)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 28), dp(c, 28));
                lp.rightMargin = dp(c, 10);
                icons.addView(iv, lp);
            }
            g.addView(icons);
        }
        l.addView(g);
        new MaterialAlertDialogBuilder(c).setTitle(R.string.pref_weatherIcons).setView(l).setPositiveButton(R.string.ok, null).show();
    }

    /** API key entry for providers that need one; {@code onSaved} runs if a non-empty key was stored. */
    public static void apiKey(SettingsFragment f, String id, Runnable onSaved) {
        Context c = f.requireContext();
        Providers.Provider p = Providers.get(id);
        LinearLayout l = box(c);
        TextView msg = new TextView(c);
        String text = "weathercom".equals(id) ? c.getString(R.string.api_key_msg_twc) : c.getString(R.string.api_key_msg, p.name(), p.keyUrl());
        msg.setText(text);
        android.text.util.Linkify.addLinks(msg, android.text.util.Linkify.WEB_URLS);
        msg.setMovementMethod(LinkMovementMethod.getInstance());
        l.addView(msg);
        EditText et = new EditText(c);
        et.setHint(R.string.api_key_hint);
        et.setSingleLine();
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.setText(Providers.apiKey(c, id));
        l.addView(et);
        new MaterialAlertDialogBuilder(c).setTitle(c.getString(R.string.api_key_title, p.name())).setView(l)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String k = et.getText().toString().trim();
                    Prefs.get(c).edit().putString(Prefs.API_KEY_PREFIX + id, k).apply();
                    if (!k.isEmpty() && onSaved != null) onSaved.run();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    /** How to let the Breezy Weather app send its weather; opens it when installed. */
    public static void breezy(Context c) {
        boolean has = ch.gerhardt.yacw.weather.Breezy.installed(c);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(c).setTitle(R.string.breezy_title)
                .setMessage(has ? R.string.breezy_setup : R.string.breezy_missing);
        if (has) {
            b.setPositiveButton(R.string.breezy_open, (d, w) -> {
                android.content.Intent i = c.getPackageManager().getLaunchIntentForPackage(ch.gerhardt.yacw.weather.Breezy.PACKAGE);
                if (i != null) c.startActivity(i);
            }).setNegativeButton(R.string.ok, null);
        } else {
            b.setPositiveButton(R.string.ok, null);
        }
        b.show();
    }

    /** A styled string resource with its "%1$s" replaced by the app's name, keeping the style (e.g. bold) on it. */
    static CharSequence withAppName(Context c, int res) {
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(c.getText(res));
        String key = "%1$s", name = c.getString(R.string.app_name);
        int i = b.toString().indexOf(key);
        if (i < 0) return b;
        int end = i + key.length();
        Object[] spans = b.getSpans(i, end, Object.class);
        int[][] where = new int[spans.length][];
        for (int k = 0; k < spans.length; k++) where[k] = new int[]{b.getSpanStart(spans[k]), b.getSpanEnd(spans[k]), b.getSpanFlags(spans[k])};
        b.replace(i, end, name);
        for (int k = 0; k < spans.length; k++) {
            int s0 = where[k][0], e0 = where[k][1];
            b.setSpan(spans[k], s0 <= i ? s0 : i, e0 >= end ? e0 - key.length() + name.length() : i + name.length(), where[k][2]);
        }
        return b;
    }

    public static void locationRationale(BaseActivity a, boolean background) {
        new MaterialAlertDialogBuilder(a).setTitle(R.string.location_rationale_title)
                .setMessage(background ? a.getText(R.string.location_bg_rationale) : withAppName(a, R.string.location_rationale))
                .setPositiveButton(R.string.allow, (d, w) -> {
                    if (background) a.requestBackgroundLocation(null);
                    else a.requestLocation(null);
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    // ------------------------------------------------------------------ About tab
    public static void about(Context c) {
        TextView t = new TextView(c);
        t.setText(Html.fromHtml(c.getString(R.string.about_text, c.getString(R.string.app_name_long), BuildConfig.VERSION_NAME)
                .replace("\n", "<br>"), Html.FROM_HTML_MODE_LEGACY));
        t.setPadding(dp(c, 24), dp(c, 16), dp(c, 24), 0);
        t.setTextSize(15);
        t.setMovementMethod(LinkMovementMethod.getInstance());
        ScrollView sv = new ScrollView(c);
        sv.addView(t);
        new MaterialAlertDialogBuilder(c).setIcon(R.mipmap.ic_launcher).setTitle(R.string.app_name).setView(sv)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton("GitHub", (d, w) -> browse(c, REPO)).show();
    }

    static void privacy(Context c) {
        TextView t = new TextView(c);
        t.setText(Html.fromHtml((c.getString(R.string.privacy_text) + "\n\n" + c.getString(R.string.privacy_app_permissions))
                .replace("\n", "<br>"), Html.FROM_HTML_MODE_LEGACY));
        t.setPadding(dp(c, 24), dp(c, 16), dp(c, 24), 0);
        t.setTextSize(15);
        android.text.util.Linkify.addLinks(t, android.text.util.Linkify.WEB_URLS);
        t.setMovementMethod(LinkMovementMethod.getInstance());
        ScrollView sv = new ScrollView(c);
        sv.addView(t);
        new MaterialAlertDialogBuilder(c).setTitle(R.string.consent_privacy_settings).setView(sv).setPositiveButton(R.string.ok, null).show();
    }

    static void licenses(Context c) {
        String txt = "<b>YACW Clock</b> – GNU General Public License v3.0<br>" + REPO + "<br><br>"
                + "<b>Bundled time fonts</b> – SIL Open Font License 1.1: Raleway, Josefin Sans, Exo 2, Open Sans, Montserrat, Quicksand, "
                + "Comfortaa, Poiret One, Teko, Bebas Neue, Cuprum, Orbitron, Share Tech Mono, Major Mono Display, Anonymous Pro, Cinzel, "
                + "Righteous, Lobster, Pacifico, Dancing Script (Google Fonts, fonts.google.com).<br><br>"
                + "<b>Icons</b> – Material Symbols, Apache License 2.0 (Google).<br><br>"
                + "<b>AndroidX, Material Components for Android</b> – Apache License 2.0.<br><br>"
                + "<b>Weather data</b><br>Open-Meteo (open-meteo.com) – CC BY 4.0<br>MeteoSwiss ICON-CH via Open-Meteo – CC BY 4.0<br>"
                + "MET Norway (api.met.no) – CC BY 4.0 / NLOD<br>OpenWeatherMap, Tomorrow.io, The Weather Company – per their API terms (your own key)<br>"
                + "Geocoding: Open-Meteo / GeoNames (CC BY 4.0), © OpenStreetMap contributors (ODbL) via Nominatim<br>"
                + "Severe weather: US National Weather Service (public domain), MeteoAlarm / EUMETNET";
        TextView t = new TextView(c);
        t.setText(Html.fromHtml(txt, Html.FROM_HTML_MODE_LEGACY));
        t.setPadding(dp(c, 24), dp(c, 16), dp(c, 24), 0);
        android.text.util.Linkify.addLinks(t, android.text.util.Linkify.WEB_URLS);
        t.setMovementMethod(LinkMovementMethod.getInstance());
        ScrollView sv = new ScrollView(c);
        sv.addView(t);
        new MaterialAlertDialogBuilder(c).setTitle(R.string.pref_licensesTitle).setView(sv).setPositiveButton(R.string.ok, null).show();
    }
}
