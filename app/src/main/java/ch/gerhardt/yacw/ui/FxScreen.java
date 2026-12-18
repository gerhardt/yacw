package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;
import androidx.preference.TwoStatePreference;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.ui.pref.ColorPreference;
import ch.gerhardt.yacw.ui.pref.SliderPreference;
import ch.gerhardt.yacw.widget.ClockRenderer;
import ch.gerhardt.yacw.widget.fx.FxLooks;
import ch.gerhardt.yacw.widget.fx.FxPalette;
import ch.gerhardt.yacw.widget.fx.FxParams;
import ch.gerhardt.yacw.widget.fx.FxPatterns;

import static ch.gerhardt.yacw.widget.fx.FxParams.*;

/**
 * The "Font effects" section of the main page: a sample, ready-made looks, and the parts of an effect
 * in groups – fill, outline, light and depth, glow/fog/blur, distortion. Items that do not apply to the current
 * choice are hidden.
 */
final class FxScreen {
    private FxScreen() {}

    static final String SAMPLE = "fx_sample", LOOK = "dlg_fxLook", ELEMENTS = "dlg_fxElements", GRADIENT_PICK = "dlg_fxGradient",
            PATTERN_PICK = "dlg_fxPattern", IMAGE_PICK = "dlg_fxImage";
    private static final ExecutorService BG = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // ------------------------------------------------------------------ building the page
    /** Adds the items to the "Font effects" section of the main page. */
    static void build(SettingsFragment f, PreferenceGroup root) {
        Context c = f.requireContext();
        SwitchPreferenceCompat on = new SwitchPreferenceCompat(c);
        on.setKey(ON);
        on.setTitle(R.string.fx_on);
        on.setSummary(R.string.fx_on_summary);
        on.setDefaultValue(DEF.get(ON));
        on.setIconSpaceReserved(false);
        root.addPreference(on);
        root.addPreference(new SamplePreference(c));
        plain(root, LOOK, R.string.fx_look, R.string.fx_look_summary);
        plain(root, ELEMENTS, R.string.fx_apply_to, 0);

        PreferenceGroup fill = category(root, R.string.fx_cat_fill);
        // "None" first; the stored values stay those of the earlier list
        list(fill, FILL, R.string.fx_fill, c.getResources().getStringArray(R.array.fx_fills),
                new String[]{"7", "0", "1", "2", "3", "4", "5", "6"});
        fill.addPreference(new SwatchPref(c, GRADIENT_PICK, R.string.fx_gradient));
        list(fill, GRAD_DIR, R.string.fx_grad_dir, R.array.fx_grad_dirs);
        fill.addPreference(new SliderPreference(c, GRAD_REPEAT, R.string.fx_grad_repeat, 1, 8, (Integer) DEF.get(GRAD_REPEAT), null));
        list(fill, CUSTOM_COUNT, R.string.fx_custom_count, new String[]{"2", "3", "4"});
        fill.addPreference(new SwatchPref(c, PATTERN_PICK, R.string.fx_pattern));
        list(fill, PATTERN_DIR, R.string.fx_pattern_dir, R.array.fx_pattern_dirs);
        list(fill, SCHEME, R.string.fx_scheme, R.array.fx_schemes);
        fill.addPreference(new SliderPreference(c, SIZE, R.string.fx_size, 3, 60, (Integer) DEF.get(SIZE), null));
        list(fill, METAL, R.string.fx_metal, R.array.fx_metals);
        plain(fill, IMAGE_PICK, R.string.fx_image, 0);
        String[] ck = {C1, C2, C3, C4};
        for (int i = 0; i < 4; i++) {
            ColorPreference cp = new ColorPreference(c, ck[i], R.string.fx_color_n, (Integer) DEF.get(ck[i]), true);
            cp.setTitle(c.getString(R.string.fx_color_n, i + 1));
            fill.addPreference(cp);
        }
        SwitchPreferenceCompat cut = new SwitchPreferenceCompat(c);
        cut.setKey(CUTOUT);
        cut.setTitle(R.string.fx_cutout);
        cut.setSummary(R.string.fx_cutout_summary);
        cut.setDefaultValue(DEF.get(CUTOUT));
        cut.setIconSpaceReserved(false);
        fill.addPreference(cut);
        fill.addPreference(new SliderPreference(c, PLATE, R.string.fx_plate, 0, 100, (Integer) DEF.get(PLATE), null));

        PreferenceGroup out = category(root, R.string.fx_cat_outline);
        list(out, OUTLINE, R.string.fx_outline, R.array.fx_outlines);
        out.addPreference(new SliderPreference(c, OUTLINE_WIDTH, R.string.fx_outline_width, 1, 40, (Integer) DEF.get(OUTLINE_WIDTH), null));
        list(out, OUTLINE_MODE, R.string.fx_outline_mode, R.array.fx_outline_modes);
        out.addPreference(new ColorPreference(c, OUTLINE_COLOR, R.string.fx_outline_color, (Integer) DEF.get(OUTLINE_COLOR), true));
        out.addPreference(new SliderPreference(c, OUTLINE_PERIOD, R.string.fx_outline_period, 10, 300, (Integer) DEF.get(OUTLINE_PERIOD), null));
        out.addPreference(new SliderPreference(c, RINGS, R.string.fx_rings, 2, 10, (Integer) DEF.get(RINGS), null));

        PreferenceGroup depth = category(root, R.string.fx_cat_depth);
        list(depth, DEPTH, R.string.fx_depth, R.array.fx_depths);
        depth.addPreference(new SliderPreference(c, DEPTH_AMOUNT, R.string.fx_strength, 1, 100, (Integer) DEF.get(DEPTH_AMOUNT), null));
        list(depth, DEPTH_DIR, R.string.fx_depth_dir, R.array.fx_depth_dirs);
        depth.addPreference(new ColorPreference(c, DEPTH_COLOR, R.string.fx_depth_color, (Integer) DEF.get(DEPTH_COLOR), true));

        PreferenceGroup glow = category(root, R.string.fx_cat_glow);
        glow.addPreference(new SliderPreference(c, GLOW, R.string.fx_glow, 0, 100, 0, null));
        glow.addPreference(new ColorPreference(c, GLOW_COLOR, R.string.fx_glow_color, (Integer) DEF.get(GLOW_COLOR), true));
        glow.addPreference(new SliderPreference(c, FOG, R.string.fx_fog, 0, 100, 0, null));
        glow.addPreference(new ColorPreference(c, FOG_COLOR, R.string.fx_fog_color, (Integer) DEF.get(FOG_COLOR), true));
        list(glow, HALO, R.string.fx_halo, R.array.fx_halos);
        glow.addPreference(new SliderPreference(c, BLUR, R.string.fx_blur, 0, 100, 0, null));
        glow.addPreference(new SliderPreference(c, MOTION, R.string.fx_motion, 0, 100, 0, null));

        PreferenceGroup dist = category(root, R.string.fx_cat_distort);
        list(dist, DISTORT, R.string.fx_distort, R.array.fx_distorts);
        dist.addPreference(new SliderPreference(c, DISTORT_AMOUNT, R.string.fx_strength, 1, 100, (Integer) DEF.get(DISTORT_AMOUNT), null));
    }

