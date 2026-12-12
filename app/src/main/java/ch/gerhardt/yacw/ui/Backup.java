package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.fonts.FontManager;
import ch.gerhardt.yacw.widget.fx.FxParams;

/**
 * Back up and restore (General → Back up and restore): all settings, the installed fonts and the picture of the
 * image fill in one ZIP file that the user places with the system file picker. Nothing leaves the device otherwise.
 */
final class Backup {
    private Backup() {}

    private static final String SETTINGS = "settings.json", FONTS = "fonts/", IMAGE = "fx_image.png";
    private static final int VERSION = 1;
    /** Internal state, not settings. */
    private static final Set<String> SKIP = new HashSet<>(java.util.Arrays.asList("firstRunDone", "weatherLastError"));
    /** Largest file taken from a backup (fonts, the picture). */
    private static final long MAX_FILE = 32L << 20;

    static String fileName() {
        return "yacw-settings-" + new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date()) + ".zip";
    }

    // ------------------------------------------------------------------ save
    static void save(Context c, Uri uri) throws IOException, JSONException {
        JSONObject root = new JSONObject();
        root.put("app", "yacw");
        root.put("version", VERSION);
        JSONObject vals = new JSONObject();
        for (Map.Entry<String, ?> e : Prefs.get(c).getAll().entrySet()) {
            if (SKIP.contains(e.getKey()) || e.getValue() == null) continue;
            Object v = e.getValue();
            JSONObject o = new JSONObject();
            if (v instanceof Boolean) o.put("b", v);
            else if (v instanceof Integer) o.put("i", v);
            else if (v instanceof Long) o.put("l", v);
            else if (v instanceof Float) o.put("f", ((Float) v).doubleValue());
            else if (v instanceof String) o.put("s", v);
            else if (v instanceof Set) o.put("ss", new JSONArray((Set<?>) v));
            else continue;
            vals.put(e.getKey(), o);
        }
        root.put("settings", vals);
        try (OutputStream os = c.getContentResolver().openOutputStream(uri, "wt")) {
            if (os == null) throw new IOException("no output");
            ZipOutputStream z = new ZipOutputStream(os);
            z.putNextEntry(new ZipEntry(SETTINGS));
            z.write(root.toString(1).getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
            File[] fonts = FontManager.userDir(c).listFiles();
            if (fonts != null) for (File f : fonts) if (f.isFile()) put(z, FONTS + f.getName(), f);
            File img = FxParams.imageFile(c);
            if (img.isFile()) put(z, IMAGE, img);
            z.finish();
        }
    }

    private static void put(ZipOutputStream z, String name, File f) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        try (InputStream in = new FileInputStream(f)) {
            copy(in, z, Long.MAX_VALUE);
        }
        z.closeEntry();
    }

    // ------------------------------------------------------------------ restore
    /** Most bytes taken from one backup; fonts and picture are unpacked to the cache first. */
    private static final long MAX_TOTAL = 512L << 20;

    /** A read backup, checked before anything is changed. Its files wait in the cache until applied or discarded. */
    static final class Content {
        final JSONObject settings;
        final File dir;
        final Map<String, File> fonts = new HashMap<>();
        File image;

        Content(JSONObject settings, File dir) {
            this.settings = settings;
            this.dir = dir;
        }

        /** Deletes the unpacked files. */
        void discard() {
            deleteTree(dir);
        }
    }

    /** Reads and checks a backup file; throws if it is not one. */
    static Content read(Context c, Uri uri) throws IOException, JSONException {
        File dir = new File(c.getCacheDir(), "restore");
        deleteTree(dir);
        if (!dir.mkdirs()) throw new IOException("no cache");
        JSONObject settings = null;
        Map<String, File> fonts = new HashMap<>();
        File image = null;
        long total = 0;
        int count = 0;
        try (InputStream is = c.getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IOException("no input");
            ZipInputStream z = new ZipInputStream(is);
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = e.getName();
                if (e.isDirectory()) continue;
                if (SETTINGS.equals(n)) {
                    JSONObject root = new JSONObject(new String(bytes(z, 4L << 20), StandardCharsets.UTF_8));
                    if (!"yacw".equals(root.optString("app"))) throw new IOException("not a backup");
                    settings = root.getJSONObject("settings");
                } else if (IMAGE.equals(n)) {
                    image = new File(dir, "image");
                    total += unpack(z, image, Math.min(MAX_FILE, MAX_TOTAL - total));
                } else if (n.startsWith(FONTS)) {
                    // only plain names: nothing is ever written outside the font folder
                    String f = n.substring(FONTS.length());
                    String low = f.toLowerCase(java.util.Locale.ROOT);
                    if (f.isEmpty() || f.contains("/") || f.contains("\\") || f.startsWith(".")
                            || !(low.endsWith(".ttf") || low.endsWith(".otf"))) continue;
                    File tmp = new File(dir, "font" + (count++));
                    total += unpack(z, tmp, Math.min(MAX_FILE, MAX_TOTAL - total));
                    fonts.put(f, tmp);
                }
            }
        } catch (IOException | JSONException | RuntimeException e) {
            deleteTree(dir);
            throw e;
        }
        if (settings == null) {
            deleteTree(dir);
            throw new IOException("not a backup");
        }
        Content r = new Content(settings, dir);
        r.fonts.putAll(fonts);
        r.image = image;
        return r;
    }

    /** Replaces all settings by those of the backup and adds its fonts and picture. */
    static void apply(Context c, Content b) throws IOException, JSONException {
        try {
            SharedPreferences.Editor e = Prefs.get(c).edit();
            Map<String, ?> old = Prefs.get(c).getAll();
            for (String k : old.keySet()) if (!SKIP.contains(k)) e.remove(k);
            for (java.util.Iterator<String> it = b.settings.keys(); it.hasNext(); ) {
                String k = it.next();
                if (SKIP.contains(k)) continue;
                JSONObject o = b.settings.getJSONObject(k);
                if (o.has("b")) e.putBoolean(k, o.getBoolean("b"));
                else if (o.has("i")) e.putInt(k, o.getInt("i"));
                else if (o.has("l")) e.putLong(k, o.getLong("l"));
                else if (o.has("f")) e.putFloat(k, (float) o.getDouble("f"));
                else if (o.has("s")) e.putString(k, o.getString("s"));
                else if (o.has("ss")) {
                    JSONArray a = o.getJSONArray("ss");
                    Set<String> set = new HashSet<>();
                    for (int i = 0; i < a.length(); i++) set.add(a.getString(i));
                    e.putStringSet(k, set);
                }
            }
            File dir = FontManager.userDir(c);
            for (Map.Entry<String, File> f : b.fonts.entrySet()) {
                File dest = new File(dir, f.getKey());
                if (!dest.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) continue;
                move(f.getValue(), dest);
            }
            if (b.image != null) move(b.image, FxParams.imageFile(c));
            e.commit();
        } finally {
            // a font may have been replaced by one with the same name: drop the loaded typefaces
            FontManager.clearCache();
            b.discard();
        }
    }

    private static long unpack(InputStream in, File f, long max) throws IOException {
        try (OutputStream os = new FileOutputStream(f)) {
            return copy(in, os, max);
        }
    }

    /** Puts a file in place without ever leaving a half-written file at its destination. Copied, not renamed:
     *  a file renamed out of the cache folder would still count as cache. */
    private static void move(File src, File dest) throws IOException {
        File tmp = new File(dest.getParentFile(), dest.getName() + ".tmp");
        try (InputStream in = new FileInputStream(src); OutputStream os = new FileOutputStream(tmp)) {
            copy(in, os, Long.MAX_VALUE);
        }
        if (!tmp.renameTo(dest)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("cannot write " + dest.getName());
        }
    }

    private static void deleteTree(File f) {
        File[] l = f.listFiles();
        if (l != null) for (File x : l) deleteTree(x);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    private static byte[] bytes(InputStream in, long max) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        copy(in, b, max);
        return b.toByteArray();
    }

    private static long copy(InputStream in, OutputStream out, long max) throws IOException {
        byte[] buf = new byte[16384];
        long total = 0;
        for (int n; (n = in.read(buf)) > 0; ) {
            total += n;
            if (total > max) throw new IOException("file too large");
            out.write(buf, 0, n);
        }
        return total;
    }
}
