package ch.gerhardt.yacw.ui.pref;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ImageView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import ch.gerhardt.yacw.R;

/** Plain preference with a color swatch on the right (e.g. "Text colors" shows the hours color). */
public class SwatchPreference extends Preference {
    private int color = 0xFFFFFFFF;

    public SwatchPreference(Context c, AttributeSet a) {
        super(c, a);
        setWidgetLayoutResource(R.layout.pref_color_swatch);
    }

    public void setColor(int c) {
        if (c != color) {
            color = c;
            notifyChanged();
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder h) {
        super.onBindViewHolder(h);
        ImageView sw = (ImageView) h.findViewById(R.id.swatch);
        if (sw != null) sw.setImageDrawable(ColorPreference.swatch(getContext(), color | 0xFF000000));
    }
}
