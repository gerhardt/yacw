package ch.gerhardt.yacw.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.view.View;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.weather.LocationHelper;
import ch.gerhardt.yacw.weather.WeatherJobService;
import ch.gerhardt.yacw.widget.TickScheduler;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/**
 * Main screen: a toolbar with the full app name, a section tab bar, an optional hint card and ONE long settings
 * page with a section per topic. The tab bar follows the scroll position and jumps to a section when tapped; it is not
 * a pager. There is deliberately no widget preview.
 */
public class MainActivity extends BaseActivity implements SharedPreferences.OnSharedPreferenceChangeListener {
    public static final String EXTRA_WIDGET_ID = "widgetId";
    public static final String EXTRA_TAB = "tab";

    /** Sections of the settings page, in order (index = "tab" number used by older call sites). */
    static final int[] TABS = {R.xml.prefs_general, R.xml.prefs_font, SettingsFragment.FX, R.xml.prefs_weather, R.xml.prefs_tap, R.xml.prefs_help};
    static final int[] TAB_TITLES = {R.string.pref_section_general, R.string.pref_section_fontSettings, R.string.fx_title, R.string.pref_section_weather,
            R.string.pref_section_taps, R.string.pref_section_help};
    static final int[] TAB_ICONS = {R.drawable.ic_settings, R.drawable.ic_font_download, R.drawable.ic_auto_awesome, R.drawable.ic_partly_cloudy_day,
            R.drawable.ic_touch_app, R.drawable.ic_info};
    public static final int TAB_TAPS = 4;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean widgetsDirty;
    private TabLayout tabs;
    /** True while the tab bar is changed from code (scroll position), so the change does not jump the list. */
    private boolean syncingTabs;

