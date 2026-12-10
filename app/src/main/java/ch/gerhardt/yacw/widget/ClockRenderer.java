package ch.gerhardt.yacw.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.format.DateFormat;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import ch.gerhardt.yacw.fonts.FontManager;

/**
 * Draws the time (and optionally other texts) into bitmaps for non-SYSTEM fonts, i.e. bundled fonts and the user's
 * installed fonts. SYSTEM fonts are rendered by the launcher through TextClock instead.
 */
public final class ClockRenderer {
    private static final int SHADOW = 0xB0000000;
    private static final int MAX_PX = 1400;

    private ClockRenderer() {}

    private static float px(Context c, float sp) {
        return sp * c.getResources().getDisplayMetrics().scaledDensity;
    }

    private static Paint paint(Context c, Typeface tf, float sizePx, int color, boolean shadow) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(tf);
        p.setTextSize(sizePx);
        p.setColor(color);
        if (shadow) p.setShadowLayer(Math.max(1f, sizePx / 40f), 0, Math.max(1f, sizePx / 60f), SHADOW);
        return p;
    }

    /** Renders the time for {@code tz} (null = device zone). */
    public static Bitmap time(Context c, WidgetStyle s, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz == null ? TimeZone.getDefault() : tz);
        String hours = DateFormat.format(s.hourPattern(), cal).toString();
        String minutes = DateFormat.format("mm", cal).toString();
        String ampm = s.showAmPm && !s.ampmInDate ? DateFormat.format("a", cal).toString() : "";
        ampm = s.amCapital ? ampm.toUpperCase(Locale.getDefault()) : ampm.toLowerCase(Locale.getDefault());
        Typeface reg = FontManager.typeface(c, s.font, false);
        Typeface bold = FontManager.typeface(c, s.font, true);
        float size = px(c, s.timeSp);
        float pad = size * 0.06f;

        if (s.type == WidgetType.TALL) {
            Paint ph = paint(c, s.boldHours ? bold : reg, size, s.cHours, s.shadow);
            Paint pm = paint(c, s.boldMinutes ? bold : reg, size, s.cMin, s.shadow);
            Paint.FontMetrics fm = ph.getFontMetrics();
            float lineH = (fm.descent - fm.ascent) * 0.86f;
            float w = Math.max(ph.measureText(hours), pm.measureText(minutes)) + 2 * pad;
            float h = lineH * 2 + 2 * pad;
            Bitmap b = create(w, h);
            Canvas cv = new Canvas(b);
            float scale = b.getWidth() / w;
            cv.scale(scale, scale);
            ph.setTextAlign(Paint.Align.CENTER);
            pm.setTextAlign(Paint.Align.CENTER);
            float base1 = pad - fm.ascent * 0.93f;
            cv.drawText(hours, w / 2, base1, ph);
            cv.drawText(minutes, w / 2, base1 + lineH, pm);
            return b;
        }

        Paint ph = paint(c, s.boldHours ? bold : reg, size, s.cHours, s.shadow);
        Paint pc = paint(c, s.boldColon ? bold : reg, size, s.cHours, s.shadow);
        float minSize = s.smallMinutes ? size * 0.5f : size;
        Paint pm = paint(c, s.boldMinutes ? bold : reg, minSize, s.cMin, s.shadow);
        Paint pa = paint(c, reg, size * 0.3f, s.cAmPm, s.shadow);
        String colon = s.showColon ? ":" : " ";
        float wH = ph.measureText(hours), wC = pc.measureText(colon), wM = pm.measureText(minutes);
        float wA = ampm.isEmpty() ? 0 : pa.measureText(" " + ampm);
        Paint.FontMetrics fm = ph.getFontMetrics();
        float w = wH + wC + wM + wA + 2 * pad;
        // Below the baseline only what is drawn there (digits rarely go below it; "pm" does) plus the date's own
        // descent, so the gap to the date is as large as the gap between the small text rows.
        android.graphics.Rect r = new android.graphics.Rect();
        ph.getTextBounds("0123456789", 0, 10, r);
        float below = Math.max(0, r.bottom);
        if (!ampm.isEmpty()) {
            pa.getTextBounds(ampm, 0, ampm.length(), r);
            below = Math.max(below, r.bottom);
        }
        Paint pd = paint(c, s.bitmapTexts ? reg : Typeface.DEFAULT, px(c, s.dateSp), 0, false);
        float shadowRoom = s.shadow ? Math.max(1f, size / 40f) + Math.max(1f, size / 60f) : 0f;
        below = Math.min(fm.descent + pad, below + Math.max(shadowRoom, pd.getFontMetrics().descent));
        float h = pad - fm.ascent + below;
        Bitmap b = create(w, h);
        Canvas cv = new Canvas(b);
        float scale = b.getWidth() / w;
        cv.scale(scale, scale);
        float base = pad - fm.ascent;
        float x = pad;
        cv.drawText(hours, x, base, ph);
        x += wH;
        cv.drawText(colon, x, base, pc);
        x += wC;
        float mBase = base;
        if (s.smallMinutes) {
            Paint.FontMetrics mm = pm.getFontMetrics();
            float capBig = -fm.ascent * 0.72f, capSmall = -mm.ascent * 0.72f;
            if (s.smallMinutesAlign == 2) mBase = base - capBig + capSmall;            // top
            else if (s.smallMinutesAlign == 0) mBase = base - (capBig - capSmall) / 2;  // center
        }
        cv.drawText(minutes, x, mBase, pm);
        x += wM;
        if (!ampm.isEmpty()) cv.drawText(" " + ampm, x, base, pa);
        return b;
    }

    /** Renders a single line of text with the time font (for "Apply time font to all elements"). */
    public static Bitmap text(Context c, WidgetStyle s, String text, float sp, int color) {
        Typeface reg = FontManager.typeface(c, s.font, false);
        Paint p = paint(c, reg, px(c, sp), color, s.shadow);
        Paint.FontMetrics fm = p.getFontMetrics();
        float pad = px(c, 2);
        float w = Math.max(1, p.measureText(text)) + 2 * pad;
        float h = fm.descent - fm.ascent + 2 * pad;
        Bitmap b = create(w, h);
        Canvas cv = new Canvas(b);
        float scale = b.getWidth() / w;
        cv.scale(scale, scale);
        cv.drawText(text, pad, pad - fm.ascent, p);
        return b;
    }

    private static Bitmap create(float w, float h) {
        float f = Math.min(1f, MAX_PX / Math.max(w, h));
        return Bitmap.createBitmap(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)), Bitmap.Config.ARGB_8888);
    }
}