    private static PreferenceGroup category(PreferenceGroup root, int title) {
        PreferenceCategory cat = new PreferenceCategory(root.getContext());
        cat.setTitle(title);
        cat.setIconSpaceReserved(false);
        root.addPreference(cat);
        return cat;
    }

    private static void plain(PreferenceGroup g, String key, int title, int summary) {
        Preference p = new Preference(g.getContext());
        p.setKey(key);
        p.setTitle(title);
        if (summary != 0) p.setSummary(summary);
        p.setIconSpaceReserved(false);
        g.addPreference(p);
    }

    private static void list(PreferenceGroup g, String key, int title, int entries) {
        list(g, key, title, g.getContext().getResources().getStringArray(entries));
    }

    private static void list(PreferenceGroup g, String key, int title, String[] entries) {
        String[] v = new String[entries.length];
        for (int i = 0; i < v.length; i++) v[i] = entries[i].matches("\\d+") ? entries[i] : Integer.toString(i);
        list(g, key, title, entries, v);
    }

    private static void list(PreferenceGroup g, String key, int title, String[] entries, String[] v) {
        ListPreference lp = new ListPreference(g.getContext());
        lp.setKey(key);
        lp.setTitle(title);
        lp.setEntries(entries);
        lp.setEntryValues(v);
        lp.setDefaultValue(DEF.get(key));
        lp.setIconSpaceReserved(false);
        g.addPreference(lp);
    }