    private final Runnable applyChanges = () -> {
        if (widgetsDirty) {
            widgetsDirty = false;
            WidgetUpdater.updateAllAsync(this);
        }
        refreshWarning();
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);
        View root = findViewById(R.id.main_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, ins) -> {
            Insets i = ins.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            findViewById(R.id.toolbar).setPadding(i.left, i.top, i.right, 0);
            findViewById(R.id.section_tabs).setPadding(i.left, 0, i.right, 0);
            findViewById(R.id.settings_container).setPadding(i.left, 0, i.right, 0);
            View list = settings() == null ? null : settings().getListView();
            if (list != null) {
                list.setPadding(0, 0, 0, i.bottom);
                ((androidx.recyclerview.widget.RecyclerView) list).setClipToPadding(false);
            }
            return ins;
        });
        setupTabs();
        if (b == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.settings_container, SettingsFragment.newInstance(SettingsFragment.ALL), "all").commitNow();
        }
        handleIntent(getIntent());
        if (!Prefs.bool(this, Prefs.FIRST_RUN_DONE, false)) {
            startActivity(new Intent(this, TutorialActivity.class));
        }
    }

    private SettingsFragment settings() {
        return (SettingsFragment) getSupportFragmentManager().findFragmentByTag("all");
    }

    // ------------------------------------------------------------------ section tabs
    /** Tab i is section i of {@link #TABS}. */
    private void setupTabs() {
        tabs = findViewById(R.id.section_tabs);
        for (int i = 0; i < TABS.length; i++) tabs.addTab(tabs.newTab().setText(TAB_TITLES[i]).setIcon(TAB_ICONS[i]));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab t) {
                if (!syncingTabs) showTab(t.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab t) {}

            @Override
            public void onTabReselected(TabLayout.Tab t) {
                if (!syncingTabs) showTab(t.getPosition());
            }
        });
    }

    /** Called by the settings page: highlights the section at the top of the list. */
    void onSectionVisible(int section) {
        TabLayout.Tab t = tabs == null ? null : tabs.getTabAt(section);
        if (t == null || t.isSelected()) return;
        syncingTabs = true;
        tabs.selectTab(t);
        syncingTabs = false;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent i) {
        int tab = i.getIntExtra(EXTRA_TAB, -1);
        if (tab >= 0) handler.post(() -> showTab(tab));
    }

    /** Scrolls the settings page to a section and selects its tab. */
    public void showTab(int tab) {
        SettingsFragment f = settings();
        if (f != null) f.scrollToSection(tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Prefs.get(this).registerOnSharedPreferenceChangeListener(this);
        refreshWarning();
        TickScheduler.ensure(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(this);
        if (widgetsDirty) {
            widgetsDirty = false;
            WidgetUpdater.updateAllAsync(this);
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (key == null) return;
        widgetsDirty = true;
        if (key.equals(Prefs.APP_THEME)) {
            ch.gerhardt.yacw.App.applyTheme(this);
        }
        if (key.equals(Prefs.WEATHER_SOURCE) || key.equals(Prefs.LOCATION_TYPE) || key.equals(Prefs.CITY_LAT)
                || key.equals(Prefs.SHOW_AQI) || key.equals(Prefs.FW_AQI) || key.startsWith(Prefs.API_KEY_PREFIX)
                || (key.equals(Prefs.SHOW_WEATHER) && sp.getBoolean(key, true))) {
            WeatherJobService.refreshNow(this, true);
        }
        if (key.equals(Prefs.WEATHER_INTERVAL) || key.equals(Prefs.SHOW_WEATHER) || key.equals(Prefs.WEATHER_SOURCE)) {
            WeatherJobService.schedule(this);
        }
        if (key.equals(Prefs.WEATHER_SOURCE)) refreshWarning();
        if (key.startsWith("weatherNotification") || key.equals(Prefs.WN_ENABLED)) {
            new Thread(() -> {
                ch.gerhardt.yacw.weather.WeatherData w = ch.gerhardt.yacw.weather.WeatherRepository.load(this, "primary");
                if (w != null) ch.gerhardt.yacw.weather.WeatherNotifier.show(this, w);
                else ch.gerhardt.yacw.weather.WeatherNotifier.cancel(this);
            }).start();
        }
        if (key.equals(Prefs.TIME_SYNC) || key.equals(Prefs.BATTERY_SYNC) || key.equals(Prefs.TIME_FONT)
                || key.equals(Prefs.DISPLAY_METHOD) || key.equals(Prefs.SHOW_BATTERY)) {
            TickScheduler.ensure(this);
        }
        handler.removeCallbacks(applyChanges);
        handler.postDelayed(applyChanges, 120);
    }

    @Override
    protected void onPermissionsChanged() {
        refreshWarning();
    }

    // ------------------------------------------------------------------ add widget
    /** Widgets are added from the home screen only; this explains how. */
    void explainAddWidget() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.add_widget_title)
                .setMessage(getString(R.string.add_widget_howto, getString(R.string.app_name)))
                .setPositiveButton(R.string.ok, null).show();
    }

    // ------------------------------------------------------------------ warning bar (one at a time, most important first)
    void refreshWarning() {
        View bar = findViewById(R.id.warning_bar);
        TextView text = findViewById(R.id.warning_text);
        MaterialButton btn = findViewById(R.id.warning_button);
        boolean weather = Prefs.bool(this, Prefs.SHOW_WEATHER, true) && WidgetUpdater.anyWidget(this);
        boolean auto = Prefs.intStr(this, Prefs.LOCATION_TYPE, 1) == 1 && !ch.gerhardt.yacw.weather.Breezy.selected(this);
        int msg = 0;
        Runnable action = null;
        int btnText = R.string.more_info;
        if (!WidgetUpdater.anyWidget(this)) {
            msg = R.string.warn_no_widget;
            action = this::explainAddWidget;
            btnText = R.string.add_widget_how;
        } else if (weather && auto && !LocationHelper.hasPermission(this)) {
            msg = R.string.warn_location_none;
            action = () -> Dialogs.locationRationale(this, false);
        } else if (weather && auto && !LocationHelper.hasBackgroundPermission(this)) {
            msg = R.string.warn_location_bg;
            action = () -> Dialogs.locationRationale(this, true);
        } else if (TickScheduler.needsTicks(this) && !TickScheduler.canExact(this) && !Prefs.bool(this, Prefs.TIME_SYNC, false)) {
            msg = R.string.warn_exact_alarm;
            action = () -> new MaterialAlertDialogBuilder(this).setMessage(R.string.exact_alarm_rationale)
                    .setPositiveButton(R.string.open_settings, (d, w) -> openExactAlarmSettings())
                    .setNegativeButton(R.string.cancel, null).show();
        } else if (Prefs.bool(this, Prefs.WN_ENABLED, false) && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            msg = R.string.warn_notifications;
            action = () -> requestNotifications(null);
        }
        if (msg == 0) {
            bar.setVisibility(View.GONE);
            return;
        }
        bar.setVisibility(View.VISIBLE);
        btn.setText(btnText);
        text.setText(Html.fromHtml(getString(msg), Html.FROM_HTML_MODE_LEGACY));
        Runnable a = action;
        btn.setOnClickListener(v -> a.run());
    }
}
