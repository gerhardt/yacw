package ch.gerhardt.yacw.widget.fx;

import android.content.Context;
import android.graphics.RectF;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Settings of the font effects (Font settings → Font effects): keys, defaults and an immutable snapshot.
 * List settings are stored as strings (ListPreference), sliders and colours as ints, switches as booleans.
 */
public final class FxParams {
    // ---- keys
    public static final String ON = "fxOn";
    public static final String FILL = "fxFill", GRADIENT = "fxGradient", GRAD_DIR = "fxGradDir", GRAD_REPEAT = "fxGradRepeat",
            CUSTOM_COUNT = "fxCustomCount", C1 = "fxColor1", C2 = "fxColor2", C3 = "fxColor3", C4 = "fxColor4",
            PATTERN = "fxPattern", PATTERN_DIR = "fxPatternDir", SCHEME = "fxScheme", SIZE = "fxSize", METAL = "fxMetal",
            IMAGE = "fxImage", CUTOUT = "fxCutout", PLATE = "fxPlate";
    public static final String OUTLINE = "fxOutline", OUTLINE_WIDTH = "fxOutlineWidth", OUTLINE_MODE = "fxOutlineMode",
            OUTLINE_COLOR = "fxOutlineColor", OUTLINE_PERIOD = "fxOutlinePeriod", RINGS = "fxRings";
    public static final String DEPTH = "fxDepth", DEPTH_AMOUNT = "fxDepthAmount", DEPTH_DIR = "fxDepthDir", DEPTH_COLOR = "fxDepthColor";
    public static final String GLOW = "fxGlow", GLOW_COLOR = "fxGlowColor", FOG = "fxFog", FOG_COLOR = "fxFogColor",
            BLUR = "fxBlur", MOTION = "fxMotion";
    public static final String DISTORT = "fxDistort", DISTORT_AMOUNT = "fxDistortAmount";
    /** Which elements are drawn with the effects (set in the Text colours dialog). The colon goes with the hours. */
    public static final String EL_HOURS = "fxElHours", EL_MIN = "fxElMinutes", EL_AMPM = "fxElAmPm", EL_DATE = "fxElDate",
            EL_ALARM = "fxElAlarm", EL_BATTERY = "fxElBattery", EL_WEATHER = "fxElWeather";
    public static final String[] ELEMENTS = {EL_HOURS, EL_MIN, EL_AMPM, EL_DATE, EL_ALARM, EL_BATTERY, EL_WEATHER};

    // ---- values
    public static final int FILL_OWN = 0, FILL_GRADIENT = 1, FILL_PATTERN = 2, FILL_METAL = 3, FILL_CONTOUR = 4, FILL_SPIRAL = 5, FILL_IMAGE = 6, FILL_NONE = 7;
    public static final int DIR_LR = 0, DIR_TB = 1, DIR_DIAG_DOWN = 2, DIR_DIAG_UP = 3, DIR_RADIAL = 4, DIR_SWEEP = 5;
    public static final int SCHEME_TWO = 0, SCHEME_RAINBOW = 1, SCHEME_TRANSPARENT = 2;
    public static final int OUTLINE_NONE = 0, OUTLINE_AROUND = 1, OUTLINE_ONLY = 2, OUTLINE_RINGS = 3, OUTLINE_INWARD = 4;
    public static final int OMODE_COLOR = 0, OMODE_RAINBOW = 1, OMODE_RAINBOW_STEPS = 2, OMODE_FILL = 3;
    public static final int DEPTH_NONE = 0, DEPTH_SHINE = 1, DEPTH_EMBOSS = 2, DEPTH_3D = 3, DEPTH_LONG = 4, DEPTH_SOFT = 5, DEPTH_HARD = 6;
    public static final int DIST_NONE = 0, DIST_PIXEL = 1, DIST_DIZZY = 2, DIST_MELT = 3, DIST_BRUSH = 4, DIST_FLICKER = 5, DIST_GLITCH = 6;

    /** Defaults; the settings screen and the looks use the same table. */
    public static final Map<String, Object> DEF = new LinkedHashMap<>();

