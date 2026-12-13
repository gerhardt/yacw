package ch.gerhardt.yacw.ui.pref;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;

import ch.gerhardt.yacw.R;

/** Integer preference edited with a slider dialog; summary "Current: 12 dp". */
public class SliderPreference extends Preference {
    private final int min, max, def;
    private final String unit;

    public SliderPreference(Context c, AttributeSet attrs) {
        super(c, attrs);
        TypedArray a = c.obtainStyledAttributes(attrs, R.styleable.SliderPreference);
        min = a.getInt(R.styleable.SliderPreference_minValue, 0);
        max = a.getInt(R.styleable.SliderPreference_maxValue, 100);
        def = a.getInt(R.styleable.SliderPreference_defValue, min);
        String u = a.getString(R.styleable.SliderPreference_unit);
        unit = u == null ? "" : u;
        a.recycle();
        setDefaultValue(def);
        setSummaryProvider(p -> getContext().getString(R.string.current_s, format(value())));
    }

    /** For screens built in code. */
    public SliderPreference(Context c, String key, int title, int min, int max, int def, String unit) {
        super(c);
        this.min = min;
        this.max = max;
        this.def = def;
        this.unit = unit == null ? "" : unit;
        setKey(key);
        setTitle(title);
        setIconSpaceReserved(false);
        setDefaultValue(def);
        setSummaryProvider(p -> getContext().getString(R.string.current_s, format(value())));
    }

    @Override
    protected Object onGetDefaultValue(TypedArray a, int index) {
        return a.getInt(index, def);
    }

    @Override
    protected void onSetInitialValue(Object d) {
        if (!getSharedPreferences().contains(getKey())) persistInt(d instanceof Integer ? (Integer) d : def);
    }

    public int value() {
        return getPersistedInt(def);
    }

    private String format(int v) {
        return unit.equals("%") ? v + "%" : Integer.toString(v);
    }

    public void set(int v) {
        if (callChangeListener(v)) {
            persistInt(v);
            notifyChanged();
        }
    }

    @Override
    protected void onClick() {
        Context c = getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * c.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView label = new TextView(c);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(18);
        Slider s = new Slider(c);
        s.setValueFrom(min);
        s.setValueTo(max);
        s.setStepSize(1);
        s.setValue(Math.max(min, Math.min(max, value())));
        label.setText(format(value()));
        s.addOnChangeListener((sl, v, user) -> label.setText(format((int) v)));
        box.addView(label);
        box.addView(s);
        new MaterialAlertDialogBuilder(c)
                .setTitle(getTitle())
                .setView(box)
                .setPositiveButton(R.string.ok, (d, w) -> set((int) s.getValue()))
                .setNeutralButton(R.string.use_defaults, (d, w) -> set(def))
                .setNegativeButton(R.string.cancel, null)
                .show();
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