    // ------------------------------------------------------------------ state
    /**
     * Shows the items that belong to the current choices; called after every change. While the effects are off
     * only the switch is shown.
     */
    static void refresh(SettingsFragment f) {
        Context c = f.getContext();
        Preference sample = f.findPreference(SAMPLE);
        if (c == null || sample == null || sample.getParent() == null) return;
        Map<String, ?> m = Prefs.get(c).getAll();
        FxParams p = FxParams.of(c, m);
        boolean on = Prefs.bool(c, ON, false);
        PreferenceGroup root = sample.getParent();
        for (int i = 0; i < root.getPreferenceCount(); i++) {
            Preference x = root.getPreference(i);
            if (!ON.equals(x.getKey())) x.setVisible(on);
        }
        sync(f, m);
        if (!on) return;
        boolean grad = p.fill == FILL_GRADIENT, custom = grad && p.gradient == 0;
        boolean pat = p.fill == FILL_PATTERN, bands = pat || p.fill == FILL_CONTOUR || p.fill == FILL_SPIRAL;
        boolean bayer = pat && p.pattern == FxPatterns.BAYER;
        vis(f, GRADIENT_PICK, grad);
        vis(f, GRAD_DIR, grad);
        vis(f, GRAD_REPEAT, grad && p.gradDir != DIR_SWEEP);
        vis(f, CUSTOM_COUNT, custom);
        vis(f, PATTERN_PICK, pat);
        vis(f, PATTERN_DIR, pat);
        vis(f, SCHEME, bands && !bayer);
        vis(f, SIZE, bands);
        vis(f, METAL, p.fill == FILL_METAL);
        vis(f, IMAGE_PICK, p.fill == FILL_IMAGE);
        vis(f, PLATE, p.cutout);
        boolean twoCols = bands && !bayer && p.scheme != SCHEME_RAINBOW;
        vis(f, C1, custom || twoCols);
        vis(f, C2, (custom || twoCols) && (custom || p.scheme == SCHEME_TWO));
        vis(f, C3, custom && p.customCount >= 3);
        vis(f, C4, custom && p.customCount >= 4);
        boolean ol = p.outline != OUTLINE_NONE;
        vis(f, OUTLINE_WIDTH, ol);
        vis(f, OUTLINE_MODE, ol);
        vis(f, OUTLINE_COLOR, ol && p.outlineMode == OMODE_COLOR);
        vis(f, OUTLINE_PERIOD, ol && p.outline != OUTLINE_RINGS && p.outline != OUTLINE_INWARD && (p.outlineMode == OMODE_RAINBOW || p.outlineMode == OMODE_RAINBOW_STEPS));
        vis(f, RINGS, p.outline == OUTLINE_RINGS);
        boolean dp = p.depth != DEPTH_NONE;
        vis(f, DEPTH_AMOUNT, dp);
        vis(f, DEPTH_DIR, dp && p.depth != DEPTH_SHINE);
        vis(f, DEPTH_COLOR, p.depth >= DEPTH_3D);
        vis(f, GLOW_COLOR, p.glow > 0);
        vis(f, FOG_COLOR, p.fog > 0);
        vis(f, HALO, p.glow > 0 || p.fog > 0);
        vis(f, DISTORT_AMOUNT, p.distort != DIST_NONE && p.distort != DIST_FLICKER);

        Preference el = f.findPreference(ELEMENTS);
        if (el != null) el.setSummary(elementsSummary(c));
        Preference img = f.findPreference(IMAGE_PICK);
        if (img != null) img.setSummary(FxParams.imageFile(c).isFile() ? R.string.fx_image_change : R.string.fx_image_none);
        Preference gp = f.findPreference(GRADIENT_PICK);
        if (gp instanceof SwatchPref) ((SwatchPref) gp).set(gradientSwatch(c, p, p.gradient));
        Preference pp = f.findPreference(PATTERN_PICK);
        if (pp != null) pp.setSummary(c.getResources().getStringArray(R.array.fx_patterns)[Math.max(0, Math.min(FxPatterns.COUNT - 1, p.pattern))]);
        if (pp instanceof SwatchPref) ((SwatchPref) pp).set(patternSwatch(c, p, p.pattern, 64, 30));
        Preference sm = f.findPreference(SAMPLE);
        if (sm instanceof SamplePreference) ((SamplePreference) sm).render();
    }

