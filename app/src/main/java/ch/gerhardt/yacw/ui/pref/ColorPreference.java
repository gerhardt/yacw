package ch.gerhardt.yacw.ui.pref;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.widget.ImageView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import java.util.Locale;

import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.ui.ColorPickerDialog;

/** ARGB color preference with swatch; opens the color picker (optional alpha slider). */
public class ColorPreference extends Preference {
    private final int def;
    private final boolean alpha;

    public ColorPreference(Context c, AttributeSet attrs) {
        super(c, attrs);
        TypedArray a = c.obtainStyledAttributes(attrs, R.styleable.ColorPreference);
        def = a.getColor(R.styleable.ColorPreference_defaultColor, 0xFFFFFFFF);
        alpha = a.getBoolean(R.styleable.ColorPreference_alphaSlider, false);
        a.recycle();
        setWidgetLayoutResource(R.layout.pref_color_swatch);
        setSummaryProvider(p -> alpha ? String.format(Locale.US, "#%08X", value()) : String.format(Locale.US, "#%06X", value() & 0xFFFFFF));
    }

    /** For screens built in code. */
    public ColorPreference(Context c, String key, int title, int def, boolean alpha) {
        super(c);
        this.def = def;
        this.alpha = alpha;
        setKey(key);
        setTitle(title);
        setIconSpaceReserved(false);
        setWidgetLayoutResource(R.layout.pref_color_swatch);
        setSummaryProvider(p -> alpha ? String.format(Locale.US, "#%08X", value()) : String.format(Locale.US, "#%06X", value() & 0xFFFFFF));
    }

    public int value() {
        return getPersistedInt(def);
    }

    @Override
    protected void onSetInitialValue(Object d) {
        if (getSharedPreferences() != null && !getSharedPreferences().contains(getKey())) persistInt(def);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder h) {
        super.onBindViewHolder(h);
        ImageView sw = (ImageView) h.findViewById(R.id.swatch);
        if (sw != null) sw.setImageDrawable(swatch(getContext(), value()));
    }

    public static Drawable swatch(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        if ((color >>> 24) < 0xFF || (color & 0xFFFFFF) == 0xFFFFFF) g.setStroke(Math.round(c.getResources().getDisplayMetrics().density), 0x55888888);
        if ((color >>> 24) == 0xFF) return g;
        // checkerboard below translucent colors
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888);
        for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) b.setPixel(x, y, ((x / 4 + y / 4) % 2 == 0) ? 0xFFDDDDDD : 0xFFFFFFFF);
        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
        bd.setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
        bd.setFilterBitmap(false);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{bd, g});
    }

    @Override
    protected void onClick() {
        ColorPickerDialog.show(getContext(), getTitle(), value(), def, alpha, v -> {
            if (callChangeListener(v)) {
                persistInt(v);
                notifyChanged();
            }
        });
    }

    private int lastShown = Integer.MIN_VALUE;

    /** Redraws the item when the stored value was changed elsewhere (a look, a restored backup). */
    public void shown() {
        int v = value();
        if (v != lastShown) {
            lastShown = v;
            notifyChanged();
        }
    }
}
