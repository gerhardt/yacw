package ch.gerhardt.yacw.weather;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

/** Draws a weather icon as a bitmap in one of three styles: 0 monochromatic, 1 color, 2 emoji (Unicode symbols). */
public final class WeatherIcons {
    public static final int MONO = 0, COLOR = 1, EMOJI = 2;

    private WeatherIcons() {}

    public static Bitmap bitmap(Context c, Cond cond, boolean day, int style, int monoColor, int sizePx) {
        sizePx = Math.max(8, sizePx);
        Bitmap b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        if (style == EMOJI) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(sizePx * 0.82f);
            p.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = p.getFontMetrics();
            float y = sizePx / 2f - (fm.ascent + fm.descent) / 2f;
            cv.drawText(cond.emoji(day), sizePx / 2f, y, p);
            return b;
        }
        Drawable d = ContextCompat.getDrawable(c, cond.icon(day));
        if (d == null) return b;
        d = d.mutate();
        d.setColorFilter(style == COLOR ? colorFor(cond.color(day), monoColor) : monoColor, PorterDuff.Mode.SRC_IN);
        d.setBounds(0, 0, sizePx, sizePx);
        d.draw(cv);
        return b;
    }

    /**
     * Color style: grey and white icons (clouds, fog, night sky, snow) take the text color, so they match colored
     * text; icons with a real color (sun, rain, lightning, wind) keep it.
     */
    static int colorFor(int condColor, int textColor) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(condColor, hsv);
        return hsv[1] < 0.15f ? textColor : condColor;
    }

    public static Bitmap tinted(Context c, int res, int color, int sizePx) {
        Bitmap b = Bitmap.createBitmap(Math.max(8, sizePx), Math.max(8, sizePx), Bitmap.Config.ARGB_8888);
        Drawable d = ContextCompat.getDrawable(c, res);
        if (d == null) return b;
        d = d.mutate();
        d.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        d.setBounds(0, 0, b.getWidth(), b.getHeight());
        d.draw(new Canvas(b));
        return b;
    }
}
