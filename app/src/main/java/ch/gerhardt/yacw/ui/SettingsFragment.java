package ch.gerhardt.yacw.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.fonts.FontManager;
import ch.gerhardt.yacw.weather.Providers;
import ch.gerhardt.yacw.weather.Units;
import ch.gerhardt.yacw.weather.Weather;
import ch.gerhardt.yacw.weather.WeatherRepository;
import ch.gerhardt.yacw.widget.DateFormats;
import ch.gerhardt.yacw.widget.TapActions;

/** One settings page (a tab of the main screen or a sub-screen). */
public class SettingsFragment extends PreferenceFragmentCompat implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String ARG_XML = "xml";
    /** Pseudo resource id: all sections of the main screen on one long page. */
    public static final int ALL = 0;
    /** Pseudo resource id: the "Font effects" section, built in code ({@link FxScreen}). */
    public static final int FX = -1;
    private int xml;
    /** After a jump to a section its tab stays selected until the user scrolls by hand (the last sections cannot reach the top). */
    private boolean pinned;

    /** Reports the section under the top of the list to the main screen's tab bar. */
    private final RecyclerView.OnScrollListener sectionSpy = new RecyclerView.OnScrollListener() {
        @Override
        public void onScrollStateChanged(@NonNull RecyclerView rv, int state) {
            if (state == RecyclerView.SCROLL_STATE_DRAGGING) pinned = false;
        }

        @Override
        public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
            if (!pinned) reportSection();
        }
    };

    public static SettingsFragment newInstance(int xml) {
        SettingsFragment f = new SettingsFragment();
        Bundle b = new Bundle();
        b.putInt(ARG_XML, xml);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle state, @Nullable String rootKey) {
        xml = requireArguments().getInt(ARG_XML);
        if (xml == ALL) buildAll();
        else setPreferencesFromResource(xml, rootKey);
        setup(getPreferenceScreen());
        refreshSummaries();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RecyclerView rv = getListView();
        rv.setClipToPadding(false);
        setDivider(null);
        if (xml == ALL) {
            rv.addOnScrollListener(sectionSpy);
            rv.post(this::reportSection);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        Prefs.get(requireContext()).registerOnSharedPreferenceChangeListener(this);
        refreshSummaries();
    }

    // ------------------------------------------------------------------ single long page
    /** Builds one screen with a large header per section; the section XMLs are inflated and their items moved below it. */
    private void buildAll() {
        android.content.Context c = requireContext();
        androidx.preference.PreferenceManager pm = getPreferenceManager();
        androidx.preference.PreferenceScreen root = pm.createPreferenceScreen(c);
        setPreferenceScreen(root);
        for (int i = 0; i < MainActivity.TABS.length; i++) {
            PreferenceCategory sec = section(root, "sec_" + i, getString(MainActivity.TAB_TITLES[i]), MainActivity.TAB_ICONS[i]);
            if (MainActivity.TABS[i] == FX) {
                FxScreen.build(this, sec);
                continue;
            }
            androidx.preference.PreferenceScreen tmp = pm.inflateFromResource(c, MainActivity.TABS[i], null);
            while (tmp.getPreferenceCount() > 0) {
                Preference p = tmp.getPreference(0);
                tmp.removePreference(p);
                // an inner category repeating the section title would be a duplicate header
                if (p instanceof PreferenceCategory && sec.getTitle() != null && p.getTitle() != null
                        && sec.getTitle().toString().equals(p.getTitle().toString())) p.setTitle(null);
                sec.addPreference(p);
            }
        }
    }

    private PreferenceCategory section(PreferenceGroup root, String key, String title, int icon) {
        PreferenceCategory cat = new PreferenceCategory(requireContext());
        cat.setKey(key);
        cat.setTitle(title);
        cat.setIcon(icon);
        cat.setLayoutResource(R.layout.pref_section_header);
        root.addPreference(cat);
        return cat;
    }

    /** Adapter position of a section header, or -1 if it is not shown. */
    private int sectionPosition(int index) {
        Preference p = findPreference("sec_" + index);
        RecyclerView.Adapter<?> a = getListView() == null ? null : getListView().getAdapter();
        if (p == null || !(a instanceof PreferenceGroup.PreferencePositionCallback)) return -1;
        return ((PreferenceGroup.PreferencePositionCallback) a).getPreferenceAdapterPosition(p);
    }

    /**
     * The current section is the last one whose header has reached a line 48 dp below the top of the list; at the
     * start of the list it is the first section, at the end the last one.
     */
    private void reportSection() {
        RecyclerView rv = getListView();
        if (rv == null || !(getActivity() instanceof MainActivity)) return;
        int current = 0;
        int n = MainActivity.TABS.length;
        if (!rv.canScrollVertically(-1)) {
            current = 0;
        } else if (!rv.canScrollVertically(1)) {
            current = n - 1;
        } else {
            float line = rv.getPaddingTop() + 48 * getResources().getDisplayMetrics().density;
            View v = rv.findChildViewUnder(rv.getWidth() / 2f, line);
            int pos = v == null ? RecyclerView.NO_POSITION : rv.getChildAdapterPosition(v);
            if (pos == RecyclerView.NO_POSITION) return;
            for (int i = 0; i < n; i++) {
                int hp = sectionPosition(i);
                if (hp >= 0 && hp <= pos) current = i;
            }
        }
        ((MainActivity) getActivity()).onSectionVisible(current);
    }

    /** Index into {@link MainActivity#TABS}. */
    public void scrollToSection(int index) {
        Preference p = findPreference("sec_" + index);
        if (p == null) return;
        pinned = true;
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).onSectionVisible(index);
        getListView().stopScroll();
        RecyclerView rv = getListView();
        RecyclerView.Adapter<?> a = rv.getAdapter();
        if (a instanceof androidx.preference.PreferenceGroup.PreferencePositionCallback) {
            int pos = ((androidx.preference.PreferenceGroup.PreferencePositionCallback) a).getPreferenceAdapterPosition(p);
            if (pos >= 0 && rv.getLayoutManager() instanceof androidx.recyclerview.widget.LinearLayoutManager) {
                ((androidx.recyclerview.widget.LinearLayoutManager) rv.getLayoutManager()).scrollToPositionWithOffset(pos, 0);
                return;
            }
        }
        scrollToPreference(p);
    }

    @Override
    public void onPause() {
        super.onPause();
        Prefs.get(requireContext()).unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        refreshSummaries();
    }

    BaseActivity base() {
        return (BaseActivity) requireActivity();
    }

    // ------------------------------------------------------------------ setup
    private void setup(PreferenceGroup g) {
        for (int i = 0; i < g.getPreferenceCount(); i++) {
            Preference p = g.getPreference(i);
            if (p instanceof PreferenceGroup) setup((PreferenceGroup) p);
            String k = p.getKey();
            if (k == null) continue;
            if (k.startsWith("dlg_")) {
                p.setOnPreferenceClickListener(x -> {
                    Dialogs.open(this, k);
                    return true;
                });
            }
            if (p instanceof ListPreference) setupList((ListPreference) p);
        }
        Preference rate = findPreference("dlg_rate");
        if (rate != null) rate.setTitle(getString(R.string.pref_menu_rate, getString(R.string.app_name)));
        Preference miui = findPreference(Prefs.MIUI_ALARM_FIX);
        if (miui != null) miui.setVisible("xiaomi".equalsIgnoreCase(Build.MANUFACTURER));
        Preference bat = findPreference(Prefs.BATTERY_SYNC);
        if (bat != null) bat.setOnPreferenceChangeListener((x, v) -> {
            if ((Boolean) v) base().requestNotifications(null);
            return true;
        });
        Preference ts = findPreference(Prefs.TIME_SYNC);
        if (ts != null) ts.setOnPreferenceChangeListener((x, v) -> {
            if ((Boolean) v) base().requestNotifications(null);
            return true;
        });
        Preference wn = findPreference(Prefs.WN_ENABLED);
        if (wn != null) wn.setOnPreferenceChangeListener((x, v) -> {
            if ((Boolean) v) base().requestNotifications(null);
            return true;
        });
        Preference col = findPreference("note_colors_dynamic");
        if (col != null) {
            boolean dyn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Prefs.intStr(requireContext(), Prefs.M3_COLORS, 0) == 1;
            col.setVisible(dyn);
            for (String key : new String[]{Prefs.COLOR_HOURS, Prefs.SINGLE_COLOR, Prefs.COLOR_MIN, Prefs.COLOR_AMPM, Prefs.COLOR_DATE,
                    Prefs.COLOR_ALARM, Prefs.COLOR_BATTERY, Prefs.COLOR_WEATHER}) {
                Preference x = findPreference(key);
                if (x != null) x.setEnabled(!dyn);
            }
        }
    }

    private void setupList(ListPreference lp) {
        String k = lp.getKey();
        switch (k) {
            case Prefs.DATE_FORMAT: {
                int n = DateFormats.ORDER.length;
                CharSequence[] e = new CharSequence[n], v = new CharSequence[n];
                for (int i = 0; i < n; i++) {
                    int code = DateFormats.ORDER[i];
                    e[i] = DateFormats.format(requireContext(), code, null, false, false)
                            + (code == 31 ? "  " + getString(R.string.pref_dateFormatBoldDay) : "");
                    v[i] = Integer.toString(code);
                }
                lp.setEntries(e);
                lp.setEntryValues(v);
                lp.setSummaryProvider(p -> DateFormats.format(requireContext(), Prefs.intStr(requireContext(), k, 29), null, false, false));
                return;
            }
            case Prefs.TAP_TIME:
            case Prefs.TAP_DATE:
            case Prefs.TAP_BATTERY:
            case Prefs.TAP_WEATHER: {
                lp.setSummaryProvider(p -> {
                    ListPreference l = (ListPreference) p;
                    if (TapActions.action(requireContext(), k) == TapActions.OTHER_APP) {
                        String lbl = TapActions.appLabel(requireContext(), Prefs.str(requireContext(), Prefs.OTHER_APP_PREFIX + k, ""));
                        if (lbl != null) return getString(R.string.current_s, getString(R.string.tap_open_app_s, lbl));
                    }
                    return getString(R.string.current_s, l.getEntry());
                });
                lp.setOnPreferenceChangeListener((p, nv) -> {
                    int idx = lp.findIndexOfValue((String) nv);
                    if (idx == lp.getEntries().length - 1) {
                        // "Open another app…": choose the app first, then store the selection
                        AppListActivity.pickApp(this, AppListActivity.REQ_OTHER_PREFIX + k, null);
                        return false;
                    }
                    return true;
                });
                return;
            }
            case Prefs.WEATHER_SOURCE:
                lp.setSummaryProvider(p -> getString(R.string.current_s, ((ListPreference) p).getEntry()));
                lp.setOnPreferenceChangeListener((p, nv) -> {
                    String id = (String) nv;
                    if (Providers.needsKey(id) && Providers.apiKey(requireContext(), id).isEmpty()) {
                        Dialogs.apiKey(this, id, () -> lp.setValue(id));
                        return false;
                    }
                    boolean breezy = ch.gerhardt.yacw.weather.Breezy.ID.equals(id);
                    Preference loc = findPreference(Prefs.LOCATION_TYPE);
                    if (loc != null) {
                        loc.setEnabled(!breezy);
                        loc.notifyDependencyChange(false);
                    }
                    if (breezy) Dialogs.breezy(requireContext());
                    return true;
                });
                return;
            case Prefs.LOCATION_TYPE:
                lp.setEnabled(!ch.gerhardt.yacw.weather.Breezy.selected(requireContext()));
                lp.setSummaryProvider(p -> {
                    if (!p.isEnabled() && ch.gerhardt.yacw.weather.Breezy.selected(requireContext())) {
                        return getString(R.string.breezy_location_not_needed);
                    }
                    Weather.Loc l = WeatherRepository.primaryLocation(requireContext());
                    String e = String.valueOf(((ListPreference) p).getEntry());
                    if (l != null && !l.name.isEmpty()) e += " (" + l.name + ")";
                    return e;
                });
                lp.setOnPreferenceChangeListener((p, nv) -> {
                    if ("0".equals(nv)) {
                        CitySearch.show(requireContext(), loc -> {
                            WeatherRepository.setCity(requireContext(), loc);
                            lp.setValue("0");
                        });
                        return false;
                    }
                    base().requestLocation(null);
                    return true;
                });
                lp.setOnPreferenceClickListener(p -> {
                    // already "Select city": tapping offers to change the city directly
                    return false;
                });
                return;
            case Prefs.WEATHER_INTERVAL:
                lp.setSummaryProvider(p -> ((ListPreference) p).getEntry());
                return;
            default:
                lp.setSummaryProvider(p -> getString(R.string.current_s, ((ListPreference) p).getEntry()));
        }
    }

    /** Rounded Material single-choice dialogs for all list preferences. */
    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference p) {
        if (!(p instanceof ListPreference)) {
            super.onDisplayPreferenceDialog(p);
            return;
        }
        ListPreference lp = (ListPreference) p;
        int idx = lp.findIndexOfValue(lp.getValue());
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(lp.getDialogTitle() != null ? lp.getDialogTitle() : lp.getTitle())
                .setSingleChoiceItems(lp.getEntries(), idx, (d, w) -> {
                    String v = lp.getEntryValues()[w].toString();
                    if (lp.callChangeListener(v)) lp.setValue(v);
                    d.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != android.app.Activity.RESULT_OK || data == null) return;
        String key = data.getStringExtra(AppListActivity.EXTRA_REQUEST);
        String app = data.getStringExtra(AppListActivity.EXTRA_APP);
        if (key == null) return;
        SharedPreferences.Editor e = Prefs.get(requireContext()).edit();
        if (key.startsWith(AppListActivity.REQ_OTHER_PREFIX)) {
            String tapKey = key.substring(AppListActivity.REQ_OTHER_PREFIX.length());
            ListPreference lp = findPreference(tapKey);
            e.putString(Prefs.OTHER_APP_PREFIX + tapKey, app == null ? "" : app).apply();
            if (lp != null && app != null) lp.setValue(lp.getEntryValues()[lp.getEntryValues().length - 1].toString());
        } else {
            e.putString(key, app == null ? "" : app).apply();
        }
        // the activity's preference listener is not registered while the picker was in front
        ch.gerhardt.yacw.widget.WidgetUpdater.updateAll(requireContext());
        refreshSummaries();
    }

    // ------------------------------------------------------------------ summaries
    void refreshSummaries() {
        android.content.Context c = getContext();
        if (c == null) return;
        sum("dlg_m3colors", getString(R.string.current_s, getString(Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                ? R.string.pref_wallpaperColorsUnsupported : Prefs.intStr(c, Prefs.M3_COLORS, 0) == 1 ? R.string.m3_on : R.string.m3_off)));
        String[] tf = getResources().getStringArray(R.array.timeFormats);
        sum("dlg_timeFormat", getString(R.string.current_s, tf[Math.max(0, Math.min(2, Prefs.intStr(c, Prefs.TIME_FORMAT, 0)))]));
        sum("dlg_timeFont", getString(R.string.current_s, FontManager.current(c).label));
        sum("dlg_size_small", getString(R.string.fnt_size_summary, Prefs.integer(c, Prefs.SW_TIME, 50), Prefs.integer(c, Prefs.SW_DATE, 13)));
        sum("dlg_size_big", getString(R.string.fnt_size_summary, Prefs.integer(c, Prefs.BW_TIME, 100), Prefs.integer(c, Prefs.BW_DATE, 19)));
        sum("dlg_size_tall", getString(R.string.fnt_size_summary, Prefs.integer(c, Prefs.TW_TIME, 85), Prefs.integer(c, Prefs.TW_DATE, 13)));
        sum("dlg_units", getString(R.string.current_s, Units.summary(c)));
        String[] ic = getResources().getStringArray(R.array.weatherIconStyles);
        sum("dlg_weatherIcons", getString(R.string.current_s, ic[Math.max(0, Math.min(ic.length - 1, Prefs.intStr(c, Prefs.WEATHER_ICONS, 1)))]));
        sum("dlg_alarmApp", appSummary(Prefs.ALARM_APP, R.string.app_default_clock));
        sum("dlg_calendarApp", appSummary(Prefs.CALENDAR_APP, R.string.app_default_calendar));
        sum("dlg_weatherApp", appSummary(Prefs.WEATHER_APP, R.string.none));
        Preference d = findPreference("dlg_textColors");
        if (d != null) d.setSummary(R.string.pref_text_colors_summary);
        FxScreen.refresh(this);
        Preference about = findPreference("dlg_about");
        if (about != null) about.setSummary(getString(R.string.app_name_long) + " " + ch.gerhardt.yacw.BuildConfig.VERSION_NAME);
        Preference lt = findPreference(Prefs.LOCATION_TYPE);
        if (lt != null) lt.notifyDependencyChange(false);
        Preference fe = findPreference(Prefs.FONT_EVERYWHERE);
        if (fe != null) {
            fe.setTitle(android.text.Html.fromHtml(getString(R.string.pref_useTimeFontEverywhere,
                    "<b>" + android.text.TextUtils.htmlEncode(FontManager.current(c).label) + "</b>"), android.text.Html.FROM_HTML_MODE_LEGACY));
        }
        Preference sw = findPreference("dlg_textColors");
        if (sw instanceof ch.gerhardt.yacw.ui.pref.SwatchPreference) {
            ((ch.gerhardt.yacw.ui.pref.SwatchPreference) sw).setColor(new ch.gerhardt.yacw.widget.WidgetStyle(c,
                    ch.gerhardt.yacw.widget.WidgetType.SMALL).cHours);
        }
        Preference tsync = findPreference(Prefs.TIME_SYNC);
        if (tsync != null) tsync.setVisible(new ch.gerhardt.yacw.widget.WidgetStyle(c, ch.gerhardt.yacw.widget.WidgetType.SMALL).bitmapTime
                || Prefs.bool(c, Prefs.TIME_SYNC, false));
        // app pickers are only relevant if a tap action uses them
        boolean alarm = false, cal = false;
        for (String k : new String[]{Prefs.TAP_TIME, Prefs.TAP_DATE, Prefs.TAP_BATTERY}) {
            int act = TapActions.action(c, k);
            alarm |= act == TapActions.ALARM;
            cal |= act == TapActions.CALENDAR;
        }
        Preference pa = findPreference("dlg_alarmApp"), pc = findPreference("dlg_calendarApp"), pw = findPreference("dlg_weatherApp");
        if (pa != null) pa.setEnabled(alarm);
        if (pc != null) pc.setEnabled(cal);
        if (pw != null) pw.setEnabled(TapActions.action(c, Prefs.TAP_WEATHER) == TapActions.WEATHER_APP
                || TapActions.action(c, Prefs.FW_TAP_TOP) == TapActions.WEATHER_APP || TapActions.action(c, Prefs.FW_TAP_BOTTOM) == TapActions.WEATHER_APP);
        Preference bs = findPreference(Prefs.BATTERY_SYNC);
        if (bs != null) bs.setEnabled(Prefs.bool(c, Prefs.SHOW_BATTERY, false));
    }

    private String appSummary(String key, int defRes) {
        String lbl = TapActions.appLabel(requireContext(), Prefs.str(requireContext(), key, ""));
        return getString(R.string.current_s, lbl != null ? lbl : getString(defRes));
    }

    private void sum(String key, CharSequence s) {
        Preference p = findPreference(key);
        if (p != null) p.setSummary(s);
    }

    /** Swatch of the hours color next to "Text colors". */
    public static void bindSwatch(PreferenceViewHolder h, int color) {
        ImageView sw = (ImageView) h.findViewById(R.id.swatch);
        if (sw != null) sw.setImageDrawable(ch.gerhardt.yacw.ui.pref.ColorPreference.swatch(sw.getContext(), color));
    }
}
