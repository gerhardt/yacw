package ch.gerhardt.yacw.widget.fx;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Draws text with the font effects into a bitmap. The letters are first drawn plainly; the shape may then be
 * changed (pixelated, melting, …), filled (gradient, pattern, metal, contour lines, …), outlined (computed from a
 * distance map of the letters), lit (shine, emboss), and placed on top of depth, glow and fog layers.
 * Everything is a still picture: the widget is redrawn once a minute at most.
 */
public final class TextFx {
    private TextFx() {}

    /** One piece of text with its paint, at a baseline position (before the bitmap's scale). */
    public static final class Run {
        public final String text;
        public final Paint paint;
        public final float x, y;

        public Run(String text, Paint paint, float x, float y) {
            this.text = text;
            this.paint = paint;
            this.x = x;
            this.y = y;
        }
    }

    /**
     * Draws the runs with the effects onto {@code out}. {@code toPx} maps run coordinates to pixels of out,
     * {@code em} is the text size in pixels. The transparency of the first run's colour applies to the whole result.
     * Returns the first and last row of out that the solid parts cover (letters, outlines, plate, shadows and depth,
     * at least half opaque; not glow, fog and blur, which may overlap the next line), or null.
     */
    public static int[] draw(Bitmap out, Matrix toPx, List<Run> runs, float em, FxParams p, boolean textShadow, long minute,
                             Bitmap[] solidMask) {
        if (runs.isEmpty()) return null;
        final int W = out.getWidth(), H = out.getHeight(), N = W * H;
        em = Math.max(4f, em);

        // ---- 1. the letters in their own colours, and a box per character
        Bitmap col = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cc = new Canvas(col);
        cc.concat(toPx);
        int alpha = Color.alpha(runs.get(0).paint.getColor());
        int own = runs.get(0).paint.getColor() | 0xFF000000;
        List<RectF> boxes = new ArrayList<>();
        Rect tb = new Rect();
        for (Run r : runs) {
            Paint pp = new Paint(r.paint);
            pp.clearShadowLayer();
            pp.setColor(r.paint.getColor() | 0xFF000000);
            cc.drawText(r.text, r.x, r.y, pp);
            float[] wd = new float[r.text.length()];
            pp.getTextWidths(r.text, wd);
            float total = 0;
            for (float f : wd) total += f;
            float x = r.x;
            if (pp.getTextAlign() == Paint.Align.CENTER) x -= total / 2;
            else if (pp.getTextAlign() == Paint.Align.RIGHT) x -= total;
            for (int i = 0; i < wd.length; i++) {
                char ch = r.text.charAt(i);
                if (!Character.isWhitespace(ch) && !Character.isLowSurrogate(ch)) {
                    pp.getTextBounds(r.text, i, i + 1, tb);
                    RectF b = tb.isEmpty() ? new RectF(x, r.y - pp.getTextSize() * 0.7f, x + wd[i], r.y)
                            : new RectF(x + tb.left, r.y + tb.top, x + tb.right, r.y + tb.bottom);
                    toPx.mapRect(b);
                    boxes.add(b);
                }
                x += wd[i];
            }
        }
        if (boxes.isEmpty()) return null;
        RectF[] bx = boxes.toArray(new RectF[0]);

        // ---- 2. shape changes
        if (p.distort == FxParams.DIST_DIZZY) col = dizzy(col, em, p.distortAmount / 100f);
        int[] px = new int[N];
        col.getPixels(px, 0, W, 0, 0, W, H);
        float amt = p.distortAmount / 100f;
        switch (p.distort) {
            case FxParams.DIST_PIXEL: pixelate(px, W, H, Math.max(2, Math.round(em * (0.025f + amt * 0.11f)))); break;
            case FxParams.DIST_MELT: melt(px, W, H, em, amt); break;
            case FxParams.DIST_BRUSH: brush(px, W, H, em, amt, own); break;
            case FxParams.DIST_GLITCH: glitch(px, W, H, em, amt, minute); break;
            default: break;
        }
        float[] a = new float[N];
        int minX = W, minY = H, maxX = -1, maxY = -1;
        for (int i = 0; i < N; i++) {
            a[i] = (px[i] >>> 24) / 255f;
            if (a[i] > 0.02f) {
                int x = i % W, y = i / W;
                if (x < minX) minX = x;
                if (x > maxX) maxX = x;
                if (y < minY) minY = y;
                if (y > maxY) maxY = y;
            }
        }
        if (maxX < 0) return null;
        RectF bbox = new RectF(minX, minY, maxX + 1, maxY + 1);

        // ---- 3. distance map (outlines, contour lines, spiral, bevels)
        boolean metal = p.fill == FxParams.FILL_METAL;
        boolean needSd = p.fill == FxParams.FILL_CONTOUR || p.fill == FxParams.FILL_SPIRAL || metal
                || p.outline != FxParams.OUTLINE_NONE || p.depth == FxParams.DEPTH_EMBOSS;
        float[] sd = needSd ? signedDistance(a, W, H) : null;

        // ---- 4. fill colours
        boolean outsideFill = p.cutout || (p.outlineMode == FxParams.OMODE_FILL && p.outline != FxParams.OUTLINE_NONE);
        int[] fill = fill(p, px, a, sd, W, H, em, bbox, bx, own, outsideFill);

        // ---- 5. lighting, outlines: the main layer
        float ow = Math.max(1f, p.outlineEm() * em);
        float period = Math.max(4f, p.outlinePeriod / 100f * em);
        float bevel = p.depth == FxParams.DEPTH_EMBOSS ? em * (0.02f + p.depthAmount / 100f * 0.1f) : metal ? em * 0.045f : 0f;
        float gain = p.depth == FxParams.DEPTH_EMBOSS ? 1.1f : 0.8f;
        float[] light = p.dir();
        float lx = -light[0], ly = -light[1];
        boolean shine = p.depth == FxParams.DEPTH_SHINE;
        float shineAmt = 0.35f + p.depthAmount / 100f * 0.55f;
        int[] main = new int[N];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = y * W + x;
                float ai = a[i];
                // text
                float ta = 0f, tr = 0, tg = 0, tbl = 0;
                if (ai > 0f && p.outline != FxParams.OUTLINE_ONLY && p.fill != FxParams.FILL_NONE) {
                    int f = fill[i];
                    if (p.outline == FxParams.OUTLINE_INWARD && sd != null) f = inward(p, f, sd[i], ow, x, y, period);
                    if (bevel > 0f && sd != null) f = bevel(f, sd, W, H, x, y, bevel, gain, lx, ly);
                    if (shine) f = shine(f, x, y, bx, em, shineAmt);
                    ta = ai * (f >>> 24) / 255f;
                    tr = (f >> 16) & 255;
                    tg = (f >> 8) & 255;
                    tbl = f & 255;
                }
                // outline below the text
                float oa = 0f;
                int oc = 0;
                if (sd != null && p.outline != FxParams.OUTLINE_NONE && p.outline != FxParams.OUTLINE_INWARD) {
                    float d = sd[i];
                    switch (p.outline) {
                        case FxParams.OUTLINE_AROUND:
                            // around the letters only: transparent parts of the fill must not show the outline inside
                            oa = clamp(d + ow + 0.5f) * clamp(1.5f - d);
                            if (oa > 0f) oc = outlineColor(p, fill, i, x, y, period);
                            break;
                        case FxParams.OUTLINE_ONLY:
                            oa = clamp(ow / 2f + 0.5f - Math.abs(d));
                            if (oa > 0f) oc = outlineColor(p, fill, i, x, y, period);
                            break;
                        case FxParams.OUTLINE_RINGS: {
                            if (d < 0.5f) {
                                float r = Math.max(0f, -d) / ow;
                                int k = (int) r;
                                if (k < p.rings) {
                                    oc = ringColor(p, fill, i, k, x, y, period);
                                    float e = Math.min(r - k, k + 1 - r) * ow;        // px to the ring border
                                    if (e < 0.5f) {
                                        int nk = (r - k) < 0.5f ? k - 1 : k + 1;
                                        int nc = nk < 0 || nk >= p.rings ? 0 : ringColor(p, fill, i, nk, x, y, period);
                                        if (nk >= 0) oc = FxPalette.mix(nc, oc, 0.5f + e);
                                    }
                                    oa = (oc >>> 24) / 255f;
                                    oc |= 0xFF000000;
                                }
                            }
                            break;
                        }
                        default: break;
                    }
                    if (oa > 0f && p.outline != FxParams.OUTLINE_RINGS) {
                        oa *= (oc >>> 24) / 255f;
                    }
                }
                float outA = ta + oa * (1 - ta);
                if (outA <= 0.001f) continue;
                float wo = oa * (1 - ta);
                int r = Math.round((tr * ta + ((oc >> 16) & 255) * wo) / outA);
                int g = Math.round((tg * ta + ((oc >> 8) & 255) * wo) / outA);
                int b = Math.round((tbl * ta + (oc & 255) * wo) / outA);
                main[i] = (Math.round(outA * 255) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
            }
        }
        // a broken neon sign dims whole finished letters (outline included), so the glow follows
        if (p.distort == FxParams.DIST_FLICKER) flicker(main, W, H, bx, em, minute);
        Bitmap body = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        body.setPixels(main, 0, W, 0, 0, W, H);

