package ch.gerhardt.yacw.widget.fx;

/** Gradients, metals and rainbow colours of the font effects. */
public final class FxPalette {
    private FxPalette() {}

    /**
     * Gradient presets; index 0 is "own colours" (the colours 1–4 of the effect settings) and has no entry here.
     * The order is the order of the chooser grid.
     */
    public static final int[][] GRADIENTS = {
            null,
            {0xFFFF1744, 0xFFFF9100, 0xFFFFEA00, 0xFF00E676, 0xFF00B0FF, 0xFF3D5AFE, 0xFFD500F9},   // rainbow
            {0xFFFFB3BA, 0xFFFFDFBA, 0xFFFFFFBA, 0xFFBAFFC9, 0xFFBAE1FF, 0xFFE0BBFF},               // pastel rainbow
            {0xFFFF5F6D, 0xFFFFC371},                                                               // sunset
            {0xFFF00000, 0xFFFF8C00, 0xFFFFE000},                                                   // fire
            {0xFFE0F7FF, 0xFF7FD3FF, 0xFF2B6CB0},                                                   // ice
            {0xFF2E3192, 0xFF1BFFFF},                                                               // ocean
            {0xFF56CCF2, 0xFF2F80ED},                                                               // sky
            {0xFF00F260, 0xFF0575E6, 0xFFA100FF},                                                   // aurora
            {0xFF12C2E9, 0xFFC471ED, 0xFFF64F59},                                                   // neon
            {0xFFFC466B, 0xFF3F5EFB},                                                               // miami
            {0xFFFFE259, 0xFFFFA751},                                                               // mango
            {0xFFEB3349, 0xFFF45C43},                                                               // cherry
            {0xFF8E2DE2, 0xFF4A00E0},                                                               // royal
            {0xFF00B09B, 0xFF96C93D},                                                               // mint
            {0xFF134E5E, 0xFF71B280},                                                               // forest
            {0xFFA8E063, 0xFF56AB2F},                                                               // lime
            {0xFFFFECD2, 0xFFFCB69F},                                                               // peach
            {0xFFFF9A9E, 0xFFFECFEF, 0xFFA18CD1},                                                   // candy
            {0xFFE0C3FC, 0xFF8EC5FC},                                                               // lavender
            {0xFFFFAFBD, 0xFFFFC3A0},                                                               // blush
            {0xFF7F00FF, 0xFFE100FF},                                                               // grape
            {0xFFFDFC47, 0xFF24FE41},                                                               // lemonade
            {0xFF3A1C71, 0xFFD76D77, 0xFFFFAF7B},                                                   // twilight
            {0xFFBDC3C7, 0xFF2C3E50},                                                               // steel
            {0xFFFF7E5F, 0xFFFEB47B},                                                               // coral
            {0xFF348F50, 0xFF56B4D3},                                                               // emerald
            {0xFFF953C6, 0xFFB91D73},                                                               // flamingo
            {0xFF43C6AC, 0xFFF8FFAE},                                                               // northern lights
            {0xFFFF512F, 0xFFF09819},                                                               // sunrise
            {0xFFC33764, 0xFF1D2671},                                                               // berry
            {0xFFF7971E, 0xFFFFD200, 0xFF00C9A7},                                                   // tropical
            {0xFFF4C4F3, 0xFFFC67FA},                                                               // rose
            {0xFFF7EF8A, 0xFFD2AC47, 0xFFEDC967},                                                   // gold
            {0xFFFFFFFF, 0xFFB0B0B0, 0xFFF0F0F0},                                                   // silver
            {0xFFFFFFFF, 0xFF000000},                                                               // black and white
    };

