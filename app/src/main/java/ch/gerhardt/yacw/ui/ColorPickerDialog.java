package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.ui.pref.ColorPreference;

/** Color picker dialog with preview swatches (old / new) and hex input. */
public final class ColorPickerDialog {
    public interface Result { void onColor(int color); }

    private ColorPickerDialog() {}

    public static void show(Context c, CharSequence title, int color, int def, boolean alpha, Result r) {
        float d = c.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * d);
        box.setPadding(pad, Math.round(8 * d), pad, 0);
        ColorPickerView pv = new ColorPickerView(c, color, alpha);
        box.addView(pv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, Math.round(12 * d), 0, 0);
        ImageView oldSw = new ImageView(c), newSw = new ImageView(c);
        oldSw.setImageDrawable(ColorPreference.swatch(c, color));
        newSw.setImageDrawable(ColorPreference.swatch(c, color));
        int s = Math.round(36 * d);
        row.addView(oldSw, new LinearLayout.LayoutParams(s, s));
        TextView arrow = new TextView(c);
        arrow.setText("  →  ");
        row.addView(arrow);
        row.addView(newSw, new LinearLayout.LayoutParams(s, s));
        TextView hexLabel = new TextView(c);
        hexLabel.setText("   " + c.getString(R.string.color_hex) + " #");
        row.addView(hexLabel);
        EditText hex = new EditText(c);
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setSingleLine();
        hex.setText(fmt(color, alpha));
        row.addView(hex, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(row);
        final boolean[] internal = {false};
        pv.setListener(col -> {
            newSw.setImageDrawable(ColorPreference.swatch(c, col));
            internal[0] = true;
            hex.setText(fmt(col, alpha));
            internal[0] = false;
        });
        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int x, int y) {}
            public void onTextChanged(CharSequence a, int b, int x, int y) {}
            public void afterTextChanged(Editable e) {
                if (internal[0]) return;
                String t = e.toString().trim();
                if (t.length() != (alpha ? 8 : 6)) return;
                try {
                    long v = Long.parseLong(t, 16);
                    int col = alpha ? (int) v : (int) (0xFF000000L | v);
                    pv.setColor(col);
                    newSw.setImageDrawable(ColorPreference.swatch(c, col));
                } catch (NumberFormatException ignored) {
                }
            }
        });
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setView(box)
                .setPositiveButton(R.string.ok, (dd, w) -> r.onColor(pv.color()))
                .setNeutralButton(R.string.use_defaults, (dd, w) -> r.onColor(def))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static String fmt(int c, boolean alpha) {
        return alpha ? String.format(Locale.US, "%08X", c) : String.format(Locale.US, "%06X", c & 0xFFFFFF);
    }
}