        // ---- 6. cut-out: a plate with the fill, the letters punched out
        if (p.cutout) body = cutout(body, fill, W, H, em, p.plateEm());

        // ---- 7. layers below and above
        Bitmap res = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas rc = new Canvas(res);
        // without a fill the shadows, the 3D sides and the glow still come from the whole letters (and outline)
        Bitmap shape = body;
        if (p.fill == FxParams.FILL_NONE && !p.cutout) {
            int[] sh = new int[N];
            for (int i = 0; i < N; i++) sh[i] = Math.max(Math.round(a[i] * 255), main[i] >>> 24) << 24;
            shape = Bitmap.createBitmap(sh, W, H, Bitmap.Config.ARGB_8888);
        }
        Bitmap mask = shape.extractAlpha();
        Paint mp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        // glow and fog start from the letters, or from a band of fixed width along their edges (same for thin and thick lines)
        Bitmap halo = (p.glow > 0 || p.fog > 0) && p.halo == FxParams.HALO_EVEN ? band(shape, W, H, p.haloBandEm() * em) : shape;
        Bitmap fog = null;
        if (p.fog > 0) {
            fog = fog(halo, W, H, em, p);
            rc.drawBitmap(fog, 0, 0, null);
        }
        float d = p.depthEm() * em;
        float[] v = p.dir();
        // shadows and depth go to a layer of their own: they count as solid, the fog below them does not
        Bitmap under = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas uc = new Canvas(under);
        switch (p.depth) {
            case FxParams.DEPTH_3D: {
                int n = Math.max(1, Math.min(90, Math.round(d)));
                float step = d / n;
                for (int k = n; k >= 1; k--) {
                    float t = k / (float) n;
                    int c = t < 0.5f ? FxPalette.mix(p.depthColor, 0xFFFFFFFF, 0.18f * (1 - 2 * t))
                            : FxPalette.mix(p.depthColor, 0xFF000000, 0.4f * (2 * t - 1));
                    mp.setColor(c | 0xFF000000);
                    mp.setAlpha(Color.alpha(p.depthColor));
                    uc.drawBitmap(mask, v[0] * k * step, v[1] * k * step, mp);
                }
                break;
            }
            case FxParams.DEPTH_LONG: {
                int n = Math.max(1, Math.min(120, Math.round(d)));
                float step = d / n;
                for (int k = n; k >= 1; k--) {
                    mp.setColor(p.depthColor | 0xFF000000);
                    mp.setAlpha(Math.round(Color.alpha(p.depthColor) * 0.55f * (1f - (k - 1) / (float) n)));
                    uc.drawBitmap(mask, v[0] * k * step, v[1] * k * step, mp);
                }
                break;
            }
            case FxParams.DEPTH_SOFT: {
                int[] off = new int[2];
                Paint bp = new Paint();
                bp.setMaskFilter(new BlurMaskFilter(Math.max(1f, d * 0.8f), BlurMaskFilter.Blur.NORMAL));
                Bitmap sh = shape.extractAlpha(bp, off);
                mp.setColor(p.depthColor | 0xFF000000);
                mp.setAlpha(Math.round(Color.alpha(p.depthColor) * 0.8f));
                uc.drawBitmap(sh, off[0] + v[0] * d, off[1] + v[1] * d, mp);
                break;
            }
            case FxParams.DEPTH_HARD:
                mp.setColor(p.depthColor | 0xFF000000);
                mp.setAlpha(Color.alpha(p.depthColor));
                uc.drawBitmap(mask, v[0] * d, v[1] * d, mp);
                break;
            default:
                if (textShadow && p.glow == 0 && !p.cutout) {
                    // the widget's plain text shadow follows what is drawn: hollow or invisible letters get no dark inside
                    int[] off = new int[2];
                    Paint bp = new Paint();
                    bp.setMaskFilter(new BlurMaskFilter(Math.max(1f, em / 40f), BlurMaskFilter.Blur.NORMAL));
                    Bitmap sh = body.extractAlpha(bp, off);
                    mp.setColor(0xFF000000);
                    mp.setAlpha(0xB0);
                    uc.drawBitmap(sh, off[0], off[1] + Math.max(1f, em / 60f), mp);
                }
        }
        rc.drawBitmap(under, 0, 0, null);
        int[] solid = union(solidRows(under, alpha), solidRows(body, alpha));
        if (solidMask != null) {
            // what must never fade at the widget border: letters, outline, shadows, depth (not glow, fog, blur)
            Bitmap m = Bitmap.createBitmap(W, H, Bitmap.Config.ALPHA_8);
            Canvas mc = new Canvas(m);
            Paint mp2 = new Paint();
            mp2.setAlpha(alpha);
            mc.drawBitmap(under, 0, 0, mp2);
            mc.drawBitmap(body, 0, 0, mp2);
            solidMask[0] = m;
        }
        if (p.glow > 0) {
            int[] off = new int[2];
            Paint bp = new Paint();
            bp.setMaskFilter(new BlurMaskFilter(Math.max(1f, p.glowEm() * em), BlurMaskFilter.Blur.NORMAL));
            Bitmap gl = halo.extractAlpha(bp, off);
            mp.setColor(p.glowColor | 0xFF000000);
            mp.setAlpha(Color.alpha(p.glowColor));
            int times = p.glow > 66 ? 3 : p.glow > 33 ? 2 : 1;
            for (int k = 0; k < times; k++) rc.drawBitmap(gl, off[0], off[1], mp);
        }
        rc.drawBitmap(body, 0, 0, null);
        if (shine) sparkles(rc, bx, em, shineAmt);
        if (fog != null) {
            Paint fp = new Paint();
            fp.setAlpha(70);
            rc.drawBitmap(fog, 0, 0, fp);
        }
        if (p.blur > 0) blur(res, Math.max(1, Math.round(p.blurEm() * em)));
        if (p.motion > 0) res = motion(res, p.motionEm() * em);