    /**
     * Shows the stored values in the items. A look, the gradient, pattern and image choosers write the settings
     * directly; without this a list would keep showing its old value, and choosing that value again would not
     * store it (a list only stores a value that differs from the one it shows).
     */
    private static void sync(SettingsFragment f, Map<String, ?> m) {
        for (Map.Entry<String, Object> e : DEF.entrySet()) {
            String k = e.getKey();
            Preference x = f.findPreference(k);
            if (x == null) continue;
            Object v = m.containsKey(k) ? m.get(k) : e.getValue();
            if (x instanceof ListPreference) {
                ListPreference lp = (ListPreference) x;
                String s = String.valueOf(v);
                if (!s.equals(lp.getValue())) lp.setValue(s);
            } else if (x instanceof TwoStatePreference) {
                TwoStatePreference tp = (TwoStatePreference) x;
                boolean b = v instanceof Boolean ? (Boolean) v : (Boolean) e.getValue();
                if (tp.isChecked() != b) tp.setChecked(b);
            } else if (x instanceof SliderPreference) {
                ((SliderPreference) x).shown();
            } else if (x instanceof ColorPreference) {
                ((ColorPreference) x).shown();
            }
        }
    }

    private static void vis(SettingsFragment f, String key, boolean v) {
        Preference p = f.findPreference(key);
        if (p != null) p.setVisible(v);
    }

