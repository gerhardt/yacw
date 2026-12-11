package ch.gerhardt.yacw.widget.fx;

/**
 * Patterns of the font effects. A pattern sorts every point into a numbered area; the colour scheme then gives
 * even areas colour 1 and odd ones colour 2 (or transparent), or every area its own rainbow colour.
 */
public final class FxPatterns {
    private FxPatterns() {}

    public static final int CHECKER = 0, BAYER = 1, TILES = 2, BRICKS = 3, STRIPES = 4, WAVES = 5, ZIGZAG = 6,
            TRIANGLES = 7, DOTS = 8, DIAMONDS = 9, GRID = 10;
    public static final int COUNT = 11;

    /** The joints of tiles and bricks, the space around dots and grid lines: colour 2 or transparent. */
    static final int GAP = Integer.MIN_VALUE + 1;
    private static final int BAYER_BASE = Integer.MIN_VALUE + 16;
    private static final int[] BAYER_COLS = {0xFFE53935, 0xFF43A047, 0xFF43A047, 0xFF1E88E5};

    private static int fl(float v) {
        return (int) Math.floor(v);
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    private static int hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7FFF;
    }

    /** Area number at (u, v); v runs across the lines of the pattern, t is the line size in px. */
    static int area(int pattern, float u, float v, float t) {
        switch (pattern) {
            case BAYER:
                return BAYER_BASE + (((fl(v / t) & 1) << 1) | (fl(u / t) & 1));
            case TILES: {
                float c = 2 * t, fu = frac(u / c), fv = frac(v / c), g = 0.07f;
                if (fu < g || fu > 1 - g || fv < g || fv > 1 - g) return GAP;
                return 2 * hash(fl(u / c), fl(v / c));
            }
            case BRICKS: {
                int row = fl(v / t);
                float uu = u / (2.2f * t) + ((row & 1) * 0.5f);
                float fu = frac(uu), fv = frac(v / t);
                if (fu < 0.04f || fu > 0.96f || fv < 0.08f || fv > 0.92f) return GAP;
                return 2 * hash(fl(uu), row);
            }
            case STRIPES:
                return fl(v / t);
            case WAVES:
                return fl((v + 0.45f * t * (float) Math.sin(2 * Math.PI * u / (3.2f * t))) / t);
            case ZIGZAG: {
                float tri = Math.abs(frac(u / (1.6f * t)) - 0.5f) * 2f;
                return fl((v + tri * t * 0.9f) / t);
            }
            case TRIANGLES: {
                int row = fl(v / t);
                float y = frac(v / t), x = u / t + ((row & 1) * 0.5f);
                int i = fl(x);
                boolean up = Math.abs(x - (i + 0.5f)) < y / 2f;
                int k = up ? 2 * i : 2 * fl(x + 0.5f) - 1;
                return k + 6 * row;
            }
            case DOTS: {
                int row = fl(v / t);
                float uu = u / t + ((row & 1) * 0.5f);
                float cu = frac(uu) - 0.5f, cv = frac(v / t) - 0.5f;
                return cu * cu + cv * cv < 0.1f ? 2 * (row + fl(uu)) : GAP;
            }
            case DIAMONDS:
                return fl((u + v) * 0.70710677f / t) + fl((u - v) * 0.70710677f / t);
            case GRID: {
                float c = 1.6f * t;
                return frac(u / c) < 0.14f || frac(v / c) < 0.14f ? 2 * (fl(u / c) + fl(v / c)) : GAP;
            }
            default:
                return fl(u / t) + fl(v / t);
        }
    }

    /** Colour of an area for the colour scheme. */
    static int color(int k, int scheme, int c1, int c2) {
        if (k >= BAYER_BASE && k < BAYER_BASE + 4) return BAYER_COLS[k - BAYER_BASE];
        if (k == GAP) return scheme == FxParams.SCHEME_TWO ? c2 : 0;
        switch (scheme) {
            case FxParams.SCHEME_RAINBOW: return FxPalette.rainbow7(k);
            case FxParams.SCHEME_TRANSPARENT: return (k & 1) == 0 ? c1 : 0;
            default: return (k & 1) == 0 ? c1 : c2;
        }
    }

    /** Pattern coordinates: horizontal, vertical, diagonal ↗, diagonal ↘ lines. */
    static float[] uv(int dir, float x, float y, float[] out) {
        final float s = 0.70710677f;
        switch (dir) {
            case 1: out[0] = y; out[1] = x; break;
            case 2: out[0] = (x - y) * s; out[1] = (x + y) * s; break;
            case 3: out[0] = (x + y) * s; out[1] = (x - y) * s; break;
            default: out[0] = x; out[1] = y;
        }
        return out;
    }

    /** Colour of a pattern tile for the chooser (2×2 samples per pixel). */
    public static int sample(int pattern, int dir, int scheme, int c1, int c2, float x, float y, float t) {
        float[] q = new float[2];
        int a = 0, r = 0, g = 0, b = 0;
        for (int sy = 0; sy < 2; sy++) {
            for (int sx = 0; sx < 2; sx++) {
                uv(dir, x + 0.25f + sx * 0.5f, y + 0.25f + sy * 0.5f, q);
                int c = color(area(pattern, q[0], q[1], t), scheme, c1, c2);
                int ca = c >>> 24;
                a += ca;
                r += ((c >> 16) & 255) * ca;
                g += ((c >> 8) & 255) * ca;
                b += (c & 255) * ca;
            }
        }
        if (a == 0) return 0;
        return ((a / 4) << 24) | ((r / a) << 16) | ((g / a) << 8) | (b / a);
    }
}