        Paint op = new Paint(Paint.FILTER_BITMAP_FLAG);
        op.setAlpha(alpha);
        new Canvas(out).drawBitmap(res, 0, 0, op);
        return solid;
    }

    /**
     * First and last row, then first and last column, with a pixel at least half opaque once the whole result is
     * drawn at {@code alpha}, or null.
     */
    private static int[] solidRows(Bitmap b, int alpha) {
        if (alpha < 128) return null;
        return solidBounds(b, (128 * 255 + alpha - 1) / alpha);
    }

    /** First and last row, then first and last column, with a pixel of at least alpha {@code min}, or null. */
    public static int[] solidBounds(Bitmap b, int min) {
        int w = b.getWidth(), h = b.getHeight();
        int[] row = new int[w];
        int top = -1, bottom = -1, left = w, right = -1;
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            int x0 = -1, x1 = -1;
            for (int x = 0; x < w; x++) {
                if ((row[x] >>> 24) >= min) {
                    if (x0 < 0) x0 = x;
                    x1 = x;
                }
            }
            if (x0 < 0) continue;
            if (top < 0) top = y;
            bottom = y;
            left = Math.min(left, x0);
            right = Math.max(right, x1);
        }
        return top < 0 ? null : new int[]{top, bottom, left, right};
    }

    private static int[] union(int[] a, int[] b) {
        if (a == null) return b;
        if (b == null) return a;
        return new int[]{Math.min(a[0], b[0]), Math.max(a[1], b[1]), Math.min(a[2], b[2]), Math.max(a[3], b[3])};
    }

    // ------------------------------------------------------------------ fill
    private static int[] fill(FxParams p, int[] px, float[] a, float[] sd, int W, int H, float em, RectF bbox, RectF[] bx,
                              int own, boolean outside) {
        int N = W * H;
        int[] f = new int[N];
        switch (p.fill) {
            case FxParams.FILL_GRADIENT:
                shaderFill(f, W, H, gradientShader(p, bbox));
                return f;
            case FxParams.FILL_IMAGE: {
                Shader s = imageShader(p, bbox);
                if (s != null) {
                    shaderFill(f, W, H, s);
                    return f;
                }
                break;
            }
            case FxParams.FILL_METAL: {
                int[] lut = FxPalette.metalLut(p.metal);
                boolean brushed = p.metal == FxPalette.METAL_BRUSHED;
                for (int y = 0; y < H; y++) {
                    for (int x = 0; x < W; x++) {
                        int i = y * W + x;
                        if (a[i] <= 0f && !outside) continue;
                        RectF b = a[i] > 0f ? box(bx, x, y) : bbox;
                        float t = (y - b.top) / Math.max(1f, b.height());
                        int c = lut[Math.max(0, Math.min(255, Math.round(t * 255)))];
                        if (brushed) {
                            float n = noise(x / (em * 0.9f), y / (em * 0.012f), 3);
                            c = shade(c, (n - 0.5f) * 0.6f);
                        }
                        f[i] = c;
                    }
                }
                return f;
            }
            case FxParams.FILL_PATTERN: {
                float t = Math.max(2f, p.sizeEm() * em);
                float[] q = new float[2];
                for (int y = 0; y < H; y++) {
                    for (int x = 0; x < W; x++) {
                        int i = y * W + x;
                        if (a[i] <= 0f && !outside) continue;
                        int ca = 0, cr = 0, cg = 0, cb = 0;
                        for (int s = 0; s < 4; s++) {
                            FxPatterns.uv(p.patternDir, x + 0.25f + (s & 1) * 0.5f, y + 0.25f + (s >> 1) * 0.5f, q);
                            int c = FxPatterns.color(FxPatterns.area(p.pattern, q[0], q[1], t), p.scheme, p.c1, p.c2);
                            int al = c >>> 24;
                            ca += al;
                            cr += ((c >> 16) & 255) * al;
                            cg += ((c >> 8) & 255) * al;
                            cb += (c & 255) * al;
                        }
                        f[i] = ca == 0 ? 0 : ((ca / 4) << 24) | ((cr / ca) << 16) | ((cg / ca) << 8) | (cb / ca);
                    }
                }
                return f;
            }
            case FxParams.FILL_CONTOUR:
            case FxParams.FILL_SPIRAL: {
                float t = Math.max(1.2f, p.sizeEm() * em * 0.25f);
                boolean spiral = p.fill == FxParams.FILL_SPIRAL;
                for (int y = 0; y < H; y++) {
                    for (int x = 0; x < W; x++) {
                        int i = y * W + x;
                        if (a[i] <= 0f) {
                            if (outside) f[i] = p.c1;
                            continue;
                        }
                        float v = Math.max(0f, sd[i]) / t;
                        if (spiral) {
                            RectF b = box(bx, x, y);
                            float th = (float) Math.atan2(y - b.centerY(), x - b.centerX());
                            v += (float) (th / (2 * Math.PI)) + 0.5f;
                        }
                        int k = (int) Math.floor(v);
                        int c = FxPatterns.color(k, p.scheme, p.c1, p.c2);
                        float e = Math.min(v - k, k + 1 - v) * t;                     // px to the next band
                        if (e < 0.5f) {
                            int nk = (v - k) < 0.5f ? k - 1 : k + 1;
                            if (nk >= 0) c = FxPalette.mix(FxPatterns.color(nk, p.scheme, p.c1, p.c2), c, 0.5f + e);
                        }
                        f[i] = c;
                    }
                }
                return f;
            }
            default:
                break;
        }
        // own colours
        for (int i = 0; i < N; i++) f[i] = a[i] > 0f ? px[i] | 0xFF000000 : own;
        return f;
    }

    private static void shaderFill(int[] f, int W, int H, Shader s) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(s);
        new Canvas(b).drawPaint(p);
        b.getPixels(f, 0, W, 0, 0, W, H);
    }

    /** The gradient across the letters (bbox), repeated "Repetitions" times. */
    static Shader gradientShader(FxParams p, RectF r) {
        int[] cols = FxPalette.gradient(p, p.gradient);
        int n = p.gradRepeat;
        Shader.TileMode tm = n > 1 ? Shader.TileMode.MIRROR : Shader.TileMode.CLAMP;
        float cx = r.centerX(), cy = r.centerY();
        switch (p.gradDir) {
            case FxParams.DIR_TB:
                return new LinearGradient(0, r.top, 0, r.top + r.height() / n, cols, null, tm);
            case FxParams.DIR_DIAG_DOWN: {
                float len = (r.width() + r.height()) / 2f / n;
                return new LinearGradient(r.left, r.top, r.left + len, r.top + len, cols, null, tm);
            }
            case FxParams.DIR_DIAG_UP: {
                float len = (r.width() + r.height()) / 2f / n;
                return new LinearGradient(r.left, r.bottom, r.left + len, r.bottom - len, cols, null, tm);
            }
            case FxParams.DIR_RADIAL:
                return new RadialGradient(cx, cy, Math.max(1f, Math.max(r.width(), r.height()) / 2f / n), cols, null, tm);
            case FxParams.DIR_SWEEP: {
                int[] c = new int[cols.length * n * 2 + 1];
                int k = 0;
                for (int j = 0; j < n; j++) {
                    for (int col : cols) c[k++] = col;
                    for (int m = cols.length - 1; m >= 0; m--) c[k++] = cols[m];
                }
                c[k] = cols[0];
                return new SweepGradient(cx, cy, c, null);
            }
            default:
                return new LinearGradient(r.left, 0, r.left + r.width() / n, 0, cols, null, tm);
        }
    }

    private static Bitmap imgCache;
    private static String imgKey;

    private static synchronized Bitmap image(java.io.File f) {
        String k = f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length();
        if (!k.equals(imgKey)) {
            imgCache = BitmapFactory.decodeFile(f.getAbsolutePath());
            imgKey = k;
        }
        return imgCache;
    }

    private static Shader imageShader(FxParams p, RectF r) {
        if (p.image == null) return null;
        Bitmap img = image(p.image);
        if (img == null) return null;
        BitmapShader s = new BitmapShader(img, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
        float sc = Math.max(r.width() / img.getWidth(), r.height() / img.getHeight());
        Matrix m = new Matrix();
        m.setScale(sc, sc);
        m.postTranslate(r.centerX() - img.getWidth() * sc / 2f, r.centerY() - img.getHeight() * sc / 2f);
        s.setLocalMatrix(m);
        return s;
    }

    private static int outlineColor(FxParams p, int[] fill, int i, int x, int y, float period) {
        switch (p.outlineMode) {
            case FxParams.OMODE_RAINBOW: return FxPalette.hue((x + 0.4f * y) / period);
            case FxParams.OMODE_RAINBOW_STEPS: return FxPalette.rainbow7((int) Math.floor((x + 0.4f * y) / period));
            case FxParams.OMODE_FILL: return fill[i] == 0 ? 0 : fill[i];
            default: return p.outlineColor;
        }
    }

    /**
     * Lines inward: the outline, the next line just inside it, and so on until the letter is full. Line k is the
     * outline colour (even k) or the fill (odd k) with one colour, the next rainbow colour with the rainbow, or the
     * fill and transparent with "like the fill".
     */
    private static int inward(FxParams p, int fill, float d, float w, int x, int y, float period) {
        float r = Math.max(0f, d) / w;
        int k = (int) r;
        int c = inwardColor(p, fill, k);
        float e = Math.min(r - k, k + 1 - r) * w;                 // px to the next line
        if (e < 0.5f && (r - k) >= 0.5f) c = FxPalette.mix(inwardColor(p, fill, k + 1), c, 0.5f + e);
        else if (e < 0.5f && k > 0) c = FxPalette.mix(inwardColor(p, fill, k - 1), c, 0.5f + e);
        return c;
    }

    private static int inwardColor(FxParams p, int fill, int k) {
        switch (p.outlineMode) {
            case FxParams.OMODE_RAINBOW:
            case FxParams.OMODE_RAINBOW_STEPS: return FxPalette.rainbow7(k);
            case FxParams.OMODE_FILL: return (k & 1) == 0 ? fill : 0;
            default: return (k & 1) == 0 ? p.outlineColor : fill;
        }
    }

    /** Colour of the k-th ring around the letters (0 = touching them). */
    private static int ringColor(FxParams p, int[] fill, int i, int k, int x, int y, float period) {
        switch (p.outlineMode) {
            case FxParams.OMODE_RAINBOW:
            case FxParams.OMODE_RAINBOW_STEPS: return FxPalette.rainbow7(k);
            case FxParams.OMODE_FILL: return (k & 1) == 0 ? fill[i] : 0;
            default: return (k & 1) == 0 ? p.outlineColor : 0;
        }
    }

    // ------------------------------------------------------------------ light
    /** Bevel: the edge is a slope of the given width, lit from (lx, ly). */
    private static int bevel(int c, float[] sd, int W, int H, int x, int y, float w, float gain, float lx, float ly) {
        float hx = h(sd, W, H, x + 1, y, w) - h(sd, W, H, x - 1, y, w);
        float hy = h(sd, W, H, x, y + 1, w) - h(sd, W, H, x, y - 1, w);
        float s = -(hx * lx + hy * ly) * 0.5f * w * gain;
        if (s == 0f) return c;
        return shade(c, Math.max(-1f, Math.min(1f, s)));
    }

    private static float h(float[] sd, int W, int H, int x, int y, float w) {
        x = Math.max(0, Math.min(W - 1, x));
        y = Math.max(0, Math.min(H - 1, y));
        float t = Math.max(0f, Math.min(1f, sd[y * W + x] / w));
        return t * t * (3 - 2 * t);
    }

    /** Lighter (s > 0) or darker (s < 0), keeping the alpha. */
    static int shade(int c, float s) {
        int al = c & 0xFF000000;
        int t = s > 0 ? 0xFFFFFFFF : 0xFF000000;
        return (FxPalette.mix(c | 0xFF000000, t, Math.min(1f, Math.abs(s)) * 0.65f) & 0xFFFFFF) | al;
    }

    /** Gloss: a bright upper half of each letter and a diagonal streak. */
    private static int shine(int c, int x, int y, RectF[] bx, float em, float amt) {
        RectF b = box(bx, x, y);
        float t = (y - b.top) / Math.max(1f, b.height());
        float g = 0f;
        if (t < 0.48f) g = 0.12f + 0.5f * (float) Math.pow(1 - t / 0.48f, 0.8f);
        float q = (x + y * 0.55f) / (em * 1.7f);
        q -= (float) Math.floor(q);
        if (Math.abs(q - 0.3f) < 0.05f) g += 0.35f;
        if (g <= 0f) return c;
        int al = c & 0xFF000000;
        return (FxPalette.mix(c | 0xFF000000, 0xFFFFFFFF, Math.min(0.85f, g * amt)) & 0xFFFFFF) | al;
    }

    private static void sparkles(Canvas c, RectF[] bx, float em, float amt) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0xB0FFFFFF);
        glow.setMaskFilter(new BlurMaskFilter(Math.max(1f, em * 0.03f), BlurMaskFilter.Blur.NORMAL));
        int[] which = bx.length >= 3 ? new int[]{0, bx.length - 1} : new int[]{0};
        for (int k : which) {
            RectF b = bx[k];
            float s = em * (0.07f + 0.08f * amt);
            float cx = b.right - b.width() * 0.2f, cy = b.top + b.height() * 0.12f;
            Path star = new Path();
            star.moveTo(cx, cy - s);
            star.quadTo(cx, cy, cx + s * 0.6f, cy);
            star.quadTo(cx, cy, cx, cy + s);
            star.quadTo(cx, cy, cx - s * 0.6f, cy);
            star.quadTo(cx, cy, cx, cy - s);
            star.close();
            c.drawCircle(cx, cy, s * 0.35f, glow);
            c.drawPath(star, p);
        }
    }

    // ------------------------------------------------------------------ layers
    private static Bitmap cutout(Bitmap body, int[] fill, int W, int H, float em, float plateEm) {
        Bitmap mask = body.extractAlpha();
        int[] bp = new int[W * H];
        body.getPixels(bp, 0, W, 0, 0, W, H);
        int minX = W, minY = H, maxX = -1, maxY = -1;
        for (int i = 0; i < bp.length; i++) {
            if ((bp[i] >>> 24) > 8) {
                int x = i % W, y = i / W;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }
        if (maxX < 0) return body;
        float pv = em * plateEm, ph = pv + em * 0.06f;
        RectF r = new RectF(minX - ph, minY - pv, maxX + 1 + ph, maxY + 1 + pv);
        Bitmap plate = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
        pp.setColor(0xFFFFFFFF);
        new Canvas(plate).drawRoundRect(r, em * 0.12f, em * 0.12f, pp);
        int[] pl = new int[W * H];
        plate.getPixels(pl, 0, W, 0, 0, W, H);
        for (int i = 0; i < pl.length; i++) {
            int cov = pl[i] >>> 24;
            if (cov == 0) continue;
            int f = fill[i];
            pl[i] = (Math.round((f >>> 24) * cov / 255f) << 24) | (f & 0xFFFFFF);
        }
        plate.setPixels(pl, 0, W, 0, 0, W, H);
        Paint out = new Paint();
        out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        new Canvas(plate).drawBitmap(mask, 0, 0, out);
        return plate;
    }

    /**
     * The letters reduced to a band of the same width along all their edges: a thin line becomes about as wide
     * as the band, and the inside of thick letters is left out, so the glow around both is equally strong.
     */
    private static Bitmap band(Bitmap shape, int W, int H, float r) {
        int N = W * H;
        int[] px = new int[N];
        shape.getPixels(px, 0, W, 0, 0, W, H);
        float[] a = new float[N];
        for (int i = 0; i < N; i++) a[i] = (px[i] >>> 24) / 255f;
        float[] sd = signedDistance(a, W, H);
        r = Math.max(1.5f, r);
        for (int i = 0; i < N; i++) {
            float v = clamp(r - Math.abs(sd[i]) + 0.5f);
            px[i] = Math.round(v * 255) << 24;
        }
        return Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
    }

    /** Fog: a blurred halo of the letters, broken up by cloudy noise (computed at a quarter of the size). */
    private static Bitmap fog(Bitmap body, int W, int H, float em, FxParams p) {
        int[] off = new int[2];
        Paint bp = new Paint();
        bp.setMaskFilter(new BlurMaskFilter(Math.max(1f, p.fogEm() * em), BlurMaskFilter.Blur.NORMAL));
        Bitmap halo = body.extractAlpha(bp, off);
        // halo and clouds at a quarter of the size (both are soft), then scaled up smoothly
        int q = 4, w = Math.max(1, W / q + 1), h = Math.max(1, H / q + 1);
        Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        Canvas sc0 = new Canvas(small);
        sc0.scale(1f / q, 1f / q);
        sc0.drawBitmap(halo, off[0], off[1], new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] np = new int[w * h];
        small.getPixels(np, 0, w, 0, 0, w, h);
        float sc = em * 0.35f / q;
        float k = 1.2f + p.fog / 100f * 2.2f;
        int rgb = p.fogColor & 0xFFFFFF;
        int fa = Color.alpha(p.fogColor);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int ha = np[i] >>> 24;
                if (ha == 0) {
                    np[i] = 0;
                    continue;
                }
                float n = noise(x / sc, y / sc, 4);
                float v = Math.min(1f, ha / 255f * k * (0.25f + 1.1f * n * n));
                np[i] = (Math.round(v * fa) << 24) | rgb;
            }
        }
        Bitmap clouds = Bitmap.createBitmap(np, w, h, Bitmap.Config.ARGB_8888);
        Bitmap fog = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        new Canvas(fog).drawBitmap(clouds, null, new RectF(0, 0, w * q, h * q), new Paint(Paint.FILTER_BITMAP_FLAG));
        return fog;
    }

    /** Speed: copies trailing to the left, fading out. */
    private static Bitmap motion(Bitmap src, float len) {
        Bitmap r = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(r);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        int n = Math.max(4, Math.min(24, Math.round(len / 3f)));
        for (int k = n; k >= 1; k--) {
            p.setAlpha(Math.round(55f * (1f - k / (float) (n + 1))));
            c.drawBitmap(src, -len * k / n, 0, p);
        }
        c.drawBitmap(src, 0, 0, null);
        return r;
    }

    // ------------------------------------------------------------------ shape changes
    private static Bitmap dizzy(Bitmap src, float em, float amt) {
        int W = src.getWidth(), H = src.getHeight();
        int mw = 48, mh = 16;
        float[] v = new float[(mw + 1) * (mh + 1) * 2];
        float amp = em * (0.03f + amt * 0.09f);
        int k = 0;
        for (int iy = 0; iy <= mh; iy++) {
            for (int ix = 0; ix <= mw; ix++) {
                float x = W * ix / (float) mw, y = H * iy / (float) mh;
                v[k++] = x + amp * (float) Math.sin(2 * Math.PI * y / (em * 0.8f));
                v[k++] = y + amp * 0.8f * (float) Math.sin(2 * Math.PI * x / (em * 1.05f) + 1.3f);
            }
        }
        Bitmap r = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        new Canvas(r).drawBitmapMesh(src, mw, mh, v, 0, null, 0, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return r;
    }

    private static void pixelate(int[] px, int W, int H, int b) {
        for (int by = 0; by < H; by += b) {
            for (int bx = 0; bx < W; bx += b) {
                int ye = Math.min(H, by + b), xe = Math.min(W, bx + b);
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                for (int y = by; y < ye; y++) {
                    for (int x = bx; x < xe; x++) {
                        int c = px[y * W + x];
                        int al = c >>> 24;
                        sa += al;
                        sr += ((c >> 16) & 255) * al;
                        sg += ((c >> 8) & 255) * al;
                        sb += (c & 255) * al;
                        n++;
                    }
                }
                int c = 0;
                if (sa > 0.42f * 255 * n) c = 0xFF000000 | (int) (sr / sa) << 16 | (int) (sg / sa) << 8 | (int) (sb / sa);
                for (int y = by; y < ye; y++) for (int x = bx; x < xe; x++) px[y * W + x] = c;
            }
        }
    }

    /** Drips run down from the lower edges of the letters. */
    private static void melt(int[] px, int W, int H, float em, float amt) {
        float[] len = new float[W];
        int minX = W, maxX = -1;
        for (int i = 0; i < px.length; i++) {
            if ((px[i] >>> 24) > 128) {
                int x = i % W;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
            }
        }
        if (maxX < 0) return;
        Random rnd = new Random(7);
        int n = Math.max(3, Math.round((maxX - minX) / (em * 0.16f)));
        for (int k = 0; k < n; k++) {
            float xc = minX + rnd.nextFloat() * (maxX - minX);
            float w = em * (0.03f + rnd.nextFloat() * 0.045f);
            float l = em * (0.06f + rnd.nextFloat() * rnd.nextFloat() * 0.5f) * amt;
            for (int x = Math.max(0, (int) (xc - w)); x <= Math.min(W - 1, (int) (xc + w)); x++) {
                float q = (x - xc) / w;
                if (q * q < 1) len[x] = Math.max(len[x], l * (float) Math.sqrt(1 - q * q));
            }
        }
        float base = em * 0.015f * amt;
        for (int x = 0; x < W; x++) {
            float run = 0;
            int last = 0;
            float l = len[x] + base;
            for (int y = 0; y < H; y++) {
                int i = y * W + x;
                int al = px[i] >>> 24;
                if (al >= 128) {
                    last = px[i];
                    run = l;
                } else if (run > 0f && last != 0) {
                    float cov = Math.min(1f, run);
                    int na = Math.max(al, Math.round(255 * cov));
                    px[i] = (na << 24) | (last & 0xFFFFFF);
                    run -= 1f;
                }
            }
        }
    }

    /** Rough edges and bristle streaks. */
    private static void brush(int[] px, int W, int H, float em, float amt, int own) {
        int N = W * H;
        float[] a = new float[N];
        for (int i = 0; i < N; i++) a[i] = (px[i] >>> 24) / 255f;
        float[] b = a.clone();
        blurFloat(b, W, H, Math.max(1, Math.round(em * 0.018f)));
        float sc = em * 0.06f;
        float streak = em * 0.022f;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = y * W + x;
                if (b[i] <= 0.01f) {
                    px[i] = 0;
                    continue;
                }
                float n = noise(x / sc, y / sc, 2);
                float v = b[i] + (n - 0.5f) * 0.75f * amt;
                float na = smooth(0.38f, 0.62f, v);
                float s = noise((x * 0.8f + y * 0.6f) / streak, (x * 0.6f - y * 0.8f) / (em * 0.5f), 1);
                if (s < 0.2f * amt) na *= 0.3f;
                if (na <= 0.004f) {
                    px[i] = 0;
                    continue;
                }
                int c = (px[i] >>> 24) > 0 ? px[i] | 0xFF000000 : own;
                c = shade(c, (s - 0.5f) * 0.7f);
                px[i] = (Math.round(na * 255) << 24) | (c & 0xFFFFFF);
            }
        }
    }

    /** A broken neon sign: some characters dimmed, changing every minute. */
    private static void flicker(int[] px, int W, int H, RectF[] bx, float em, long minute) {
        float[] f = new float[bx.length];
        Random r = new Random(minute * 7919L);
        boolean any = false;
        for (int k = 0; k < f.length; k++) {
            float q = r.nextFloat();
            f[k] = q < 0.6f ? 1f : q < 0.85f ? 0.45f : 0.15f;
            any |= f[k] < 1f;
        }
        if (!any && f.length > 0) f[(int) (minute % f.length)] = 0.4f;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = y * W + x;
                int al = px[i] >>> 24;
                if (al == 0) continue;
                float m = f[index(bx, x, y)];
                if (m < 1f) px[i] = (Math.round(al * m) << 24) | (px[i] & 0xFFFFFF);
            }
        }
    }

    /** Shifted slices and split colour channels. */
    private static void glitch(int[] px, int W, int H, float em, float amt, long minute) {
        Random r = new Random(minute * 104729L + 3);
        int[] row = new int[W];
        int y = 0;
        while (y < H) {
            int h = Math.max(1, Math.round(em * (0.03f + r.nextFloat() * 0.1f)));
            int shift = r.nextFloat() < 0.45f ? Math.round((r.nextFloat() * 2 - 1) * em * 0.12f * amt) : 0;
            if (shift != 0) {
                for (int yy = y; yy < Math.min(H, y + h); yy++) {
                    for (int x = 0; x < W; x++) {
                        int sx = x - shift;
                        row[x] = sx >= 0 && sx < W ? px[yy * W + sx] : 0;
                    }
                    System.arraycopy(row, 0, px, yy * W, W);
                }
            }
            y += h;
        }
        int k = Math.max(1, Math.round(em * 0.025f * amt));
        int[] src = px.clone();
        for (int yy = 0; yy < H; yy++) {
            for (int x = 0; x < W; x++) {
                int i = yy * W + x;
                int cr = x + k < W ? src[i + k] : 0, cg = src[i], cb = x - k >= 0 ? src[i - k] : 0;
                int ar = cr >>> 24, ag = cg >>> 24, ab = cb >>> 24;
                int al = Math.max(ar, Math.max(ag, ab));
                if (al == 0) {
                    px[i] = 0;
                    continue;
                }
                int rr = ar == 0 ? 0 : (cr >> 16) & 255, gg = ag == 0 ? 0 : (cg >> 8) & 255, bb = ab == 0 ? 0 : cb & 255;
                px[i] = (al << 24) | (rr << 16) | (gg << 8) | bb;
            }
        }
    }

    // ------------------------------------------------------------------ helpers
    private static float clamp(float v) {
        return v < 0f ? 0f : v > 1f ? 1f : v;
    }

    private static int clamp255(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    private static float smooth(float e0, float e1, float v) {
        float t = clamp((v - e0) / (e1 - e0));
        return t * t * (3 - 2 * t);
    }

    /** Index of the character box at (x, y): the one containing it, else the nearest. */
    private static int index(RectF[] bx, int x, int y) {
        int best = 0;
        float bd = Float.MAX_VALUE;
        for (int k = 0; k < bx.length; k++) {
            RectF b = bx[k];
            float dx = x < b.left ? b.left - x : x > b.right ? x - b.right : 0;
            float dy = y < b.top ? b.top - y : y > b.bottom ? y - b.bottom : 0;
            float d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = k;
                if (d == 0) break;
            }
        }
        return best;
    }

    private static RectF box(RectF[] bx, int x, int y) {
        return bx[index(bx, x, y)];
    }

    /** Smooth value noise in [0, 1] with the given number of octaves. */
    static float noise(float x, float y, int octaves) {
        float sum = 0, amp = 0.5f, norm = 0;
        for (int o = 0; o < octaves; o++) {
            sum += amp * vnoise(x, y, o);
            norm += amp;
            x *= 2.03f;
            y *= 2.03f;
            amp *= 0.5f;
        }
        return sum / norm;
    }

    private static float vnoise(float x, float y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        float u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy);
        float a = rnd(xi, yi, seed), b = rnd(xi + 1, yi, seed), c = rnd(xi, yi + 1, seed), d = rnd(xi + 1, yi + 1, seed);
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
    }

    private static float rnd(int x, int y, int s) {
        int h = x * 374761393 + y * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65535f;
    }

    /** Box blur (three passes ≈ Gaussian) of a float field. */
    static void blurFloat(float[] a, int W, int H, int r) {
        float[] t = new float[Math.max(W, H)];
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 0; y < H; y++) line(a, y * W, 1, W, r, t);
            for (int x = 0; x < W; x++) line(a, x, W, H, r, t);
        }
    }

    private static void line(float[] a, int start, int stride, int n, int r, float[] t) {
        float sum = 0;
        int w = 2 * r + 1;
        for (int k = -r; k <= r; k++) sum += a[start + Math.max(0, Math.min(n - 1, k)) * stride];
        for (int k = 0; k < n; k++) {
            t[k] = sum / w;
            int add = Math.min(n - 1, k + r + 1), rem = Math.max(0, k - r);
            sum += a[start + add * stride] - a[start + rem * stride];
        }
        for (int k = 0; k < n; k++) a[start + k * stride] = t[k];
    }

    /** Blurs a bitmap in place (premultiplied channels). */
    private static void blur(Bitmap b, int r) {
        int W = b.getWidth(), H = b.getHeight(), N = W * H;
        int[] px = new int[N];
        b.getPixels(px, 0, W, 0, 0, W, H);
        float[] ca = new float[N], cr = new float[N], cg = new float[N], cb = new float[N];
        for (int i = 0; i < N; i++) {
            int c = px[i];
            float al = (c >>> 24) / 255f;
            ca[i] = al;
            cr[i] = ((c >> 16) & 255) * al;
            cg[i] = ((c >> 8) & 255) * al;
            cb[i] = (c & 255) * al;
        }
        blurFloat(ca, W, H, r);
        blurFloat(cr, W, H, r);
        blurFloat(cg, W, H, r);
        blurFloat(cb, W, H, r);
        for (int i = 0; i < N; i++) {
            float al = ca[i];
            if (al <= 0.002f) {
                px[i] = 0;
                continue;
            }
            px[i] = (Math.round(Math.min(1f, al) * 255) << 24) | (clamp255(Math.round(cr[i] / al)) << 16)
                    | (clamp255(Math.round(cg[i] / al)) << 8) | clamp255(Math.round(cb[i] / al));
        }
        b.setPixels(px, 0, W, 0, 0, W, H);
    }

    // ------------------------------------------------------------------ distance map
    private static final float INF = 1e20f;

    /** Signed distance to the edge of the letters in px: positive inside, negative outside. */
    static float[] signedDistance(float[] a, int W, int H) {
        int N = W * H;
        float[] in = new float[N], out = new float[N];
        for (int i = 0; i < N; i++) {
            boolean inside = a[i] >= 0.5f;
            in[i] = inside ? INF : 0f;     // distance from inside points to the nearest outside point
            out[i] = inside ? 0f : INF;    // distance from outside points to the nearest inside point
        }
        edt(in, W, H);
        edt(out, W, H);
        float[] sd = new float[N];
        for (int i = 0; i < N; i++) {
            float ai = a[i];
            if (ai > 0f && ai < 1f) sd[i] = ai - 0.5f;
            else sd[i] = ai >= 0.5f ? (float) Math.sqrt(in[i]) - 0.5f : -((float) Math.sqrt(out[i]) - 0.5f);
        }
        return sd;
    }

    /** Squared Euclidean distance transform (Felzenszwalb & Huttenlocher), in place. */
    private static void edt(float[] g, int W, int H) {
        int n = Math.max(W, H);
        float[] f = new float[n], d = new float[n], z = new float[n + 1];
        int[] v = new int[n];
        for (int x = 0; x < W; x++) {
            for (int y = 0; y < H; y++) f[y] = g[y * W + x];
            edt1(f, H, d, v, z);
            for (int y = 0; y < H; y++) g[y * W + x] = d[y];
        }
        for (int y = 0; y < H; y++) {
            System.arraycopy(g, y * W, f, 0, W);
            edt1(f, W, d, v, z);
            System.arraycopy(d, 0, g, y * W, W);
        }
    }

    private static void edt1(float[] f, int n, float[] d, int[] v, float[] z) {
        int k = 0;
        v[0] = 0;
        z[0] = -INF;
        z[1] = INF;
        for (int q = 1; q < n; q++) {
            float s;
            while (true) {
                int vk = v[k];
                s = ((f[q] + (float) q * q) - (f[vk] + (float) vk * vk)) / (2f * q - 2f * vk);
                if (s <= z[k] && k > 0) k--;
                else break;
            }
            if (s <= z[k]) {
                // k == 0 and still not right of z[0]: replace the first parabola
                v[0] = q;
                z[0] = -INF;
                z[1] = INF;
                continue;
            }
            k++;
            v[k] = q;
            z[k] = s;
            z[k + 1] = INF;
        }
        k = 0;
        for (int q = 0; q < n; q++) {
            while (z[k + 1] < q) k++;
            float dq = q - v[k];
            d[q] = dq * dq + f[v[k]];
        }
    }
}
