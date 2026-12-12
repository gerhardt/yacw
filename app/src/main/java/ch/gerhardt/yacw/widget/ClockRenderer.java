package ch.gerhardt.yacw.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import ch.gerhardt.yacw.fonts.FontManager;
import ch.gerhardt.yacw.widget.fx.FxParams;
import ch.gerhardt.yacw.widget.fx.TextFx;

/**
 * Draws the time (and optionally other texts) into bitmaps for non-SYSTEM fonts, i.e. bundled fonts and the user's
 * installed fonts, and for every element drawn with the font effects. SYSTEM fonts without effects are rendered by
 * the launcher through TextClock instead.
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
            ph.setTextAlign(Paint.Align.CENTER);
            pm.setTextAlign(Paint.Align.CENTER);
            Rect dr = new Rect();
            ph.getTextBounds("0123456789", 0, 10, dr);
            // above the digits only a small gap, like the one-row widgets
            float top = Math.min(pad - fm.ascent * 0.93f, -dr.top + WidgetUpdater.TOP_GAP * size);
            h -= pad - fm.ascent * 0.93f - top;
            float base1 = top;
            List<Piece> runs = new ArrayList<>();
            runs.add(new Piece(hours, ph, w / 2, base1, s.fxHours));
            runs.add(new Piece(minutes, pm, w / 2, base1 + lineH, s.fxMinutes));
            return render(s, w, h, runs, size);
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
        Rect r = new Rect();
        ph.getTextBounds("0123456789", 0, 10, r);
        float below = Math.max(0, r.bottom);
        if (!ampm.isEmpty()) {
            pa.getTextBounds(ampm, 0, ampm.length(), r);
            below = Math.max(below, r.bottom);
        }
        Paint pd = paint(c, s.bitmapTexts ? reg : Typeface.DEFAULT, px(c, s.dateSp), 0, false);
        float shadowRoom = s.shadow ? Math.max(1f, size / 40f) + Math.max(1f, size / 60f) : 0f;
        below = Math.min(fm.descent + pad, below + Math.max(shadowRoom, pd.getFontMetrics().descent));
        // above the digits only a small gap (the font's ascent reaches well above them), like the system fonts
        ph.getTextBounds("0123456789", 0, 10, r);
        float above = Math.min(-fm.ascent, -r.top + WidgetUpdater.TOP_GAP * size);
        if (!ampm.isEmpty()) {
            pa.getTextBounds(ampm, 0, ampm.length(), r);
            above = Math.max(above, -r.top + pad);
        }
        float h = above + below;
        float base = above;
        float x = pad;
        List<Piece> runs = new ArrayList<>();
        runs.add(new Piece(hours, ph, x, base, s.fxHours));
        x += wH;
        if (s.showColon) runs.add(new Piece(colon, pc, x, base, s.fxHours));
        x += wC;
        float mBase = base;
        if (s.smallMinutes) {
            Paint.FontMetrics mm = pm.getFontMetrics();
            float capBig = -fm.ascent * 0.72f, capSmall = -mm.ascent * 0.72f;
            if (s.smallMinutesAlign == 2) mBase = base - capBig + capSmall;            // top
            else if (s.smallMinutesAlign == 0) mBase = base - (capBig - capSmall) / 2;  // center
        }
        runs.add(new Piece(minutes, pm, x, mBase, s.fxMinutes));
        x += wM;
        if (!ampm.isEmpty()) runs.add(new Piece(" " + ampm, pa, x, base, s.fxAmPm));
        return render(s, w, h, runs, size);
    }

    /**
     * Renders a single line of text: with the time font for "Apply time font to all elements", otherwise with the
     * font a TextView would use; with the font effects if {@code fx}.
     */
    public static Bitmap text(Context c, WidgetStyle s, String text, float sp, int color, boolean fx) {
        Typeface tf = s.fontEverywhere ? FontManager.typeface(c, s.font, false) : Typeface.DEFAULT;
        Paint p = paint(c, tf, px(c, sp), color, s.shadow);
        Paint.FontMetrics fm = p.getFontMetrics();
        float pad = px(c, 2);
        float w = Math.max(1, p.measureText(text)) + 2 * pad;
        float h = fm.descent - fm.ascent + 2 * pad;
        List<Piece> runs = new ArrayList<>();
        runs.add(new Piece(text, p, pad, pad - fm.ascent, fx && s.fx != null));
        return render(s, w, h, runs, p.getTextSize());
    }

    /** Sample of the font effects ("12:34" in the time font) for the settings. */
    public static Bitmap sample(Context c, FxParams fx, String text, float sp, int color) {
        // like the hours of the widget: bold if "Bold hours" is on
        boolean bold = ch.gerhardt.yacw.Prefs.bool(c, ch.gerhardt.yacw.Prefs.BOLD_HOURS, false);
        Typeface tf = FontManager.typeface(c, FontManager.current(c), bold);
        Paint p = paint(c, tf, px(c, sp), color, false);
        Paint.FontMetrics fm = p.getFontMetrics();
        Rect r = new Rect();
        p.getTextBounds(text, 0, text.length(), r);
        float pad = px(c, 2);
        float w = p.measureText(text) + 2 * pad;
        float h = Math.max(1, r.bottom) - fm.ascent + 2 * pad;
        List<Piece> runs = new ArrayList<>();
        runs.add(new Piece(text, p, pad, pad - fm.ascent, fx != null));
        return render(fx, false, w, h, runs, p.getTextSize());
    }

    /** One piece of text at its baseline; {@code fx}: drawn with the font effects. */
    private static final class Piece {
        final String text;
        final Paint paint;
        final float x, y;
        final boolean fx;

        Piece(String text, Paint paint, float x, float y, boolean fx) {
            this.text = text;
            this.paint = paint;
            this.x = x;
            this.y = y;
            this.fx = fx;
        }
    }

    /** Last results: the fit measures the same widget several times, several widgets show the same time. */
    private static final Map<String, Bitmap> CACHE = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 8;
        }
    };

    /** What is known of a bitmap drawn with the font effects. */
    private static final class Info {
        /** How far the effects reach beyond the text (px of the shown bitmap, per side). */
        final RectF overflow;
        /** The text's own box and the font size, in bitmap px. */
        final RectF box;
        final float em;

        Info(RectF overflow, RectF box, float em) {
            this.overflow = overflow;
            this.box = box;
            this.em = em;
        }
    }

    private static final Map<Bitmap, Info> INFO = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * The room around the text of a bitmap drawn with the font effects, in px of the shown bitmap, or null. The
     * widget lets the bitmap reach this far beyond its place, so the text keeps its size and position (above and
     * below only with its faint parts: what is clearly visible keeps its room).
     */
    public static RectF overflow(Bitmap b) {
        Info i = b == null ? null : INFO.get(b);
        return i == null ? null : i.overflow;
    }

    /** Width of the fade towards the widget border, in em. */
    private static final float FADE_EM = 0.7f;
    /** Alpha (of 255) at the border from which on a fade is drawn. */
    private static final int FADE_MIN_ALPHA = 3;

    /**
     * Where the effects of an effect bitmap would be cut off by the edges of {@code visible} (bitmap px: the part
     * of the bitmap inside the widget), a copy in which they fade out before those edges; otherwise b itself.
     * Inside the text's own box only the faint parts fade (glow, fog, soft shadows), never the letters.
     */
    public static Bitmap fadeTo(Bitmap b, RectF visible) {
        Info in = b == null || visible == null ? null : INFO.get(b);
        if (in == null) return b;
        int bw = b.getWidth(), bh = b.getHeight();
        float l = Math.max(0f, visible.left), t = Math.max(0f, visible.top);
        float r = Math.min(bw, visible.right), bo = Math.min(bh, visible.bottom);
        if (r - l < 4 || bo - t < 4) return b;
        float bx = Math.min(FADE_EM * in.em, (r - l) / 3f), by = Math.min(FADE_EM * in.em, (bo - t) / 3f);
        float[] w = {
                cut(b, true, (int) Math.floor(l), t, bo) ? bx : 0,
                cut(b, false, (int) Math.floor(t), l, r) ? by : 0,
                cut(b, true, (int) Math.ceil(r) - 1, t, bo) ? bx : 0,
                cut(b, false, (int) Math.ceil(bo) - 1, l, r) ? by : 0};
        if (w[0] < 1 && w[1] < 1 && w[2] < 1 && w[3] < 1) return b;
        int[] px = new int[bw * bh];
        b.getPixels(px, 0, bw, 0, 0, bw, bh);
        RectF box = in.box;
        for (int y = 0; y < bh; y++) {
            float fy = 1f;
            if (w[1] >= 1) fy *= ramp((y + 0.5f - t) / w[1]);
            if (w[3] >= 1) fy *= ramp((bo - y - 0.5f) / w[3]);
            boolean rowInBox = y >= box.top && y < box.bottom;
            int o = y * bw;
            for (int x = 0; x < bw; x++) {
                float f = fy;
                if (w[0] >= 1) f *= ramp((x + 0.5f - l) / w[0]);
                if (w[2] >= 1) f *= ramp((r - x - 0.5f) / w[2]);
                if (f >= 1f) continue;
                int c = px[o + x], a = c >>> 24;
                if (a == 0) continue;
                // the letters themselves (nearly opaque, inside the text's box) keep their alpha
                if (rowInBox && x >= box.left && x < box.right) f += (1f - f) * ramp((a - 150) / 90f);
                px[o + x] = (Math.round(a * f) << 24) | (c & 0xFFFFFF);
            }
        }
        Bitmap out = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, bw, 0, 0, bw, bh);
        out.setDensity(b.getDensity());
        INFO.put(out, in);
        return out;
    }

    /** 0 at or below 0, 1 at or above 1, smooth in between. */
    private static float ramp(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return x * x * (3 - 2 * x);
    }

    /** Whether the effects are visible on the given column (or row) of the bitmap, between from and to. */
    private static boolean cut(Bitmap b, boolean column, int at, float from, float to) {
        int lim = column ? b.getWidth() : b.getHeight();
        if (at < 0 || at >= lim) return false;
        int a = Math.max(0, (int) from), e = Math.min(column ? b.getHeight() : b.getWidth(), (int) Math.ceil(to));
        if (e <= a) return false;
        int[] px = new int[e - a];
        if (column) b.getPixels(px, 0, 1, at, a, 1, e - a);
        else b.getPixels(px, 0, e - a, a, at, e - a, 1);
        for (int v : px) if ((v >>> 24) >= FADE_MIN_ALPHA) return true;
        return false;
    }

    private static Bitmap render(WidgetStyle s, float w, float h, List<Piece> runs, float em) {
        return render(s.fx, s.shadow, w, h, runs, em);
    }

    /** Draws the pieces into a bitmap of w × h (plus the room the effects need around the letters). */
    private static Bitmap render(FxParams fx, boolean shadow, float w, float h, List<Piece> runs, float em) {
        boolean any = false;
        for (Piece r : runs) any |= r.fx;
        if (fx == null || !any) {
            Bitmap b = create(w, h);
            Canvas cv = new Canvas(b);
            float scale = b.getWidth() / w;
            cv.scale(scale, scale);
            for (Piece r : runs) cv.drawText(r.text, r.x, r.y, r.paint);
            return b;
        }
        long minute = System.currentTimeMillis() / 60_000L;
        StringBuilder k = new StringBuilder(fx.key).append(shadow).append(w).append('x').append(h).append('|').append(em);
        if (fx.distort == FxParams.DIST_FLICKER || fx.distort == FxParams.DIST_GLITCH) k.append('|').append(minute);
        if (fx.image != null) k.append('|').append(fx.image.lastModified());
        for (Piece r : runs) {
            k.append('|').append(r.text).append(r.fx).append(r.x).append(',').append(r.y).append(',')
                    .append(r.paint.getTextSize()).append(',').append(r.paint.getColor()).append(',')
                    .append(System.identityHashCode(r.paint.getTypeface())).append(r.paint.getTextAlign());
        }
        String key = k.toString();
        synchronized (CACHE) {
            Bitmap hit = CACHE.get(key);
            if (hit != null) return hit;
        }
        RectF m = fx.margins();
        float cap = 2.5f;                                   // more is cut off at the widget border anyway
        float ml = Math.min(cap, m.left) * em, mt = Math.min(cap, m.top) * em;
        float mr = Math.min(cap, m.right) * em, mb = Math.min(cap, m.bottom) * em;
        float W = w + ml + mr, H = h + mt + mb;
        Bitmap b = create(W, H);
        float scale = b.getWidth() / W;
        // a bitmap reduced to the size limit is shown at full size all the same: the text keeps its size
        if (scale < 0.999f) b.setDensity(Math.max(1, Math.round(b.getDensity() * scale)));

        Canvas cv = new Canvas(b);
        cv.scale(scale, scale);
        cv.translate(ml, mt);
        List<TextFx.Run> fxRuns = new ArrayList<>();
        for (Piece r : runs) {
            if (r.fx) fxRuns.add(new TextFx.Run(r.text, r.paint, r.x, r.y));
            else cv.drawText(r.text, r.x, r.y, r.paint);
        }
        Matrix toPx = new Matrix();
        toPx.setTranslate(ml, mt);
        toPx.postScale(scale, scale);
        try {
            TextFx.draw(b, toPx, fxRuns, em * scale, fx, shadow, minute);
        } catch (OutOfMemoryError e) {
            // a huge widget with heavy effects: plain text rather than nothing
            Canvas plain = new Canvas(b);
            plain.concat(toPx);
            for (TextFx.Run r : fxRuns) plain.drawText(r.text, r.x, r.y, r.paint);
        }
        // what is clearly visible above and below the text (plate, outline, shadows, strong glow) keeps its room in
        // the layout, so the next line moves away; only faint parts (outer glow, fog) may overlap it
        int[] rows = solidRows(b);
        float top = mt, bottom = mb;
        if (rows != null) {
            float gap = 0.04f * em;
            float solidTop = Math.max(0f, mt - rows[0] / scale), solidBottom = Math.max(0f, (rows[1] + 1) / scale - (mt + h));
            if (solidTop > 0.5f) top = Math.max(0f, mt - Math.min(mt, solidTop + gap));
            if (solidBottom > 0.5f) bottom = Math.max(0f, mb - Math.min(mb, solidBottom + gap));
        }
        INFO.put(b, new Info(new RectF(ml, top, mr, bottom),
                new RectF(ml * scale, mt * scale, (ml + w) * scale, (mt + h) * scale), em * scale));
        synchronized (CACHE) {
            CACHE.put(key, b);
        }
        return b;
    }

    /** First and last row of the bitmap with a pixel at least half opaque, or null. */
    private static int[] solidRows(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] row = new int[w];
        int first = -1, last = -1;
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) {
                if ((row[x] >>> 24) >= 128) {
                    if (first < 0) first = y;
                    last = y;
                    break;
                }
            }
        }
        return first < 0 ? null : new int[]{first, last};
    }

    private static Bitmap create(float w, float h) {
        float f = Math.min(1f, MAX_PX / Math.max(w, h));
        return Bitmap.createBitmap(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)), Bitmap.Config.ARGB_8888);
    }
}
