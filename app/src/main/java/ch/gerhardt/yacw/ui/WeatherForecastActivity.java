package ch.gerhardt.yacw.ui;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.weather.Units;
import ch.gerhardt.yacw.weather.Weather;
import ch.gerhardt.yacw.weather.WeatherData;
import ch.gerhardt.yacw.weather.WeatherIcons;
import ch.gerhardt.yacw.weather.WeatherRepository;

/** Weather forecast window (opened by a weather tap or the notification). */
public class WeatherForecastActivity extends AppCompatActivity implements SharedPreferences.OnSharedPreferenceChangeListener {
    private int widgetId;
    private LinearLayout content;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe;
    private int fg, fg2;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        widgetId = getIntent().getIntExtra(MainActivity.EXTRA_WIDGET_ID, 0);
        fg = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, 0xFF000000);
        fg2 = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF444444);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Dialogs.dp(this, 28));
        int surface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, 0xFFFFFFFF);
        if (Prefs.bool(this, Prefs.SEMI_TRANSPARENT_FORECAST, false)) surface = (surface & 0xFFFFFF) | 0xD0000000;
        bg.setColor(surface);
        outer.setBackground(bg);
        // pull down at the top of the window to refresh the weather (replaces the former refresh button)
        swipe = new androidx.swiperefreshlayout.widget.SwipeRefreshLayout(this);
        swipe.setColorSchemeColors(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, 0xFF3F51B5));
        swipe.setProgressBackgroundColorSchemeColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurfaceContainerHighest, 0xFFFFFFFF));
        swipe.setOnRefreshListener(this::refresh);
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Dialogs.dp(this, 20);
        content.setPadding(p, p / 2, p, p);
        sv.addView(content);
        swipe.addView(sv);
        outer.addView(swipe);
        setContentView(outer);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Prefs.get(this).registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (key != null && key.startsWith("weather")) render();
    }

    private TextView text(ViewGroup parent, CharSequence t, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(v);
        return v;
    }

    /**
     * Precipitation probability with a blue drop in front. The drop is an icon, not the 💧 emoji: emoji are measured
     * narrower than they are drawn, which cut off the "%" in the hourly columns at large font sizes.
     */
    private TextView pop(ViewGroup parent, double pop, float sp, int color) {
        TextView v = text(parent, Units.percent(pop), sp, color, false);
        android.graphics.drawable.Drawable d = androidx.core.content.ContextCompat.getDrawable(this, R.drawable.ic_water_drop).mutate();
        d.setTint(0xFF4FA8E8);
        int sz = Math.round(v.getTextSize());
        d.setBounds(0, 0, sz, sz);
        v.setCompoundDrawablesRelative(d, null, null, null);
        v.setCompoundDrawablePadding(Dialogs.dp(this, 1));
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    private static void natural(TextView v) {
        v.setSingleLine();
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private ImageView icon(ViewGroup parent, android.graphics.Bitmap b, int sizeDp) {
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(b);
        parent.addView(iv, new LinearLayout.LayoutParams(Dialogs.dp(this, sizeDp), Dialogs.dp(this, sizeDp)));
        return iv;
    }

    private void refresh() {
        swipe.setRefreshing(true);
        new Thread(() -> {
            WeatherRepository.refresh(getApplicationContext(), true);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                swipe.setRefreshing(false);
                render();
            });
        }).start();
    }

    private void render() {
        content.removeAllViews();
        WeatherData w = WeatherRepository.forWidget(this, widgetId);
        int style = Prefs.intStr(this, Prefs.WEATHER_ICONS, 1);
        // header: location, update time, buttons
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (Prefs.bool(this, Prefs.FORECAST_UNITS_BUTTON, true)) {
            MaterialButton u = new MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
            u.setText(R.string.units);
            u.setOnClickListener(v -> Dialogs.units(this));
            head.addView(u);
        }
        content.addView(head);
        if (w == null) {
            Weather.Loc l = WeatherRepository.primaryLocation(this);
            text(ht, l == null ? "" : l.name, 20, fg, true);
            String err = Prefs.str(this, WeatherRepository.LAST_ERROR, "");
            text(content, err.isEmpty() ? getString(R.string.weather_no_data) : getString(R.string.weather_error, err), 16, fg, false);
            return;
        }
        TimeZone tz = TimeZone.getTimeZone(w.tz.isEmpty() ? TimeZone.getDefault().getID() : w.tz);
        text(ht, w.place, 20, fg, true);
        text(ht, getString(R.string.weather_updated, DateFormat.getTimeFormat(this).format(new Date(w.fetchedAt))), 13, fg2, false);

        // current
        LinearLayout cur = new LinearLayout(this);
        cur.setGravity(Gravity.CENTER_VERTICAL);
        cur.setPadding(0, Dialogs.dp(this, 8), 0, Dialogs.dp(this, 8));
        icon(cur, WeatherIcons.bitmap(this, w.cond, w.isDay, style, fg, Dialogs.dp(this, 72)), 72);
        LinearLayout ct = new LinearLayout(this);
        ct.setOrientation(LinearLayout.VERTICAL);
        ct.setPadding(Dialogs.dp(this, 16), 0, 0, 0);
        TextView temp = text(ct, Units.tempWithUnit(this, w.temp), 44, fg, false);
        temp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        text(ct, getString(w.cond.text), 17, fg, false);
        WeatherData.Day today = w.today();
        StringBuilder line = new StringBuilder();
        if (today != null) {
            String hi = "↑" + Units.temp(this, today.max), lo = "↓" + Units.temp(this, today.min);
            line.append(Prefs.bool(this, Prefs.INVERT_LOW_HIGH, false) ? lo + "  " + hi : hi + "  " + lo);
        }
        if (!Double.isNaN(w.feels)) line.append("   ").append(getString(R.string.weather_feels_like)).append(' ').append(Units.temp(this, w.feels));
        text(ct, line, 14, fg2, false);
        cur.addView(ct);
        content.addView(cur);

        // alerts
        if (!w.alerts.isEmpty() && Prefs.bool(this, Prefs.SWA_ICON, true)) {
            SimpleDateFormat af = new SimpleDateFormat("EEE HH:mm", Locale.getDefault());
            af.setTimeZone(tz);
            for (WeatherData.Alert a : w.alerts) {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                int p = Dialogs.dp(this, 12);
                card.setPadding(p, p, p, p);
                GradientDrawable cb = new GradientDrawable();
                cb.setCornerRadius(p);
                cb.setColor(getColor(R.color.warning_bar));
                card.setBackground(cb);
                text(card, "⚠ " + a.event, 16, 0xFF1C1B1F, true);
                if (!a.headline.isEmpty()) text(card, a.headline, 14, 0xFF1C1B1F, false);
                if (a.end > 0) text(card, getString(R.string.weather_alert_until, af.format(new Date(a.end))), 13, 0xFF1C1B1F, false);
                TextView desc = text(card, a.description, 13, 0xFF1C1B1F, false);
                desc.setMaxLines(4);
                card.setOnClickListener(v -> desc.setMaxLines(desc.getMaxLines() == 4 ? 200 : 4));
                if (!a.source.isEmpty()) text(card, a.source, 11, 0xFF1C1B1F, false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Dialogs.dp(this, 8);
                content.addView(card, lp);
            }
        }

        // details grid
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        java.text.DateFormat tf = DateFormat.getTimeFormat(this);
        tf.setTimeZone(tz);
        if (!Double.isNaN(w.wind)) detail(grid, R.drawable.ic_air, R.string.weather_wind, Units.wind(this, w.wind) + " " + Units.windDir(w.windDir), w.windDir);
        if (!Double.isNaN(w.humidity)) detail(grid, R.drawable.ic_humidity_percentage, R.string.weather_humidity, Units.percent(w.humidity), Double.NaN);
        if (!Double.isNaN(w.pressure)) detail(grid, R.drawable.ic_compress, R.string.weather_pressure, Units.pressure(this, w.pressure), Double.NaN);
        if (!Double.isNaN(w.pop)) detail(grid, R.drawable.ic_water_drop, R.string.weather_precip, Units.percent(w.pop), Double.NaN);
        if (w.sunrise > 0) detail(grid, R.drawable.ic_wb_twilight, R.string.weather_sunrise, tf.format(new Date(w.sunrise)), Double.NaN);
        if (w.sunset > 0) detail(grid, R.drawable.ic_wb_twilight, R.string.weather_sunset, tf.format(new Date(w.sunset)), Double.NaN);
        if (Prefs.bool(this, Prefs.SHOW_AQI, false) && w.aqi >= 0) {
            String[] cat = getResources().getStringArray(R.array.aqi_us_categories);
            detail(grid, R.drawable.ic_air, R.string.weather_aqi, w.aqi + " – " + cat[Weather.aqiCategory(w.aqi)], Double.NaN);
        }
        content.addView(grid);

        // hourly
        if (!w.hourly.isEmpty()) {
            text(content, getString(R.string.weather_hourly), 16, fg, true).setPadding(0, Dialogs.dp(this, 14), 0, Dialogs.dp(this, 4));
            HorizontalScrollView hs = new HorizontalScrollView(this);
            LinearLayout row = new LinearLayout(this);
            long now = System.currentTimeMillis();
            SimpleDateFormat hf = new SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(),
                    DateFormat.is24HourFormat(this) ? "Hm" : "ha"), Locale.getDefault());
            hf.setTimeZone(tz);
            for (WeatherData.Hour h : w.hourly) {
                if (h.time < now - 1800_000L) continue;
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                col.setPadding(Dialogs.dp(this, 8), 0, Dialogs.dp(this, 8), 0);
                TextView hl = text(col, hf.format(new Date(h.time)), 13, fg2, false);
                hl.setSingleLine();
                col.setMinimumWidth(Math.round(hl.getPaint().measureText(hl.getText().toString())) + Dialogs.dp(this, 20));
                icon(col, WeatherIcons.bitmap(this, h.cond, h.isDay, style, fg, Dialogs.dp(this, 30)), 30);
                // single lines in their natural width: the column grows to its widest text instead of cutting it
                // off (large font sizes); children of a vertical LinearLayout would otherwise be MATCH_PARENT, which
                // does not count for the column's width
                natural(text(col, Units.temp(this, h.temp), 15, fg, false));
                if (!Double.isNaN(h.pop)) natural(pop(col, h.pop, 11, fg2));
                if (!Double.isNaN(h.wind)) natural(text(col, Units.wind(this, h.wind), 11, fg2, false));
                row.addView(col);
            }
            hs.addView(row);
            content.addView(hs);
        }

        // daily
        if (!w.daily.isEmpty()) {
            text(content, getString(R.string.weather_daily), 16, fg, true).setPadding(0, Dialogs.dp(this, 14), 0, Dialogs.dp(this, 4));
            SimpleDateFormat df = new SimpleDateFormat("EEE d", Locale.getDefault());
            df.setTimeZone(tz);
            long start = Weather.localMidnight(System.currentTimeMillis(), tz);
            boolean inv = Prefs.bool(this, Prefs.INVERT_LOW_HIGH, false);
            for (WeatherData.Day d : w.daily) {
                if (d.time < start) continue;
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, Dialogs.dp(this, 4), 0, Dialogs.dp(this, 4));
                TextView dn = text(row, d.time == start ? getString(R.string.weather_today) : df.format(new Date(d.time + 12 * 3600_000L)), 15, fg, false);
                dn.setLayoutParams(new LinearLayout.LayoutParams(Dialogs.dp(this, 72), ViewGroup.LayoutParams.WRAP_CONTENT));
                icon(row, WeatherIcons.bitmap(this, d.cond, true, style, fg, Dialogs.dp(this, 28)), 28);
                TextView cn = text(row, "  " + getString(d.cond.text), 14, fg2, false);
                cn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                cn.setSingleLine();
                if (!Double.isNaN(d.pop)) pop(row, d.pop, 12, fg2).setPadding(0, 0, Dialogs.dp(this, 8), 0);
                String hi = Units.temp(this, d.max), lo = Units.temp(this, d.min);
                text(row, inv ? lo + " / " + hi : hi + " / " + lo, 15, fg, false);
                content.addView(row);
            }
        }

        // attribution + website
        TextView by = text(content, getString(R.string.weather_data_by, w.providerName), 12, fg2, false);
        by.setPadding(0, Dialogs.dp(this, 14), 0, 0);
        MaterialButton site = new MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
        site.setText(getString(R.string.forecast_continue_to_website, w.providerName));
        site.setOnClickListener(v -> Dialogs.browse(this, w.providerUrl));
        content.addView(site);
    }

    private void detail(LinearLayout grid, int iconRes, int label, String value, double rotate) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Dialogs.dp(this, 3), 0, Dialogs.dp(this, 3));
        ImageView iv = icon(row, WeatherIcons.tinted(this, Double.isNaN(rotate) ? iconRes : R.drawable.ic_navigation, fg2, Dialogs.dp(this, 20)), 20);
        if (!Double.isNaN(rotate)) iv.setRotation((float) rotate + 180f);
        TextView l = text(row, "  " + getString(label), 15, fg2, false);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(row, value, 15, fg, false);
        grid.addView(row);
    }
}
