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
            if (centered(s)) {
                // each line centered by what is drawn, not by the advance (a font's "1" often leans to one side)
                List<Piece> c2 = new ArrayList<>();
                for (Piece r : runs) c2.add(centerInk(java.util.Collections.singletonList(r), w).get(0));
                runs = c2;
            }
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
        // centered by what is drawn, not by the advance widths: a font's "1" often leaves its room on one side
        if (centered(s)) runs = centerInk(runs, w);
        return render(s, w, h, runs, size);
    }

    private static boolean centered(WidgetStyle s) {
        return (s.hGravity & android.view.Gravity.HORIZONTAL_GRAVITY_MASK) == android.view.Gravity.CENTER_HORIZONTAL;
    }

    /** The runs moved sideways so that their ink is centered in {@code w}; the box itself keeps its width. */
    private static List<Piece> centerInk(List<Piece> runs, float w) {
        float l = Float.MAX_VALUE, r = -Float.MAX_VALUE;
        Rect b = new Rect();
        for (Piece p : runs) {
            if (p.text.trim().isEmpty()) continue;
            p.paint.getTextBounds(p.text, 0, p.text.length(), b);
            if (b.isEmpty()) continue;
            float x0 = p.x;
            Paint.Align a = p.paint.getTextAlign();
            if (a != Paint.Align.LEFT) {
                float adv = p.paint.measureText(p.text);
                x0 -= a == Paint.Align.CENTER ? adv / 2 : adv;
            }
            l = Math.min(l, x0 + b.left);
            r = Math.max(r, x0 + b.right);
        }
        if (l > r) return runs;
        float dx = w / 2 - (l + r) / 2;
        if (Math.abs(dx) < 0.5f) return runs;
        List<Piece> out = new ArrayList<>(runs.size());
        for (Piece p : runs) out.add(new Piece(p.text, p.paint, p.x + dx, p.y, p.fx));
        return out;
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
        return sample(c, fx, text, sp, color, false);
    }

    /** {@code shadow}: with the widget's text shadow, as on the home screen. */
    public static Bitmap sample(Context c, FxParams fx, String text, float sp, int color, boolean shadow) {
        // like the hours of the widget: bold if "Bold hours" is on
        boolean bold = ch.gerhardt.yacw.Prefs.bool(c, ch.gerhardt.yacw.Prefs.BOLD_HOURS, false);
        Typeface tf = FontManager.typeface(c, FontManager.current(c), bold);
        Paint p = paint(c, tf, px(c, sp), color, shadow && fx == null);
        Paint.FontMetrics fm = p.getFontMetrics();
        Rect r = new Rect();
        p.getTextBounds(text, 0, text.length(), r);
        float pad = px(c, 2);
        float w = p.measureText(text) + 2 * pad;
        float h = Math.max(1, r.bottom) - fm.ascent + 2 * pad;
        List<Piece> runs = new ArrayList<>();
        runs.add(new Piece(text, p, pad, pad - fm.ascent, fx != null));
        Bitmap b = render(fx, shadow, w, h, runs, p.getTextSize());
        // a window of fixed size around the text: the picture is scaled to fit its view, so the room of a strong glow
        // or fog would make the letters smaller. What reaches beyond the window fades out before its edges.
        float em = p.getTextSize();
        Info in = INFO.get(b);
        float k = in != null ? in.em / em : b.getWidth() / w;
        RectF box = in != null ? in.box : new RectF(0, 0, b.getWidth(), b.getHeight());
        RectF win = new RectF(box.left - SAMPLE_MX * em * k, box.top - SAMPLE_MY * em * k,
                box.right + SAMPLE_MX * em * k, box.bottom + SAMPLE_MY * em * k);
        Bitmap src = in != null ? fadeTo(b, win) : b;
        Bitmap out = Bitmap.createBitmap(Math.max(1, Math.round(win.width())), Math.max(1, Math.round(win.height())), Bitmap.Config.ARGB_8888);
        // same density first: a canvas scales a bitmap of another density while drawing it
        out.setDensity(src.getDensity());
        new Canvas(out).drawBitmap(src, -win.left, -win.top, null);
        return out;
    }

    /** Room around the text of a sample, in em: sideways, above and below. */
    private static final float SAMPLE_MX = 0.6f, SAMPLE_MY = 0.32f;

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
        /** Alpha of what must not fade (letters, outline, shadows, depth), same size as the bitmap; or null. */
        final Bitmap solid;

        Info(RectF overflow, RectF box, float em, Bitmap solid) {
            this.overflow = overflow;
            this.box = box;
            this.em = em;
            this.solid = solid;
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
    /** How far a fade at the widget border may reach into the text's own box, in em. */
    private static final float FADE_IN_EM = 0.15f;
    /** How much further glow and fog may reach on the side opposite a cut, in em. */
    private static final float SPREAD_EM = 0.4f;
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
        // glow and fog stay about centered on the text: where one side is cut at the border, the opposite side reaches
        // only a little further. Each fade uses the room beside the text and reaches only a little into it, so the
        // effects keep their strength around the letters.
        RectF tb = in.box;
        float reach = SPREAD_EM * in.em, into = FADE_IN_EM * in.em, longest = FADE_EM * in.em;
        if (w[0] >= 1 || w[2] >= 1) {
            float dl = Math.max(0f, tb.left - l), dr = Math.max(0f, r - tb.right);
            float cut = Math.min(w[0] >= 1 ? dl : Float.MAX_VALUE, w[2] >= 1 ? dr : Float.MAX_VALUE);
            float el = Math.min(dl, cut + reach), er = Math.min(dr, cut + reach);
            w[0] = w[0] >= 1 || el < dl - 0.5f ? Math.min(longest, el + into) : 0f;
            w[2] = w[2] >= 1 || er < dr - 0.5f ? Math.min(longest, er + into) : 0f;
            l = Math.max(l, tb.left - el);
            r = Math.min(r, tb.right + er);
        }
        if (w[1] >= 1 || w[3] >= 1) {
            float dt = Math.max(0f, tb.top - t), db = Math.max(0f, bo - tb.bottom);
            float cut = Math.min(w[1] >= 1 ? dt : Float.MAX_VALUE, w[3] >= 1 ? db : Float.MAX_VALUE);
            float et = Math.min(dt, cut + reach), eb = Math.min(db, cut + reach);
            w[1] = w[1] >= 1 || et < dt - 0.5f ? Math.min(longest, et + into) : 0f;
            w[3] = w[3] >= 1 || eb < db - 0.5f ? Math.min(longest, eb + into) : 0f;
            t = Math.max(t, tb.top - et);
            bo = Math.min(bo, tb.bottom + eb);
        }
        int[] px = new int[bw * bh];
        b.getPixels(px, 0, bw, 0, 0, bw, bh);
        RectF box = in.box;
        int[] keep = null;
        if (in.solid != null && in.solid.getWidth() == bw && in.solid.getHeight() == bh) {
            keep = new int[bw * bh];
            in.solid.getPixels(keep, 0, bw, 0, 0, bw, bh);
        }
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
                int na;
                if (keep != null) {
                    // the letters, outline, shadows and depth keep their alpha; glow and fog around them fade
                    na = Math.round(a * f);
                    int k = keep[o + x] >>> 24;
                    if (k > na) na = Math.min(a, k);
                } else {
                    // without a mask: what is nearly opaque inside the text's box counts as the letters
                    if (rowInBox && x >= box.left && x < box.right) f += (1f - f) * ramp((a - 150) / 90f);
                    na = Math.round(a * f);
                }
                px[o + x] = (na << 24) | (c & 0xFFFFFF);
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
        int[] rows;
        Bitmap[] solid = new Bitmap[1];
        try {
            rows = TextFx.draw(b, toPx, fxRuns, em * scale, fx, shadow, minute, solid);
        } catch (OutOfMemoryError e) {
            // a huge widget with heavy effects: plain text rather than nothing
            Canvas plain = new Canvas(b);
            plain.concat(toPx);
            for (TextFx.Run r : fxRuns) plain.drawText(r.text, r.x, r.y, r.paint);
            rows = TextFx.solidBounds(b, 128);
            solid[0] = null;
        }
        // what is clearly visible outside the text's box (plate, outline, shadows, depth) keeps its room in the
        // layout, so the next line moves away and the widget border does not cut it; glow, fog and blur may overlap
        // and never make the text smaller
        float top = mt, bottom = mb, left = ml, right = mr;
        if (rows != null) {
            float gap = 0.04f * em;
            float solidTop = Math.max(0f, mt - rows[0] / scale), solidBottom = Math.max(0f, (rows[1] + 1) / scale - (mt + h));
            if (solidTop > 0.5f) top = Math.max(0f, mt - Math.min(mt, solidTop + gap));
            if (solidBottom > 0.5f) bottom = Math.max(0f, mb - Math.min(mb, solidBottom + gap));
            float solidLeft = Math.max(0f, ml - rows[2] / scale), solidRight = Math.max(0f, (rows[3] + 1) / scale - (ml + w));
            if (solidLeft > 0.5f) left = Math.max(0f, ml - Math.min(ml, solidLeft + gap));
            if (solidRight > 0.5f) right = Math.max(0f, mr - Math.min(mr, solidRight + gap));
        }
        // a bitmap reduced to the size limit is shown at full size all the same: the text keeps its size. Only now,
        // once all is drawn: a canvas scales every bitmap drawn into it by the density ratio
        if (scale < 0.999f) b.setDensity(Math.max(1, Math.round(b.getDensity() * scale)));
        INFO.put(b, new Info(new RectF(left, top, right, bottom),
                new RectF(ml * scale, mt * scale, (ml + w) * scale, (mt + h) * scale), em * scale, solid[0]));
        synchronized (CACHE) {
            CACHE.put(key, b);
        }
        return b;
    }

    private static Bitmap create(float w, float h) {
        float f = Math.min(1f, MAX_PX / Math.max(w, h));
        return Bitmap.createBitmap(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)), Bitmap.Config.ARGB_8888);
    }
}
