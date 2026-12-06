package ch.gerhardt.yacw.weather;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import ch.gerhardt.yacw.BuildConfig;

/** Minimal HTTPS GET without any third-party library. No cookies, no identifiers beyond a generic User-Agent. */
public final class Http {
    /** Generic identification required by MET Norway, Nominatim and api.weather.gov terms of service. */
    public static final String USER_AGENT = "YACW-Clock/" + BuildConfig.VERSION_NAME + " (+https://github.com/gerhardt/yacw)";

    private Http() {}

    public static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setRequestProperty("Accept", "application/json, application/geo+json, */*");
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = in == null ? "" : read(in);
            if (code >= 400) {
                String msg = body.length() > 160 ? body.substring(0, 160) : body;
                throw new IOException("HTTP " + code + (msg.isEmpty() ? "" : ": " + msg));
            }
            return body;
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream i = in; ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
            byte[] b = new byte[16384];
            int r;
            while ((r = i.read(b)) > 0) {
                bo.write(b, 0, r);
                if (bo.size() > 8 * 1024 * 1024) throw new IOException("response too large");
            }
            return bo.toString(StandardCharsets.UTF_8.name());
        }
    }

    public static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    /** Coordinates are rounded to 0.01° (about 1 km) before they leave the device. */
    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
