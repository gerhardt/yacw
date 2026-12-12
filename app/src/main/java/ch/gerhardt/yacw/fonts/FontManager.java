package ch.gerhardt.yacw.fonts;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.core.content.res.ResourcesCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;

/**
 * Font catalogue: SYSTEM fonts (rendered by the launcher via TextClock), bundled open-licence fonts and any number
 * of user-installed .ttf/.otf files (stored in filesDir/fonts); any number of them.
 *
 * Font ids: "sys:&lt;family&gt;", "res:&lt;name&gt;", "usr:&lt;file name&gt;".
 */
public final class FontManager {
    public static final int TYPE_SYSTEM = 0, TYPE_BUNDLED = 1, TYPE_USER = 2;

    public static final class FontInfo {
        public final String id;
        public final String label;
        public final int type;
        public final String family;   // system family
        public final int resRegular, resBold;
        public final File file;

        FontInfo(String id, String label, int type, String family, int resRegular, int resBold, File file) {
            this.id = id; this.label = label; this.type = type; this.family = family;
            this.resRegular = resRegular; this.resBold = resBold; this.file = file;
        }

        public boolean isSystem() { return type == TYPE_SYSTEM; }
    }

    // system families that exist on every Android 8+ device
    private static final String[][] SYSTEM = {
            {"sans-serif-thin", "Roboto Thin"}, {"sans-serif-light", "Roboto Light"}, {"sans-serif", "Roboto"},
            {"sans-serif-medium", "Roboto Medium"}, {"sans-serif-black", "Roboto Black"},
            {"sans-serif-condensed-light", "Roboto Condensed Light"}, {"sans-serif-condensed", "Roboto Condensed"},
            {"serif", "Noto Serif"}, {"monospace", "Droid Sans Mono"}, {"serif-monospace", "Cutive Mono"},
            {"casual", "Coming Soon"}, {"cursive", "Dancing Script"}, {"sans-serif-smallcaps", "Carrois Gothic SC"},
    };

    private static final Object[][] BUNDLED = {
            {"raleway", "Raleway Thin", R.font.f_raleway_100, R.font.f_raleway_600},
            {"josefinsans", "Josefin Sans Thin", R.font.f_josefinsans_100, R.font.f_josefinsans_600},
            {"exo2", "Exo 2 Light", R.font.f_exo2_200, R.font.f_exo2_700},
            {"opensans", "Open Sans Light", R.font.f_opensans_300, R.font.f_opensans_700},
            {"montserrat", "Montserrat Light", R.font.f_montserrat_300, R.font.f_montserrat_600},
            {"quicksand", "Quicksand", R.font.f_quicksand_400, R.font.f_quicksand_700},
            {"comfortaa", "Comfortaa", R.font.f_comfortaa_300, R.font.f_comfortaa_700},
            {"poiretone", "Poiret One", R.font.f_poiretone_400, R.font.f_poiretone_400},
            {"teko", "Teko", R.font.f_teko_300, R.font.f_teko_600},
            {"bebasneue", "Bebas Neue", R.font.f_bebasneue_400, R.font.f_bebasneue_400},
            {"cuprum", "Cuprum", R.font.f_cuprum_400, R.font.f_cuprum_700},
            {"orbitron", "Orbitron", R.font.f_orbitron_400, R.font.f_orbitron_700},
            {"sharetechmono", "Share Tech Mono", R.font.f_sharetechmono_400, R.font.f_sharetechmono_400},
            {"majormonodisplay", "Major Mono Display", R.font.f_majormonodisplay_400, R.font.f_majormonodisplay_400},
            {"anonymouspro", "Anonymous Pro", R.font.f_anonymouspro_400, R.font.f_anonymouspro_700},
            {"cinzel", "Cinzel", R.font.f_cinzel_400, R.font.f_cinzel_700},
            {"righteous", "Righteous", R.font.f_righteous_400, R.font.f_righteous_400},
            {"lobster", "Lobster", R.font.f_lobster_400, R.font.f_lobster_400},
            {"pacifico", "Pacifico", R.font.f_pacifico_400, R.font.f_pacifico_400},
            {"dancingscript", "Dancing Script (bundled)", R.font.f_dancingscript_400, R.font.f_dancingscript_700},
    };

    /** Used from the main thread and from the render threads. */
    private static final Map<String, Typeface> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private FontManager() {}

    public static File userDir(Context c) {
        File d = new File(c.getFilesDir(), "fonts");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static List<FontInfo> all(Context c, boolean includeNonSystem) {
        List<FontInfo> out = new ArrayList<>();
        for (String[] s : SYSTEM) out.add(new FontInfo("sys:" + s[0], s[1], TYPE_SYSTEM, s[0], 0, 0, null));
        if (!includeNonSystem) return out;
        out.addAll(userFonts(c));
        for (Object[] b : BUNDLED) {
            out.add(new FontInfo("res:" + b[0], (String) b[1], TYPE_BUNDLED, null, (Integer) b[2], (Integer) b[3], null));
        }
        return out;
    }

    public static List<FontInfo> userFonts(Context c) {
        List<FontInfo> out = new ArrayList<>();
        File[] files = userDir(c).listFiles();
        if (files == null) return out;
        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : files) {
            String n = f.getName();
            String lower = n.toLowerCase(Locale.ROOT);
            if (!lower.endsWith(".ttf") && !lower.endsWith(".otf")) continue;
            out.add(new FontInfo("usr:" + n, n.substring(0, n.length() - 4), TYPE_USER, null, 0, 0, f));
        }
        return out;
    }

