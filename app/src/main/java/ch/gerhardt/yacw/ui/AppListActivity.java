package ch.gerhardt.yacw.ui;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ch.gerhardt.yacw.R;

/** Chooses one app (for the tap actions "Open alarm / calendar / weather / another app"). */
public class AppListActivity extends BaseActivity {
    public static final String EXTRA_REQUEST = "request", EXTRA_APP = "app", EXTRA_DEFAULT = "default";
    public static final String REQ_OTHER_PREFIX = "other:";
    private static final int REQ_PICK = 77;

    private final List<Row> rows = new ArrayList<>();

    static final class Row {
        String id, label;
        Drawable icon;
    }

    public static void pickApp(Fragment f, String request, String defaultLabel) {
        f.startActivityForResult(new Intent(f.requireContext(), AppListActivity.class)
                .putExtra(EXTRA_REQUEST, request).putExtra(EXTRA_DEFAULT, defaultLabel), REQ_PICK);
    }

    /** One launcher activity per installed package. */
    private Map<String, ResolveInfo> launchables() {
        List<ResolveInfo> ri = getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Map<String, ResolveInfo> m = new LinkedHashMap<>();
        for (ResolveInfo r : ri) if (!m.containsKey(r.activityInfo.packageName)) m.put(r.activityInfo.packageName, r);
        return m;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_sub_settings);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, ins) -> {
            Insets i = ins.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return ins;
        });
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setTitle(R.string.choose_app);
        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        ((ViewGroup) findViewById(R.id.sub_container)).addView(rv);
        load();
        rv.setAdapter(new Adapter());
    }

    private void load() {
        PackageManager pm = getPackageManager();
        if (getIntent().getStringExtra(EXTRA_DEFAULT) != null) {
            Row d = new Row();
            d.id = "";
            d.label = getString(R.string.app_picker_default) + " (" + getIntent().getStringExtra(EXTRA_DEFAULT) + ")";
            rows.add(d);
        }
        List<Row> l = new ArrayList<>();
        for (ResolveInfo ri : launchables().values()) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            Row r = new Row();
            r.id = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name).flattenToString();
            r.label = ri.loadLabel(pm).toString();
            r.icon = ri.loadIcon(pm);
            l.add(r);
        }
        Collections.sort(l, (x, y) -> x.label.toLowerCase(Locale.ROOT).compareTo(y.label.toLowerCase(Locale.ROOT)));
        rows.addAll(l);
    }

    private void click(Row r) {
        setResult(Activity.RESULT_OK, new Intent().putExtra(EXTRA_REQUEST, getIntent().getStringExtra(EXTRA_REQUEST))
                .putExtra(EXTRA_APP, r.id));
        finish();
    }

    final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override
        public int getItemCount() {
            return rows.size();
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
            LinearLayout l = new LinearLayout(AppListActivity.this);
            l.setGravity(Gravity.CENTER_VERTICAL);
            int pad = Dialogs.dp(AppListActivity.this, 16);
            l.setPadding(pad, pad / 2, pad, pad / 2);
            l.setMinimumHeight(Dialogs.dp(AppListActivity.this, 64));
            l.setBackgroundResource(R.drawable.tap_highlight);
            l.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            ImageView iv = new ImageView(AppListActivity.this);
            int s = Dialogs.dp(AppListActivity.this, 40);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(s, s);
            ilp.setMarginEnd(pad);
            l.addView(iv, ilp);
            TextView t1 = new TextView(AppListActivity.this);
            t1.setTextSize(17);
            l.addView(t1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            return new RecyclerView.ViewHolder(l) {};
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int pos) {
            Row r = rows.get(pos);
            LinearLayout l = (LinearLayout) h.itemView;
            ((ImageView) l.getChildAt(0)).setImageDrawable(r.icon);
            ((TextView) l.getChildAt(1)).setText(r.label);
            l.setOnClickListener(v -> click(r));
        }
    }
}