    static {
        DEF.put(ON, false);
        DEF.put(FILL, "1");
        DEF.put(GRADIENT, 1);
        DEF.put(GRAD_DIR, "0");
        DEF.put(GRAD_REPEAT, 1);
        DEF.put(CUSTOM_COUNT, "2");
        DEF.put(C1, 0xFFFFD54F);
        DEF.put(C2, 0xFFE91E63);
        DEF.put(C3, 0xFF2196F3);
        DEF.put(C4, 0xFF4CAF50);
        DEF.put(PATTERN, "4");
        DEF.put(PATTERN_DIR, "2");
        DEF.put(SCHEME, "0");
        DEF.put(SIZE, 12);
        DEF.put(METAL, "0");
        DEF.put(IMAGE, 0);
        DEF.put(CUTOUT, false);
        DEF.put(PLATE, 20);
        DEF.put(OUTLINE, "0");
        DEF.put(OUTLINE_WIDTH, 6);
        DEF.put(OUTLINE_MODE, "0");
        DEF.put(OUTLINE_COLOR, 0xFF000000);
        DEF.put(OUTLINE_PERIOD, 100);
        DEF.put(RINGS, 4);
        DEF.put(DEPTH, "0");
        DEF.put(DEPTH_AMOUNT, 40);
        DEF.put(DEPTH_DIR, "0");
        DEF.put(DEPTH_COLOR, 0xFF000000);
        DEF.put(GLOW, 0);
        DEF.put(GLOW_COLOR, 0xFF00E5FF);
        DEF.put(FOG, 0);
        DEF.put(FOG_COLOR, 0xFFFFFFFF);
        DEF.put(BLUR, 0);
        DEF.put(MOTION, 0);
        DEF.put(DISTORT, "0");
        DEF.put(DISTORT_AMOUNT, 50);
        DEF.put(EL_HOURS, true);
        DEF.put(EL_MIN, true);
        DEF.put(EL_AMPM, true);
        DEF.put(EL_DATE, false);
        DEF.put(EL_ALARM, false);
        DEF.put(EL_BATTERY, false);
        DEF.put(EL_WEATHER, false);
    }

    public final int fill, gradient, gradDir, gradRepeat, customCount, c1, c2, c3, c4;
    public final int pattern, patternDir, scheme, size, metal;
    public final boolean cutout;
    /** Room of the cut-out plate around the letters, 0..100. */
    public final int plate;
    public final int outline, outlineWidth, outlineMode, outlineColor, outlinePeriod, rings;
    public final int depth, depthAmount, depthDir, depthColor;
    public final int glow, glowColor, fog, fogColor, blur, motion;
    public final int distort, distortAmount;
    /** The chosen picture for the image fill, or null. */
    public final File image;
    /** Stable fingerprint of all values (render cache). */
    public final String key;

    private FxParams(Map<String, ?> m, File imageFile) {
        fill = i(m, FILL);
        gradient = i(m, GRADIENT);
        gradDir = i(m, GRAD_DIR);
        gradRepeat = Math.max(1, i(m, GRAD_REPEAT));
        customCount = Math.max(2, Math.min(4, i(m, CUSTOM_COUNT)));
        c1 = i(m, C1);
        c2 = i(m, C2);
        c3 = i(m, C3);
        c4 = i(m, C4);
        pattern = i(m, PATTERN);
        patternDir = i(m, PATTERN_DIR);
        scheme = i(m, SCHEME);
        size = Math.max(2, i(m, SIZE));
        metal = i(m, METAL);
        cutout = b(m, CUTOUT);
        plate = i(m, PLATE);
        outline = i(m, OUTLINE);
        outlineWidth = Math.max(1, i(m, OUTLINE_WIDTH));
        outlineMode = i(m, OUTLINE_MODE);
        outlineColor = i(m, OUTLINE_COLOR);
        outlinePeriod = Math.max(5, i(m, OUTLINE_PERIOD));
        rings = Math.max(2, Math.min(10, i(m, RINGS)));
        depth = i(m, DEPTH);
        depthAmount = i(m, DEPTH_AMOUNT);
        depthDir = i(m, DEPTH_DIR);
        depthColor = i(m, DEPTH_COLOR);
        glow = i(m, GLOW);
        glowColor = i(m, GLOW_COLOR);
        fog = i(m, FOG);
        fogColor = i(m, FOG_COLOR);
        blur = i(m, BLUR);
        motion = i(m, MOTION);
        distort = i(m, DISTORT);
        distortAmount = i(m, DISTORT_AMOUNT);
        image = fill == FILL_IMAGE && imageFile != null && imageFile.isFile() ? imageFile : null;
        StringBuilder k = new StringBuilder();
        for (String key : DEF.keySet()) {
            if (key.startsWith("fxEl")) continue;
            Object v = m.containsKey(key) ? m.get(key) : DEF.get(key);
            k.append(v).append(',');
        }
        key = k.toString();
    }

    /** The current settings, or null if the effects are off. */
    public static FxParams load(Context c) {
        Map<String, ?> m = ch.gerhardt.yacw.Prefs.get(c).getAll();
        if (!b(m, ON)) return null;
        return new FxParams(m, imageFile(c));
    }

    /** Settings from a map (the stored settings with a look laid over them), regardless of the on switch. */
    public static FxParams of(Context c, Map<String, ?> m) {
        return new FxParams(m, imageFile(c));
    }

    public static File imageFile(Context c) {
        return new File(c.getFilesDir(), "fx_image.png");
    }

    static int i(Map<String, ?> m, String k) {
        Object v = m.get(k);
        if (v == null) v = DEF.get(k);
        if (v instanceof Integer) return (Integer) v;
        if (v instanceof String) {
            try {
                return Integer.parseInt((String) v);
            } catch (NumberFormatException e) {
                Object d = DEF.get(k);
                return d instanceof String ? Integer.parseInt((String) d) : d instanceof Integer ? (Integer) d : 0;
            }
        }
        if (v instanceof Boolean) return (Boolean) v ? 1 : 0;
        return 0;
    }