    public static FontInfo find(Context c, String id) {
        if (id == null) id = Prefs.DEF_FONT;
        for (FontInfo f : all(c, true)) if (f.id.equals(id)) return f;
        // fallback for removed fonts
        for (FontInfo f : all(c, false)) if (f.id.equals(Prefs.DEF_FONT)) return f;
        return all(c, false).get(0);
    }

    public static FontInfo current(Context c) {
        return find(c, Prefs.str(c, Prefs.TIME_FONT, Prefs.DEF_FONT));
    }

    /** Typeface for drawing (previews and bitmap rendering). */
    public static Typeface typeface(Context c, FontInfo f, boolean bold) {
        String key = f.id + (bold ? "#b" : "");
        Typeface cached = CACHE.get(key);
        if (cached != null) return cached;
        Typeface t;
        try {
            switch (f.type) {
                case TYPE_SYSTEM:
                    t = Typeface.create(f.family, bold ? Typeface.BOLD : Typeface.NORMAL);
                    break;
                case TYPE_BUNDLED:
                    t = ResourcesCompat.getFont(c, bold ? f.resBold : f.resRegular);
                    if (bold && f.resBold == f.resRegular && t != null) t = Typeface.create(t, Typeface.BOLD);
                    break;
                default:
                    t = Typeface.createFromFile(f.file);
                    if (bold) t = Typeface.create(t, Typeface.BOLD);
            }
        } catch (Exception e) {
            t = Typeface.DEFAULT;
        }
        if (t == null) t = Typeface.DEFAULT;
        CACHE.put(key, t);
        return t;
    }

    public static void clearCache() { CACHE.clear(); }

    /** Installs one font from a SAF uri. Returns the new font id, or null if the file is not a valid font. */
    public static String install(Context c, Uri uri) throws IOException {
        ContentResolver cr = c.getContentResolver();
        String name = displayName(cr, uri);
        if (name == null) name = "font_" + System.currentTimeMillis() + ".ttf";
        name = name.replaceAll("[^A-Za-z0-9 ._()+-]", "_");
        String lower = name.toLowerCase(Locale.ROOT);
        File tmp = new File(c.getCacheDir(), "font_import.tmp");
        try (InputStream in = cr.openInputStream(uri); OutputStream out = new FileOutputStream(tmp)) {
            if (in == null) throw new IOException("cannot open");
            byte[] buf = new byte[16384];
            int r;
            long total = 0;
            while ((r = in.read(buf)) > 0) {
                total += r;
                if (total > 30L * 1024 * 1024) throw new IOException("file too large");
                out.write(buf, 0, r);
            }
        }
        String ext = sniffExtension(tmp);
        if (ext == null) {
            tmp.delete();
            return null;
        }
        try {
            Typeface t = Typeface.createFromFile(tmp);
            if (t == null || t == Typeface.DEFAULT) { tmp.delete(); return null; }
        } catch (Exception e) {
            tmp.delete();
            return null;
        }
        if (!lower.endsWith(".ttf") && !lower.endsWith(".otf")) name = name + ext;
        else name = name.substring(0, name.length() - 4) + ext;
        File dest = new File(userDir(c), name);
        int i = 2;
        while (dest.exists()) {
            dest = new File(userDir(c), name.substring(0, name.length() - 4) + " (" + i++ + ")" + ext);
        }
        if (!tmp.renameTo(dest)) throw new IOException("cannot store font");
        clearCache();
        return "usr:" + dest.getName();
    }

    /** Checks the sfnt header: TrueType (0x00010000 / 'true') or OpenType CFF ('OTTO'). */
    private static String sniffExtension(File f) throws IOException {
        byte[] h = new byte[4];
        try (InputStream in = new java.io.FileInputStream(f)) {
            if (in.read(h) != 4) return null;
        }
        if (h[0] == 0 && h[1] == 1 && h[2] == 0 && h[3] == 0) return ".ttf";
        if (h[0] == 't' && h[1] == 'r' && h[2] == 'u' && h[3] == 'e') return ".ttf";
        if (h[0] == 'O' && h[1] == 'T' && h[2] == 'T' && h[3] == 'O') return ".otf";
        return null;
    }

    public static String displayName(ContentResolver cr, Uri uri) {
        try (Cursor cur = cr.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) {
        }
        return uri.getLastPathSegment();
    }

    public static boolean remove(Context c, FontInfo f) {
        if (f.type != TYPE_USER) return false;
        boolean ok = f.file.delete();
        clearCache();
        if (f.id.equals(Prefs.str(c, Prefs.TIME_FONT, ""))) {
            Prefs.get(c).edit().putString(Prefs.TIME_FONT, Prefs.DEF_FONT).apply();
        }
        return ok;
    }

    public static String rename(Context c, FontInfo f, String newLabel) {
        if (f.type != TYPE_USER || newLabel.trim().isEmpty()) return null;
        String ext = f.file.getName().substring(f.file.getName().length() - 4);
        String n = newLabel.trim().replaceAll("[^A-Za-z0-9 ._()+-]", "_") + ext;
        File dest = new File(userDir(c), n);
        if (dest.exists() || !f.file.renameTo(dest)) return null;
        clearCache();
        String newId = "usr:" + n;
        if (f.id.equals(Prefs.str(c, Prefs.TIME_FONT, ""))) Prefs.get(c).edit().putString(Prefs.TIME_FONT, newId).apply();
        return newId;
    }
}