    /** Metals: colour stops from the top to the bottom of a letter. */
    public static final int METAL_GOLD = 0, METAL_ROSE = 1, METAL_SILVER = 2, METAL_CHROME = 3, METAL_STEEL = 4,
            METAL_BRUSHED = 5, METAL_COPPER = 6, METAL_BRONZE = 7, METAL_RETRO = 8;
    static final float[][] METAL_POS = {
            {0f, .22f, .45f, .5f, .55f, .78f, 1f},
            {0f, .22f, .45f, .5f, .55f, .78f, 1f},
            {0f, .22f, .45f, .5f, .55f, .78f, 1f},
            {0f, .44f, .5f, .53f, .76f, 1f},
            {0f, .22f, .45f, .5f, .55f, .78f, 1f},
            {0f, .3f, .5f, .7f, 1f},
            {0f, .22f, .45f, .5f, .55f, .78f, 1f},
            {0f, .22f, .45f, .5f, .55f, .78f, 1f},
            {0f, .25f, .48f, .5f, .53f, .8f, 1f},
    };
    static final int[][] METAL_COL = {
            {0xFFFFF6C8, 0xFFF5D76E, 0xFFC9971C, 0xFFA87310, 0xFFE8C25A, 0xFFFFE9A0, 0xFFB8860B},
            {0xFFFFE3DA, 0xFFF1B8A5, 0xFFB76E79, 0xFF9E5A63, 0xFFE8A898, 0xFFFFD9CC, 0xFFA0606A},
            {0xFFFFFFFF, 0xFFE6E6E6, 0xFFA9A9A9, 0xFF8C8C8C, 0xFFD9D9D9, 0xFFFFFFFF, 0xFF9A9A9A},
            {0xFFFFFFFF, 0xFF8FB2D6, 0xFF1E2228, 0xFF5A4A3A, 0xFFC8B49A, 0xFFFFFFFF},
            {0xFFE0E6EB, 0xFFAEB8C2, 0xFF7D8B99, 0xFF5D6B78, 0xFF9AA6B2, 0xFFCAD3DB, 0xFF6E7B88},
            {0xFFD8DDE2, 0xFFB4BCC4, 0xFF9AA3AD, 0xFFB9C1C9, 0xFF8C959F},
            {0xFFFCE1C8, 0xFFE0A27A, 0xFFB87333, 0xFF8C4A1F, 0xFFD9925E, 0xFFF6C9A6, 0xFF9A5428},
            {0xFFF2DDA4, 0xFFCD9B56, 0xFF8C6239, 0xFF6B4A26, 0xFFB5894E, 0xFFE8C88C, 0xFF7A5532},
            {0xFF1B1464, 0xFF2E9BE6, 0xFFE6F7FF, 0xFF2B0A3D, 0xFFFF2E88, 0xFFFF9A3C, 0xFFFFE66D},
    };

    /** 256-entry lookup table of a metal. */
    static int[] metalLut(int metal) {
        int m = Math.max(0, Math.min(METAL_COL.length - 1, metal));
        return lut(METAL_COL[m], METAL_POS[m]);
    }

    /** 256-entry lookup table through the colours (evenly spaced when pos is null). */
    static int[] lut(int[] cols, float[] pos) {
        int[] r = new int[256];
        int n = cols.length;
        for (int i = 0; i < 256; i++) {
            float t = i / 255f;
            int k = 0;
            if (pos == null) {
                float f = t * (n - 1);
                k = Math.min(n - 2, (int) f);
                r[i] = mix(cols[k], cols[k + 1], f - k);
            } else {
                while (k < n - 2 && t > pos[k + 1]) k++;
                float span = Math.max(1e-4f, pos[k + 1] - pos[k]);
                r[i] = mix(cols[k], cols[k + 1], Math.max(0f, Math.min(1f, (t - pos[k]) / span)));
            }
        }
        return r;
    }

    /** Colours of a gradient preset; index 0 uses the own colours. */
    public static int[] gradient(FxParams p, int index) {
        if (index <= 0 || index >= GRADIENTS.length) {
            int[] all = {p.c1, p.c2, p.c3, p.c4};
            int[] r = new int[p.customCount];
            System.arraycopy(all, 0, r, 0, r.length);
            return r;
        }
        return GRADIENTS[index];
    }

    /** One of 7 rainbow colours. */
    static int rainbow7(int k) {
        int[] rb = GRADIENTS[1];
        return rb[((k % 7) + 7) % 7];
    }

    /** Smooth rainbow, t in [0,1) wraps. */
    static int hue(float t) {
        t = t - (float) Math.floor(t);
        float h = t * 6f;
        int i = (int) h;
        float f = h - i;
        int q = Math.round(255 * (1 - f)), u = Math.round(255 * f);
        switch (i) {
            case 0: return 0xFF000000 | (255 << 16) | (u << 8);
            case 1: return 0xFF000000 | (q << 16) | (255 << 8);
            case 2: return 0xFF000000 | (255 << 8) | u;
            case 3: return 0xFF000000 | (q << 8) | 255;
            case 4: return 0xFF000000 | (u << 16) | 255;
            default: return 0xFF000000 | (255 << 16) | q;
        }
    }

    static int mix(int a, int b, float t) {
        float s = 1 - t;
        int aa = Math.round((a >>> 24) * s + (b >>> 24) * t);
        int r = Math.round(((a >> 16) & 255) * s + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * s + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * s + (b & 255) * t);
        return (aa << 24) | (r << 16) | (g << 8) | bl;
    }
}
