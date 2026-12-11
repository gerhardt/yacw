package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.widget.WidgetType;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/** Sub-screens: alignment, text colors, seconds, forecast widget, weather notifications, severe alerts. */
public class SubSettingsActivity extends BaseActivity implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String EXTRA_XML = "xml", EXTRA_TITLE = "title", EXTRA_PREVIEW = "preview";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout preview;
    private boolean withPreview;

    public static void open(Context c, int xml, int title, boolean preview) {
        c.startActivity(new Intent(c, SubSettingsActivity.class).putExtra(EXTRA_XML, xml).putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_PREVIEW, preview));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_sub_settings);
        View root = findViewById(R.id.sub_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, ins) -> {
            Insets i = ins.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            findViewById(R.id.toolbar).setPadding(i.left, i.top, i.right, 0);
            findViewById(R.id.toolbar).getLayoutParams().height = i.top + Dialogs.dp(this, 64);
            findViewById(R.id.sub_container).setPadding(i.left, 0, i.right, i.bottom);
            return ins;
        });
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(getIntent().getIntExtra(EXTRA_TITLE, R.string.app_name));
        tb.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        tb.setNavigationOnClickListener(v -> finish());
        preview = findViewById(R.id.sub_preview);
        withPreview = false;   // no widget preview in the settings (design decision)
        if (b == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.sub_container, SettingsFragment.newInstance(getIntent().getIntExtra(EXTRA_XML, R.xml.prefs_align)))
                    .commit();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Prefs.get(this).registerOnSharedPreferenceChangeListener(this);
        refreshPreview();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(this);
        WidgetUpdater.updateAllAsync(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(this::refreshPreview, 100);
    }

    private void refreshPreview() {
        if (!withPreview) return;
        preview.setVisibility(View.VISIBLE);
        preview.removeAllViews();
        WidgetType t = getIntent().getIntExtra(EXTRA_XML, 0) == R.xml.prefs_forecast_widget ? WidgetType.FORECAST
                : WidgetType.values()[Math.max(0, Math.min(4, Prefs.intStr(this, Prefs.PREVIEW_TYPE, 0)))];
        if (t == WidgetType.FORECAST && getIntent().getIntExtra(EXTRA_XML, 0) != R.xml.prefs_forecast_widget) t = WidgetType.SMALL;
        View v = WidgetUpdater.preview(this, t).apply(getApplicationContext(), preview);
        float d = getResources().getDisplayMetrics().density;
        int[] dp = t.previewDp();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels - Math.round(16 * d),
                Math.round(dp[0] * d)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.topMargin = lp.bottomMargin = Math.round(8 * d);
        preview.addView(v, lp);
    }
}
