package ch.gerhardt.yacw.widget.fx;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static ch.gerhardt.yacw.widget.fx.FxParams.*;

/**
 * Ready-made looks: combinations of fill, outline, light, glow and distortion. Choosing one resets all effect
 * settings (not the elements and not the chosen image) and applies its values; every part can be changed afterwards.
 * The order matches the string array fx_looks.
 */
public final class FxLooks {
    private FxLooks() {}

    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> r = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) r.put((String) kv[i], kv[i + 1]);
        return r;
    }

    @SuppressWarnings("unchecked")
    public static final Map<String, Object>[] LOOKS = new Map[]{
            // plain
            m(FILL, "0"),
            // gold
            m(FILL, "3", METAL, "0", OUTLINE, "1", OUTLINE_WIDTH, 2, OUTLINE_COLOR, 0xFF5C3D00, DEPTH, "5", DEPTH_AMOUNT, 30, DEPTH_COLOR, 0xB0000000),
            // chrome
            m(FILL, "3", METAL, "3", OUTLINE, "1", OUTLINE_WIDTH, 2, OUTLINE_COLOR, 0xFF202428, DEPTH, "5", DEPTH_AMOUNT, 30, DEPTH_COLOR, 0xB0000000),
            // metallic
            m(FILL, "3", METAL, "4", DEPTH, "2", DEPTH_AMOUNT, 35),
            // brushed metal
            m(FILL, "3", METAL, "5", OUTLINE, "1", OUTLINE_WIDTH, 2, OUTLINE_COLOR, 0xFF3A4048),
            // copper
            m(FILL, "3", METAL, "6", DEPTH, "1", DEPTH_AMOUNT, 40),
            // neon
            m(FILL, "0", OUTLINE, "2", OUTLINE_WIDTH, 5, OUTLINE_COLOR, 0xFFFFE8FC, GLOW, 70, GLOW_COLOR, 0xFFFF2BD6),
            // neon flicker
            m(FILL, "0", OUTLINE, "2", OUTLINE_WIDTH, 5, OUTLINE_COLOR, 0xFFE6FFFF, GLOW, 70, GLOW_COLOR, 0xFF00E5FF, DISTORT, "5"),
            // comic
            m(FILL, "1", GRADIENT, 11, GRAD_DIR, "1", OUTLINE, "1", OUTLINE_WIDTH, 7, OUTLINE_COLOR, 0xFF000000, DEPTH, "6", DEPTH_AMOUNT, 45),
            // pop art
            m(FILL, "2", PATTERN, "8", SCHEME, "0", C1, 0xFFFF1744, C2, 0xFFFFEB3B, SIZE, 9, OUTLINE, "1", OUTLINE_WIDTH, 5,
                    OUTLINE_COLOR, 0xFF000000, DEPTH, "6", DEPTH_AMOUNT, 55, DEPTH_COLOR, 0xFF00B0FF),
            // retro
            m(FILL, "3", METAL, "8", OUTLINE, "1", OUTLINE_WIDTH, 3, OUTLINE_COLOR, 0xFFFFFFFF, DEPTH, "3", DEPTH_AMOUNT, 35,
                    DEPTH_COLOR, 0xFF6A1B9A, GLOW, 35, GLOW_COLOR, 0xFFFF2E88),
            // rainbow
            m(FILL, "1", GRADIENT, 1),
            // rainbow outline
            m(FILL, "0", OUTLINE, "1", OUTLINE_WIDTH, 7, OUTLINE_MODE, "2", OUTLINE_PERIOD, 100),
            // rainbow rings
            m(FILL, "0", OUTLINE, "3", OUTLINE_WIDTH, 4, OUTLINE_MODE, "1", RINGS, 6),
            // lines inward (rainbow)
            m(FILL, "0", OUTLINE, "4", OUTLINE_WIDTH, 2, OUTLINE_MODE, "1"),
            // lines inward (black and the text colour)
            m(FILL, "0", OUTLINE, "4", OUTLINE_WIDTH, 2, OUTLINE_MODE, "0", OUTLINE_COLOR, 0xFF000000),
            // contour lines
            m(FILL, "4", SCHEME, "1", SIZE, 6),
            // zebra contours
            m(FILL, "4", SCHEME, "2", C1, 0xFFFFFFFF, SIZE, 5),
            // spiral
            m(FILL, "5", SCHEME, "0", C1, 0xFFFFFFFF, C2, 0xFFE91E63, SIZE, 6),
            // fire
            m(FILL, "1", GRADIENT, 4, GRAD_DIR, "1", GLOW, 50, GLOW_COLOR, 0xFFFF6D00),
            // ice
            m(FILL, "1", GRADIENT, 5, GRAD_DIR, "1", DEPTH, "1", DEPTH_AMOUNT, 50, GLOW, 25, GLOW_COLOR, 0xFF80D8FF),
            // candy stripes
            m(FILL, "2", PATTERN, "4", PATTERN_DIR, "2", SCHEME, "0", C1, 0xFFFFFFFF, C2, 0xFFFF4081, SIZE, 10,
                    OUTLINE, "1", OUTLINE_WIDTH, 3, OUTLINE_COLOR, 0xFFAD1457),
            // rainbow stripes
            m(FILL, "2", PATTERN, "5", PATTERN_DIR, "0", SCHEME, "1", SIZE, 9),
            // checkerboard
            m(FILL, "2", PATTERN, "0", SCHEME, "0", C1, 0xFFFFFFFF, C2, 0xFF212121, SIZE, 10, OUTLINE, "1", OUTLINE_WIDTH, 2, OUTLINE_COLOR, 0xFF000000),
            // mosaic
            m(FILL, "2", PATTERN, "2", SCHEME, "1", SIZE, 8),
            // melting
            m(FILL, "1", GRADIENT, 18, GRAD_DIR, "1", DISTORT, "3", DISTORT_AMOUNT, 70),
            // brush
            m(FILL, "0", DISTORT, "4", DISTORT_AMOUNT, 60),
            // pixel
            m(FILL, "1", GRADIENT, 9, DISTORT, "1", DISTORT_AMOUNT, 35),
            // glitch
            m(FILL, "0", DISTORT, "6", DISTORT_AMOUNT, 60),
            // dizzy
            m(FILL, "1", GRADIENT, 19, DISTORT, "2", DISTORT_AMOUNT, 60),
            // fog
            m(FILL, "0", FOG, 70, FOG_COLOR, 0xFFFFFFFF),
            // cut-out
            m(FILL, "1", GRADIENT, 3, CUTOUT, true),
            // 3D
            m(FILL, "0", DEPTH, "3", DEPTH_AMOUNT, 60, DEPTH_COLOR, 0xFF546E7A),
            // long shadow
            m(FILL, "0", DEPTH, "4", DEPTH_AMOUNT, 70, DEPTH_COLOR, 0xFF000000),
            // embossed
            m(FILL, "0", DEPTH, "2", DEPTH_AMOUNT, 50),
            // shiny
            m(FILL, "1", GRADIENT, 7, GRAD_DIR, "1", DEPTH, "1", DEPTH_AMOUNT, 70),
            // motion
            m(FILL, "1", GRADIENT, 10, MOTION, 45),
            // soft focus
            m(FILL, "0", BLUR, 30, GLOW, 30, GLOW_COLOR, 0xFFFFFFFF),
    };

    /** The stored settings with a look laid over them (for its sample). */
    public static Map<String, Object> preview(Map<String, ?> stored, int look) {
        Map<String, Object> r = new HashMap<>(stored);
        reset(r);
        r.putAll(LOOKS[look]);
        return r;
    }

    private static void reset(Map<String, Object> r) {
        for (Map.Entry<String, Object> e : DEF.entrySet()) {
            String k = e.getKey();
            if (k.equals(ON) || k.equals(IMAGE) || k.startsWith("fxEl")) continue;
            r.put(k, e.getValue());
        }
    }

    /** Stores a look and switches the effects on. */
    public static void apply(SharedPreferences sp, int look) {
        Map<String, Object> r = new HashMap<>();
        reset(r);
        r.putAll(LOOKS[look]);
        SharedPreferences.Editor e = sp.edit();
        for (Map.Entry<String, Object> x : r.entrySet()) put(e, x.getKey(), x.getValue());
        e.putBoolean(ON, true);
        e.apply();
    }

    public static void put(SharedPreferences.Editor e, String k, Object v) {
        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else e.putString(k, String.valueOf(v));
    }
}