    static boolean b(Map<String, ?> m, String k) {
        Object v = m.get(k);
        if (v == null) v = DEF.get(k);
        return v instanceof Boolean && (Boolean) v;
    }

    // ---- sizes, in em (the text size)
    public float outlineEm() {
        return outlineWidth / 100f;
    }

    public float sizeEm() {
        return size / 100f;
    }

    /** Glow radius. */
    float glowEm() {
        return 0.03f + glow / 100f * 0.32f;
    }

    float fogEm() {
        return 0.12f + fog / 100f * 0.45f;
    }

    float blurEm() {
        return blur / 100f * 0.12f;
    }

    float motionEm() {
        return motion / 100f * 0.9f;
    }

    /** Distance of 3D, shadows. */
    float depthEm() {
        switch (depth) {
            case DEPTH_3D: return 0.02f + depthAmount / 100f * 0.2f;
            case DEPTH_LONG: return 0.05f + depthAmount / 100f * 0.55f;
            case DEPTH_SOFT: return 0.02f + depthAmount / 100f * 0.12f;
            case DEPTH_HARD: return 0.02f + depthAmount / 100f * 0.12f;
            default: return 0f;
        }
    }

    /** Unit vector of the depth direction: down right, down left, up right, up left. */
    float[] dir() {
        float s = 0.70710677f;
        switch (depthDir) {
            case 1: return new float[]{-s, s};
            case 2: return new float[]{s, -s};
            case 3: return new float[]{-s, -s};
            default: return new float[]{s, s};
        }
    }

    /** Room of the cut-out plate above and below the letters, in em (0.03 .. 2.5); 0.06 more at the sides. */
    public float plateEm() {
        return 0.03f + plate / 100f * plate / 100f * 2.47f;
    }

    /**
     * The solid parts beyond the letters above and below (outlines, hard and 3D shadows, drips), in em: the widget
     * keeps room for them so they do not run into the next line. Soft parts (glow, fog, blur) and the cut-out plate
     * may cover the neighbours. Returns {top, bottom}.
     */
    public float[] solidRoom() {
        float o = outline == OUTLINE_AROUND ? outlineEm() : outline == OUTLINE_ONLY ? outlineEm() / 2 : outline == OUTLINE_RINGS ? outlineEm() * rings : 0f;
        float top = o, bottom = o;
        if (depth == DEPTH_3D || depth == DEPTH_LONG || depth == DEPTH_HARD) {
            float d = depthEm() * 0.71f;
            if (dir()[1] > 0) bottom += d;
            else top += d;
        }
        if (distort == DIST_MELT) bottom += 0.1f + distortAmount / 100f * 0.5f;
        if (top > 0) top += 0.02f;
        if (bottom > 0) bottom += 0.03f;
        return new float[]{top, bottom};
    }

    /** How far the effects reach beyond the letters, per side, in em. */
    public RectF margins() {
        float o = outline == OUTLINE_AROUND ? outlineEm() : outline == OUTLINE_ONLY ? outlineEm() / 2 : outline == OUTLINE_RINGS ? outlineEm() * rings : 0f;
        float around = 0.04f;                                              // anti-aliasing, the normal text shadow
        if (glow > 0) around = Math.max(around, glowEm() * 1.4f);
        if (fog > 0) around = Math.max(around, fogEm() * 1.1f);
        if (blur > 0) around = Math.max(around, blurEm() * 2.2f);
        if (distort == DIST_DIZZY) around = Math.max(around, 0.03f + distortAmount / 100f * 0.1f);
        if (distort == DIST_GLITCH) around = Math.max(around, 0.02f + distortAmount / 100f * 0.12f);
        if (depth == DEPTH_SHINE) around = Math.max(around, 0.08f);
        RectF r = new RectF(o + around, o + around, o + around, o + around);
        float d = depthEm();
        if (d > 0) {
            float[] v = dir();
            float extra = depth == DEPTH_SOFT ? d * 0.8f : 0f;
            if (v[0] > 0) r.right += d * 0.71f + extra; else r.left += d * 0.71f + extra;
            if (v[1] > 0) r.bottom += d * 0.71f + extra; else r.top += d * 0.71f + extra;
        }
        if (motion > 0) r.left += motionEm();
        if (distort == DIST_MELT) r.bottom += 0.1f + distortAmount / 100f * 0.5f;
        if (cutout) {
            float pe = plateEm();
            r.left = Math.max(r.left, pe + 0.06f + 0.02f);
            r.right = Math.max(r.right, pe + 0.06f + 0.02f);
            r.top = Math.max(r.top, pe + 0.02f);
            r.bottom = Math.max(r.bottom, pe + 0.02f);
        }
        return r;
    }
}