    /** "Applies to: Hours, Minutes" or "No element chosen". */
    static String elementsSummary(Context c) {
        String[] names = c.getResources().getStringArray(R.array.fx_elements);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ELEMENTS_KEYS.length; i++) {
            if (Prefs.bool(c, ELEMENTS_KEYS[i], (Boolean) DEF.get(ELEMENTS_KEYS[i]))) {
                if (b.length() > 0) b.append(", ");
                b.append(names[i]);
            }
        }
        return b.length() == 0 ? c.getString(R.string.fx_elements_none) : c.getString(R.string.fx_applies, b);
    }

    private static final String[] ELEMENTS_KEYS = FxParams.ELEMENTS;

    // ------------------------------------------------------------------ clicks
    static void click(SettingsFragment f, String key) {
        Context c = f.requireContext();
        switch (key) {
            case LOOK: looks(f); break;
            case ELEMENTS: Dialogs.textColors(c); break;
            case GRADIENT_PICK: gradients(f); break;
            case PATTERN_PICK: patterns(f); break;
            case IMAGE_PICK: f.base().pickImage(); break;
            default: break;
        }
    }

    /** Copies the chosen picture, at most 1024 px on its longer side, to the app's files. */
    static void saveImage(Context a, Uri uri) {
        if (uri == null) return;
        Context ac = a.getApplicationContext();
        BG.execute(() -> {
            boolean ok = false;
            try {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (InputStream in = ac.getContentResolver().openInputStream(uri)) {
                    android.graphics.BitmapFactory.decodeStream(in, null, o);
                }
                int s = 1;
                while (Math.max(o.outWidth, o.outHeight) / s > 2048) s *= 2;
                android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
                o2.inSampleSize = s;
                Bitmap b;
                try (InputStream in = ac.getContentResolver().openInputStream(uri)) {
                    b = android.graphics.BitmapFactory.decodeStream(in, null, o2);
                }
                if (b != null) {
                    float k = Math.min(1f, 1024f / Math.max(b.getWidth(), b.getHeight()));
                    if (k < 1f) b = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true);
                    File f = FxParams.imageFile(ac);
                    try (FileOutputStream out = new FileOutputStream(f)) {
                        ok = b.compress(Bitmap.CompressFormat.PNG, 100, out);
                    }
                }
            } catch (Exception | OutOfMemoryError e) {
                ok = false;
            }
            boolean done = ok;
            MAIN.post(() -> {
                if (!done) {
                    Toast.makeText(ac, R.string.fx_image_bad, Toast.LENGTH_LONG).show();
                    return;
                }
                Prefs.get(ac).edit().putInt(IMAGE, (int) (System.currentTimeMillis() / 1000)).putString(FILL, Integer.toString(FILL_IMAGE)).apply();
            });
        });
    }

    // ------------------------------------------------------------------ choosers
    private static int dp(Context c, float v) {
        return Dialogs.dp(c, v);
    }

    /** Grid of all looks, each drawn as a sample; tapping one applies it. */
    private static void looks(SettingsFragment f) {
        Context c = f.requireContext();
        String[] names = c.getResources().getStringArray(R.array.fx_looks);
        GridLayout g = grid(c, 2);
        AlertDialog[] dlg = new AlertDialog[1];
        List<ImageView> imgs = new ArrayList<>();
        for (int i = 0; i < FxLooks.LOOKS.length; i++) {
            final int look = i;
            LinearLayout tile = tile(c, names[Math.min(i, names.length - 1)]);
            ImageView iv = new ImageView(c);
            iv.setBackgroundResource(R.drawable.fx_sample_bg);
            iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            iv.setPadding(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 6));
            tile.addView(iv, 0, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 64)));
            imgs.add(iv);
            tile.setOnClickListener(v -> {
                FxLooks.apply(Prefs.get(c), look);
                if (dlg[0] != null) dlg[0].dismiss();
            });
            g.addView(tile, cell(c, 2));
        }
        dlg[0] = new MaterialAlertDialogBuilder(c).setTitle(R.string.fx_look).setView(scroll(c, g))
                .setNegativeButton(R.string.cancel, null).show();
        Map<String, ?> stored = Prefs.get(c).getAll();
        int color = new ch.gerhardt.yacw.widget.WidgetStyle(c, ch.gerhardt.yacw.widget.WidgetType.SMALL).cHours | 0xFF000000;
        for (ImageView iv : imgs) iv.setBackgroundResource(sampleBg(color));
        BG.execute(() -> {
            for (int i = 0; i < imgs.size(); i++) {
                if (!dlg[0].isShowing()) return;
                FxParams p = FxParams.of(c, FxLooks.preview(stored, i));
                Bitmap b = ClockRenderer.sample(c, p, "12:34", 34, color);
                ImageView iv = imgs.get(i);
                MAIN.post(() -> iv.setImageBitmap(b));
            }
        });
    }

    private static void gradients(SettingsFragment f) {
        Context c = f.requireContext();
        FxParams p = FxParams.of(c, Prefs.get(c).getAll());
        GridLayout g = grid(c, 4);
        AlertDialog[] dlg = new AlertDialog[1];
        for (int i = 0; i < FxPalette.GRADIENTS.length; i++) {
            final int idx = i;
            LinearLayout tile = tile(c, i == 0 ? c.getString(R.string.fx_gradient_own) : null);
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(gradientSwatch(c, p, i));
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            tile.addView(iv, 0, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 40)));
            if (i == p.gradient) tile.setBackground(selected(c));
            tile.setOnClickListener(v -> {
                Prefs.get(c).edit().putInt(GRADIENT, idx).putString(FILL, Integer.toString(FILL_GRADIENT)).apply();
                dlg[0].dismiss();
            });
            g.addView(tile, cell(c, 4));
        }
        dlg[0] = new MaterialAlertDialogBuilder(c).setTitle(R.string.fx_gradient).setView(scroll(c, g))
                .setNegativeButton(R.string.cancel, null).show();
    }

    private static void patterns(SettingsFragment f) {
        Context c = f.requireContext();
        FxParams p = FxParams.of(c, Prefs.get(c).getAll());
        String[] names = c.getResources().getStringArray(R.array.fx_patterns);
        GridLayout g = grid(c, 3);
        AlertDialog[] dlg = new AlertDialog[1];
        for (int i = 0; i < FxPatterns.COUNT; i++) {
            final int idx = i;
            LinearLayout tile = tile(c, names[i]);
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(patternSwatch(c, p, i, 72, 56));
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            tile.addView(iv, 0, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 56)));
            if (i == p.pattern) tile.setBackground(selected(c));
            tile.setOnClickListener(v -> {
                Prefs.get(c).edit().putString(PATTERN, Integer.toString(idx)).putString(FILL, Integer.toString(FILL_PATTERN)).apply();
                dlg[0].dismiss();
            });
            g.addView(tile, cell(c, 3));
        }
        dlg[0] = new MaterialAlertDialogBuilder(c).setTitle(R.string.fx_pattern).setView(scroll(c, g))
                .setNegativeButton(R.string.cancel, null).show();
    }

    static Drawable gradientSwatch(Context c, FxParams p, int i) {
        int[] cols = FxPalette.gradient(p, i);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, cols);
        d.setCornerRadius(dp(c, 6));
        return d;
    }

    static Drawable patternSwatch(Context c, FxParams p, int pattern, int wDp, int hDp) {
        int w = dp(c, wDp), h = dp(c, hDp);
        float t = dp(c, 7);
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int col = FxPatterns.sample(pattern, p.patternDir, p.scheme, p.c1, p.c2, x, y, t);
                // transparent parts on a grey checkerboard
                int bg = ((x / dp(c, 4) + y / dp(c, 4)) & 1) == 0 ? 0xFF9E9E9E : 0xFF757575;
                px[y * w + x] = col == 0 ? bg : FxPaletteMix.over(col, bg);
            }
        Bitmap b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        return new BitmapDrawable(c.getResources(), b);
    }

    /** Small blending helper for swatches. */
    private static final class FxPaletteMix {
        static int over(int fg, int bg) {
            float a = (fg >>> 24) / 255f;
            int r = Math.round(((fg >> 16) & 255) * a + ((bg >> 16) & 255) * (1 - a));
            int g = Math.round(((fg >> 8) & 255) * a + ((bg >> 8) & 255) * (1 - a));
            int b = Math.round((fg & 255) * a + (bg & 255) * (1 - a));
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    private static GridLayout grid(Context c, int cols) {
        GridLayout g = new GridLayout(c);
        g.setColumnCount(cols);
        g.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        return g;
    }

    private static GridLayout.LayoutParams cell(Context c, int cols) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.setMargins(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        return lp;
    }

    private static ScrollView scroll(Context c, View v) {
        ScrollView sv = new ScrollView(c);
        sv.addView(v);
        return sv;
    }

    private static LinearLayout tile(Context c, String label) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        t.setForeground(c.getDrawable(R.drawable.tap_highlight));
        t.setClickable(true);
        if (label != null) {
            TextView tv = new TextView(c);
            tv.setText(label);
            tv.setTextSize(12);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(2);
            tv.setPadding(0, dp(c, 2), 0, 0);
            t.addView(tv);
        }
        return t;
    }

    private static Drawable selected(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, 8));
        d.setStroke(dp(c, 2), com.google.android.material.color.MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, 0xFF6750A4));
        return d;
    }

    /** Background of a sample: light behind dark text colours, else dark. */
    static int sampleBg(int color) {
        float l = (0.299f * ((color >> 16) & 255) + 0.587f * ((color >> 8) & 255) + 0.114f * (color & 255)) / 255f;
        return l < 0.45f ? R.drawable.fx_sample_bg_light : R.drawable.fx_sample_bg;
    }

    // ------------------------------------------------------------------ preferences with pictures
    /** A preference with a wide swatch (gradient, pattern) on the right. */
    static final class SwatchPref extends Preference {
        private Drawable d;

        SwatchPref(Context c, String key, int title) {
            super(c);
            setKey(key);
            setTitle(title);
            setIconSpaceReserved(false);
            setWidgetLayoutResource(R.layout.pref_image_swatch);
        }

        void set(Drawable d) {
            this.d = d;
            notifyChanged();
        }

        @Override
        public void onBindViewHolder(PreferenceViewHolder h) {
            super.onBindViewHolder(h);
            ImageView iv = (ImageView) h.findViewById(R.id.swatch);
            if (iv != null) iv.setImageDrawable(d);
        }
    }

    /** "12:34" drawn with the current effects. */
    static final class SamplePreference extends Preference {
        private Bitmap bmp;
        private int bg = R.drawable.fx_sample_bg;
        private ImageView view;
        private volatile int generation;

        SamplePreference(Context c) {
            super(c);
            setKey(SAMPLE);
            setLayoutResource(R.layout.pref_fx_sample);
            setSelectable(false);
            setPersistent(false);
        }

        void render() {
            Context c = getContext();
            int gen = ++generation;
            boolean on = Prefs.bool(c, ON, false);
            Map<String, ?> m = Prefs.get(c).getAll();
            ch.gerhardt.yacw.widget.WidgetStyle st = new ch.gerhardt.yacw.widget.WidgetStyle(c, ch.gerhardt.yacw.widget.WidgetType.SMALL);
            int color = st.cHours | 0xFF000000;
            boolean shadow = st.shadow;
            BG.execute(() -> {
                if (gen != generation) return;
                Bitmap b = ClockRenderer.sample(c, on ? FxParams.of(c, m) : null, "12:34", 56, color, shadow);
                MAIN.post(() -> {
                    if (gen != generation) return;
                    bmp = b;
                    bg = sampleBg(color);
                    if (view != null) {
                        view.setImageBitmap(b);
                        view.setBackgroundResource(bg);
                    }
                });
            });
        }

        @Override
        public void onBindViewHolder(PreferenceViewHolder h) {
            super.onBindViewHolder(h);
            view = (ImageView) h.findViewById(R.id.fx_sample_img);
            if (bmp != null) {
                view.setImageBitmap(bmp);
                view.setBackgroundResource(bg);
            } else {
                render();
            }
        }
    }
}
