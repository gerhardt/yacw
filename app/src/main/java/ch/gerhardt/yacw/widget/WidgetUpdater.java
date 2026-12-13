package ch.gerhardt.yacw.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.util.ArrayMap;
import android.util.SizeF;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextClock;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.weather.Units;
import ch.gerhardt.yacw.weather.Weather;
import ch.gerhardt.yacw.weather.WeatherData;
import ch.gerhardt.yacw.weather.WeatherIcons;
import ch.gerhardt.yacw.weather.WeatherRepository;

/** Builds the RemoteViews of all widgets (and of the in-app preview). */
public final class WidgetUpdater {
    private WidgetUpdater() {}

    private static final WidgetType[] CLOCKS = {WidgetType.SMALL, WidgetType.WIDE, WidgetType.BIG, WidgetType.TALL};

    // ------------------------------------------------------------------ ids
    public static int[] ids(Context c, WidgetType t) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, t.provider));
    }

    public static int[] allClockWidgetIds(Context c) {
        List<Integer> l = new ArrayList<>();
        for (WidgetType t : CLOCKS) for (int id : ids(c, t)) l.add(id);
        int[] r = new int[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = l.get(i);
        return r;
    }

    public static WidgetType typeOf(Context c, int id) {
        android.appwidget.AppWidgetProviderInfo i = AppWidgetManager.getInstance(c).getAppWidgetInfo(id);
        return i == null ? WidgetType.SMALL : WidgetType.forProvider(i.provider.getClassName());
    }

    public static boolean anyWidget(Context c) {
        for (WidgetType t : WidgetType.values()) if (ids(c, t).length > 0) return true;
        return false;
    }

    // ------------------------------------------------------------------ update
    public static void updateAll(Context c) {
        // never on the main thread: font effects can take seconds to draw
        if (onMain()) {
            updateAllAsync(c);
            return;
        }
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (WidgetType t : WidgetType.values()) for (int id : ids(c, t)) update(c, m, t, id);
        TickScheduler.ensure(c);
    }

    /** The one thread that builds widgets, in order of the requests. */
    private static final java.util.concurrent.ExecutorService BG = java.util.concurrent.Executors.newSingleThreadExecutor(
            r -> new Thread(r, "yacw-widgets"));
    private static final java.util.concurrent.atomic.AtomicBoolean PENDING = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean TICK_PENDING = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.Set<Integer> ID_PENDING = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** A receiver waiting for its widget work is released after this at the latest (Android allows about 10 s). */
    private static final long BUDGET_MS = 8_000L;
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

    private static boolean onMain() {
        return android.os.Looper.myLooper() == android.os.Looper.getMainLooper();
    }

    /**
     * Runs {@code work} on the widget thread, after the requests before it. The receiver stays alive until the work
     * is done, at most {@link #BUDGET_MS}, so its process is not stopped half-way.
     */
    public static void inBackground(android.content.BroadcastReceiver r, Context c, java.util.function.Consumer<Context> work) {
        Context ac = c.getApplicationContext();
        android.content.BroadcastReceiver.PendingResult pr = r.goAsync();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        Runnable finish = () -> {
            if (done.compareAndSet(false, true)) pr.finish();
        };
        MAIN.postDelayed(finish, BUDGET_MS);
        BG.execute(() -> {
            try {
                work.accept(ac);
            } catch (RuntimeException e) {
                android.util.Log.w("YACW", "widget work failed", e);
            } finally {
                MAIN.removeCallbacks(finish);
                finish.run();
            }
        });
    }

    /**
     * {@link #updateAll} on a background thread (font effects can take a moment to draw), for changes in the
     * settings. Requests while one is waiting are merged.
     */
    public static void updateAllAsync(Context c) {
        Context ac = c.getApplicationContext();
        if (!PENDING.compareAndSet(false, true)) return;
        BG.execute(() -> {
            PENDING.set(false);
            updateAll(ac);
        });
    }

    /** Only widgets whose content changes every minute (bitmap time/texts). */
    public static void updateTicking(Context c) {
        if (onMain()) {
            Context ac = c.getApplicationContext();
            if (TICK_PENDING.compareAndSet(false, true)) BG.execute(() -> {
                TICK_PENDING.set(false);
                updateTicking(ac);
            });
            return;
        }
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (WidgetType t : CLOCKS) for (int id : ids(c, t)) update(c, m, t, id);
    }

    public static void update(Context c, AppWidgetManager m, WidgetType t, int id) {
        if (onMain()) {
            Context ac = c.getApplicationContext();
            if (ID_PENDING.add(id)) BG.execute(() -> {
                ID_PENDING.remove(id);
                update(ac, m, t, id);
            });
            return;
        }
        try {
            m.updateAppWidget(id, t == WidgetType.FORECAST ? forecast(c, id, false) : clock(c, t, id, false));
        } catch (Exception e) {
            android.util.Log.w("YACW", "widget update failed", e);
        }
    }

    public static RemoteViews preview(Context c, WidgetType t) {
        return t == WidgetType.FORECAST ? forecast(c, 0, true) : clock(c, t, 0, true);
    }

    // ------------------------------------------------------------------ helpers
    static int dp(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    /** sp to px, honouring Android 14+ non-linear font scaling like the launcher's TextViews do. */
    static float spPx(Context c, float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, c.getResources().getDisplayMetrics());
    }

    /** Vertical metrics of a SYSTEM font family, as fractions of the text size. */
    static final class Geom {
        /** Above and below the baseline (TextView box with includeFontPadding=false). */
        float ascent, descent;
        /** Top and bottom of the digits, measured from the baseline (bottom is usually 0). */
        float digitTop, digitBottom;
    }

    private static final java.util.Map<String, Geom> GEOMS = new java.util.concurrent.ConcurrentHashMap<>();

    static Geom geom(String family, boolean bold) {
        return GEOMS.computeIfAbsent(family + (bold ? "|b" : ""), k -> {
            Paint p = new Paint();
            p.setTypeface(Typeface.create(family, bold ? Typeface.BOLD : Typeface.NORMAL));
            p.setTextSize(1000f);
            Paint.FontMetrics fm = p.getFontMetrics();
            Rect r = new Rect();
            p.getTextBounds("0123456789", 0, 10, r);
            Geom g = new Geom();
            g.ascent = -fm.ascent / 1000f;
            g.descent = fm.descent / 1000f;
            g.digitTop = -r.top / 1000f;
            g.digitBottom = Math.max(0, r.bottom) / 1000f;
            return g;
        });
    }

    private static void tint(RemoteViews v, int id, int color) {
        v.setInt(id, "setColorFilter", color | 0xFF000000);
        v.setInt(id, "setImageAlpha", Color.alpha(color));
    }

    private static void click(Context c, RemoteViews v, int viewId, String key, int widgetId, boolean preview, boolean highlight) {
        if (!highlight) v.setInt(viewId, "setBackgroundResource", 0);
        if (preview) return;
        PendingIntent pi = TapActions.pending(c, key, widgetId);
        if (pi != null) v.setOnClickPendingIntent(viewId, pi);
    }

    private static void backplate(RemoteViews v, WidgetStyle s, boolean show) {
        if (!show) {
            v.setViewVisibility(R.id.backplate, View.GONE);
            return;
        }
        v.setViewVisibility(R.id.backplate, View.VISIBLE);
        v.setImageViewResource(R.id.backplate, s.rounded ? R.drawable.backplate_rounded : R.drawable.backplate_square);
        tint(v, R.id.backplate, s.backplateColor);
    }

    /**
     * Sets either a TextView (normal) or an ImageView bitmap ("Apply time font to all elements" with a non-system
     * font, or the element is drawn with the font effects).
     */
    private static void text(Context c, RemoteViews v, WidgetStyle s, int textId, int imageId, CharSequence txt, float sp, int color, boolean fx) {
        if ((s.bitmapTexts || fx) && imageId != 0) {
            v.setViewVisibility(textId, View.GONE);
            v.setViewVisibility(imageId, View.VISIBLE);
            Bitmap b = edge(imageId, ClockRenderer.text(c, s, txt.toString(), sp, color, fx));
            v.setImageViewBitmap(imageId, b);
            overflow(v, s, imageId, b);
        } else {
            v.setViewVisibility(textId, View.VISIBLE);
            if (imageId != 0) v.setViewVisibility(imageId, View.GONE);
            v.setTextViewText(textId, txt);
            v.setTextColor(textId, color);
            v.setTextViewTextSize(textId, TypedValue.COMPLEX_UNIT_SP, sp);
        }
    }

    /**
     * Lets a bitmap with font effects reach beyond its place by the room its effects need (negative margins, in
     * the unclipped layouts), so the text has the same size and position as without effects. Before Android 12
     * margins cannot be set: the room is then part of the layout and the fit makes the text a little smaller.
     */
    private static void overflow(RemoteViews v, WidgetStyle s, int imageId, Bitmap b) {
        if (s.fx == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        android.graphics.RectF m = ClockRenderer.overflow(b);
        float l = m == null ? 0 : -m.left, t = m == null ? 0 : -m.top, r = m == null ? 0 : -m.right, bo = m == null ? 0 : -m.bottom;
        v.setViewLayoutMargin(imageId, RemoteViews.MARGIN_LEFT, l, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutMargin(imageId, RemoteViews.MARGIN_TOP, t, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutMargin(imageId, RemoteViews.MARGIN_RIGHT, r, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutMargin(imageId, RemoteViews.MARGIN_BOTTOM, bo, TypedValue.COMPLEX_UNIT_PX);
    }

    /**
     * The next entry of Android's "next alarm clock" if the widget elements allow it: alarms (set by an alarm app)
     * and calendar reminders (set by any other app) are switched separately. Android reports only the very next
     * entry, so when that is a hidden reminder nothing is shown until it has passed.
     * {@code reminder[0]} tells which kind it is.
     */
    public static CharSequence nextAlarm(Context c, WidgetStyle s, boolean[] reminder) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        AlarmManager.AlarmClockInfo ai = am.getNextAlarmClock();
        if (ai == null) return null;
        android.app.PendingIntent show = ai.getShowIntent();
        boolean isReminder = !TapActions.isAlarmApp(c, show == null ? null : show.getCreatorPackage());
        if (!Prefs.bool(c, isReminder ? Prefs.SHOW_REMINDERS : Prefs.SHOW_ALARM, true)) return null;
        reminder[0] = isReminder;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(ai.getTriggerTime());
        String pat = (s.is24 ? "HH:mm" : "h:mm a");
        long diff = ai.getTriggerTime() - System.currentTimeMillis();
        if (diff > 24 * 3600_000L - 60_000L) pat = "EEE " + pat;
        return DateFormat.format(pat, cal);
    }

    public static int battery(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return -1;
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return level < 0 ? -1 : Math.round(100f * level / Math.max(1, scale));
    }

    // ------------------------------------------------------------------ fit to the widget size
    /** Smallest share of the configured time size. */
    private static final float MIN_TIME = 0.3f;
    /** Smallest share of the configured text size (date, alarm, battery, weather). */
    private static final float MIN_TEXT = 0.6f;
    /** Views whose visibility changes the height of a clock widget. */
    private static final int[] ROWS = {R.id.date_holder, R.id.date_image, R.id.alarm_row, R.id.battery_row,
            R.id.weather_row, R.id.weather_col, R.id.wide_cond, R.id.wide_loc, R.id.wide_cond_image, R.id.wide_loc_image};
    /** Last fit per widget, size and settings: a minute tick then costs one off-screen layout pass. */
    private static final java.util.Map<String, Fit> FITS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A clock widget fitted to its size. The configured sizes are kept while everything fits. Otherwise the
     * time shrinks first (down to twice the text size), then the item padding, then time and texts together,
     * so nothing at the bottom is cut off. On Android 12+ one layout per size the launcher reports
     * (portrait/landscape, foldable screens) is sent.
     */
    public static RemoteViews clock(Context c, WidgetType type, int id, boolean preview) {
        if (preview || id <= 0) return clock(c, type, id, preview, unmeasured(c, type, id));
        List<SizeF> sizes = widgetSizes(c, id);
        if (sizes.isEmpty()) return clock(c, type, id, false, unmeasured(c, type, id));
        String prefs = Integer.toHexString(Prefs.get(c).getAll().hashCode()) + "|" + c.getResources().getConfiguration().fontScale;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sizes.size() > 1) {
            ArrayMap<SizeF, RemoteViews> map = new ArrayMap<>();
            Fit first = null;
            boolean same = true;
            for (SizeF sz : sizes) {
                Fit f = fit(c, type, id, sz, prefs);
                if (first == null) first = f;
                else same &= f.sameScale(first);
                map.put(sz, f.views);
            }
            return same ? first.views : new RemoteViews(map);
        }
        return fit(c, type, id, sizes.get(0), prefs).views;
    }

    /** Without a known widget size: the "Clock size" factor alone (maximal counts as 1.5). */
    private static Fit unmeasured(Context c, WidgetType type, int id) {
        WidgetStyle s = new WidgetStyle(c, type);
        return new Fit(null, s.clockMax ? 1.5f : s.clockScale, 1f, 1f, null, 0);
    }

    /** Room kept above the digits of the time, in em (the rest of the font's ascent is cut off). */
    public static final float TOP_GAP = 0.06f;

    /** Largest start factor for "Clock size: Maximal"; the fit then shrinks it to the widget. */
    private static final float MAX_GROW = 5f;

    /** Scale factors of one widget build: time size, small texts, item padding. */
    private static final class Fit {
        static final Fit NONE = new Fit(null, 1f, 1f, 1f, null, 0);
        final RemoteViews views;
        final float tf, df, pf;
        final String rows;
        final int height;

        Fit(RemoteViews views, float tf, float df, float pf, String rows, int height) {
            this.views = views;
            this.tf = tf;
            this.df = df;
            this.pf = pf;
            this.rows = rows;
            this.height = height;
        }

        Fit with(RemoteViews v) {
            return new Fit(v, tf, df, pf, rows, height);
        }

        boolean sameScale(Fit o) {
            return tf == o.tf && df == o.df && pf == o.pf;
        }
    }

    /** Sizes (dp) the widget is shown at. Before Android 12 (or without the list): the one for the current orientation. */
    private static List<SizeF> widgetSizes(Context c, int id) {
        List<SizeF> r = new ArrayList<>();
        Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id);
        if (o == null) return r;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @SuppressWarnings("deprecation")
            ArrayList<SizeF> l = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ? o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF.class)
                    : o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (l != null) for (SizeF sz : l) if (sz.getWidth() > 0 && sz.getHeight() > 0 && !r.contains(sz)) r.add(sz);
            if (!r.isEmpty()) return r;
        }
        int minW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), maxW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
        int minH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), maxH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        // launcher convention: portrait = min width x max height, landscape = max width x min height
        int w = land ? maxW : minW, h = land ? minH : maxH;
        if (w > 0 && h > 0) r.add(new SizeF(w, h));
        return r;
    }

    /** Layout result of one off-screen pass. */
    private static final class Measured {
        int mainH, timeW, timeH, availW;
        String rows;

        boolean fits(int hPx) {
            return mainH <= hPx && timeW <= availW;
        }
    }

    private static Fit fit(Context c, WidgetType type, int id, SizeF sz, String prefs) {
        int wPx = dp(c, sz.getWidth()), hPx = dp(c, sz.getHeight());
        String slot = id + "|" + wPx + "x" + hPx + "|";
        String key = slot + prefs;
        // fast path: the same rows are shown as last time and they still fit (or are no taller than at the
        // smallest scale, when even that does not fit)
        Fit last = FITS.get(key);
        if (last != null) {
            RemoteViews v = clock(c, type, id, false, last);
            Measured m = measure(c, v, wPx);
            if (m == null || (m.rows.equals(last.rows) && (m.fits(hPx) || m.mainH <= last.height))) {
                return last.with(faded(c, type, id, last, v, wPx, hPx));
            }
        }
        WidgetStyle s = new WidgetStyle(c, type);
        float minTime = Math.min(1f, Math.max(MIN_TIME, 2f * s.dateSp / s.timeSp));
        // start at the "Clock size" factor and shrink from there; "Maximal" first measures the normal size and
        // grows the time by the free space (rendering it huge first would wrap texts and hit the bitmap size cap)
        Fit f = new Fit(null, s.clockScale, 1f, 1f, null, 0);
        RemoteViews v = clock(c, type, id, false, f);
        if (s.clockMax) {
            Measured p = measure(c, v, wPx);
            if (p != null) {
                float g = p.availW / (float) Math.max(1, p.timeW);
                if (p.timeW <= p.availW) g = Math.min(g, (hPx - (p.mainH - p.timeH)) / (float) Math.max(1, p.timeH));
                f = new Fit(null, Math.max(minTime, Math.min(MAX_GROW, g * 0.97f)), 1f, 1f, null, 0);
                v = clock(c, type, id, false, f);
            }
        }
        Measured m = null;
        for (int i = 0; i < 8; i++) {
            m = measure(c, v, wPx);
            if (m == null || m.fits(hPx)) break;
            float tf = f.tf, df = f.df, pf = f.pf;
            float rt = 1f;
            // width first: a time wider than the widget wraps the texts, so the height is meaningless until it fits
            if (m.timeW > m.availW) rt = m.availW / (float) m.timeW;
            else if (m.mainH > hPx) rt = (hPx - (m.mainH - m.timeH)) / (float) Math.max(1, m.timeH);
            if (rt <= 0f) rt = 0.5f;
            if (tf > minTime && rt < 1f) {
                // 1. the time
                tf = Math.max(minTime, tf * rt * 0.97f);
            } else if (m.timeW > m.availW) {
                tf = Math.max(MIN_TIME, tf * rt * 0.97f);
            } else if (pf > 0f && s.vPaddingDp > 0) {
                // 2. the item padding (3 rows at most carry it, top and bottom)
                int padPx = dp(c, s.vPaddingDp * pf);
                pf = Math.max(0f, pf - (m.mainH - hPx) / (6f * dp(c, s.vPaddingDp)) - 0.05f);
                if (padPx == 0) pf = 0f;
            } else {
                // 3. time and texts together
                float r = Math.max(MIN_TEXT / df, hPx / (float) m.mainH * 0.97f);
                df = Math.max(MIN_TEXT, df * r);
                tf = Math.max(MIN_TIME, tf * r);
            }
            Fit n = new Fit(null, tf, df, pf, null, 0);
            if (n.sameScale(f)) break;
            f = n;
            v = clock(c, type, id, false, f);
        }
        if (m == null) return f.with(v);
        if (ch.gerhardt.yacw.BuildConfig.DEBUG) {
            android.util.Log.d("YACW", "fit " + slot + " tf=" + f.tf + " df=" + f.df + " pf=" + f.pf + " time=" + m.timeW + "/" + m.availW
                    + " height=" + m.mainH + "/" + hPx);
        }
        Fit r = new Fit(null, f.tf, f.df, f.pf, m.rows, m.mainH);
        if (FITS.size() > 64) FITS.clear();
        FITS.keySet().removeIf(k -> k.startsWith(slot));
        FITS.put(key, r);
        return r.with(faded(c, type, id, f, v, wPx, hPx));
    }

    /** Visible part (bitmap px) of each effect bitmap, by view id, while a widget is built a second time. */
    private static final ThreadLocal<java.util.Map<Integer, RectF>> EDGES = new ThreadLocal<>();
    /** Room kept between a fade and the widget border: the size a launcher reports may be a little off. */
    private static final float EDGE_DP = 2f;

    /** The bitmap for an effect image view: faded towards the widget border during the second build. */
    private static Bitmap edge(int viewId, Bitmap b) {
        java.util.Map<Integer, RectF> m = EDGES.get();
        return m == null ? b : ClockRenderer.fadeTo(b, m.get(viewId));
    }

    /**
     * The widget's border cuts off glow, fog and other effects that reach that far, which left a hard line. This
     * lays the built widget out at its size, finds where each effect bitmap meets the border and, where any is cut,
     * builds the widget once more with those bitmaps fading out just before the border. Sizes and positions stay.
     */
    private static RemoteViews faded(Context c, WidgetType type, int id, Fit f, RemoteViews v, int wPx, int hPx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || new WidgetStyle(c, type).fx == null) return v;
        java.util.Map<Integer, RectF> vis = new java.util.HashMap<>();
        try {
            Context ac = c.getApplicationContext();
            View root = v.apply(ac, new FrameLayout(ac));
            fillClocks(root);
            root.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, wPx, hPx);
            float e = dp(c, EDGE_DP);
            collect(root, root, new RectF(e, e, wPx - e, hPx - e), vis);
        } catch (Exception ex) {
            android.util.Log.w("YACW", "cannot lay out widget", ex);
            return v;
        }
        if (vis.isEmpty()) return v;
        EDGES.set(vis);
        try {
            return clock(c, type, id, false, f);
        } finally {
            EDGES.remove();
        }
    }

    /** For every shown effect bitmap below g: the part of it inside {@code inside} (root px), in bitmap px. */
    private static void collect(View root, View g, RectF inside, java.util.Map<Integer, RectF> out) {
        if (g.getVisibility() != View.VISIBLE) return;
        if (g instanceof android.widget.ImageView && g.getId() != View.NO_ID) {
            android.widget.ImageView iv = (android.widget.ImageView) g;
            android.graphics.drawable.Drawable d = iv.getDrawable();
            if (d instanceof android.graphics.drawable.BitmapDrawable) {
                Bitmap b = ((android.graphics.drawable.BitmapDrawable) d).getBitmap();
                if (b != null && ClockRenderer.overflow(b) != null && d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0) {
                    // bitmap px -> drawable -> view content -> root
                    android.graphics.Matrix m = new android.graphics.Matrix();
                    m.setScale(d.getIntrinsicWidth() / (float) b.getWidth(), d.getIntrinsicHeight() / (float) b.getHeight());
                    m.postConcat(iv.getImageMatrix());
                    float x = iv.getPaddingLeft(), y = iv.getPaddingTop();
                    for (View p = iv; p != root && p != null; p = (View) p.getParent()) {
                        x += p.getLeft() - p.getScrollX();
                        y += p.getTop() - p.getScrollY();
                        if (!(p.getParent() instanceof View)) break;
                    }
                    m.postTranslate(x, y);
                    android.graphics.Matrix inv = new android.graphics.Matrix();
                    if (m.invert(inv)) {
                        RectF r = new RectF(inside);
                        inv.mapRect(r);
                        out.put(g.getId(), r);
                    }
                }
            }
        }
        if (g instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) g;
            for (int i = 0; i < vg.getChildCount(); i++) collect(root, vg.getChildAt(i), inside, out);
        }
    }

    /** Lays the widget out off-screen at the given width; null if the views cannot be inflated here. */
    private static Measured measure(Context c, RemoteViews rv, int wPx) {
        try {
            // the application context: an AppCompat activity would inflate AppCompat views, which RemoteViews
            // cannot drive (e.g. AppCompatImageView.setImageBitmap), so every update from the settings would fail
            Context ac = c.getApplicationContext();
            FrameLayout parent = new FrameLayout(ac);
            View root = rv.apply(ac, parent);
            fillClocks(root);
            int unspec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            root.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), unspec);
            View main = root.findViewById(R.id.main);
            Measured m = new Measured();
            m.mainH = main.getMeasuredHeight();
            int availW = wPx - main.getPaddingLeft() - main.getPaddingRight();
            View col = root.findViewById(R.id.weather_col);
            if (col != null && col.getVisibility() == View.VISIBLE) {
                col.measure(unspec, unspec);
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) col.getLayoutParams();
                availW -= col.getMeasuredWidth() + Math.max(lp.leftMargin, lp.getMarginStart()) + Math.max(lp.rightMargin, lp.getMarginEnd());
            }
            m.availW = Math.max(1, availW);
            View time = root.findViewById(R.id.time_area);
            time.measure(unspec, unspec);
            m.timeW = time.getMeasuredWidth();
            m.timeH = time.getMeasuredHeight();
            StringBuilder rows = new StringBuilder();
            for (int r : ROWS) {
                View x = root.findViewById(r);
                rows.append(x != null && x.getVisibility() == View.VISIBLE ? '1' : '0');
            }
            m.rows = rows.toString();
            return m;
        } catch (Exception e) {
            android.util.Log.w("YACW", "cannot measure widget", e);
            return null;
        }
    }

    /**
     * A TextClock that is not attached to a window may not show any text (Android 17), so it would measure 0 px
     * wide. Give every clock its current text, with each digit replaced by the widest one, so the width check also
     * covers the minutes to come.
     */
    private static void fillClocks(View v) {
        if (v instanceof TextClock) {
            TextClock tc = (TextClock) v;
            CharSequence f = tc.is24HourModeEnabled() ? tc.getFormat24Hour() : tc.getFormat12Hour();
            if (f == null) f = tc.is24HourModeEnabled() ? tc.getFormat12Hour() : tc.getFormat24Hour();
            if (f == null) return;
            String zone = tc.getTimeZone();
            Calendar cal = Calendar.getInstance(zone == null ? TimeZone.getDefault() : TimeZone.getTimeZone(zone));
            String txt = DateFormat.format(f, cal).toString();
            char widest = '0';
            float best = -1;
            for (char d = '0'; d <= '9'; d++) {
                float w = tc.getPaint().measureText(String.valueOf(d));
                if (w > best) { best = w; widest = d; }
            }
            tc.setText(txt.replaceAll("[0-9]", String.valueOf(widest)));
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) fillClocks(g.getChildAt(i));
        }
    }

    // ------------------------------------------------------------------ clock widgets
    /** Builds a clock widget with the time size, small texts and item padding scaled by the fit's factors. */
    private static RemoteViews clock(Context c, WidgetType type, int id, boolean preview, Fit fit) {
        TimeZone tz = null; // device time zone
        WidgetStyle s = new WidgetStyle(c, type);
        s.timeSp *= fit.tf;
        s.dateSp *= fit.df;
        boolean wide = type == WidgetType.WIDE;
        int layout = s.fx != null
                ? (wide ? (s.shadow ? R.layout.widget_clock_wide_fx : R.layout.widget_clock_wide_fx_ns)
                        : (s.shadow ? R.layout.widget_clock_fx : R.layout.widget_clock_fx_ns))
                : (wide ? (s.shadow ? R.layout.widget_clock_wide : R.layout.widget_clock_wide_ns)
                        : (s.shadow ? R.layout.widget_clock : R.layout.widget_clock_ns));
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        backplate(v, s, s.backplate);

        // alignment
        int hg = s.hGravity;
        if (wide) {
            v.setInt(R.id.main, "setGravity", hg | Gravity.CENTER_VERTICAL);
            v.setInt(R.id.left, "setGravity", hg | Gravity.CENTER_VERTICAL);
            v.setInt(R.id.main, "setVerticalGravity", s.wideVGravity);
        } else {
            v.setInt(R.id.main, "setGravity", hg | Gravity.CENTER_VERTICAL);
        }
        v.setInt(R.id.date_area, "setGravity", hg);
        int vp = dp(c, s.vPaddingDp * fit.pf);
        for (int r : new int[]{R.id.date_area, R.id.battery_row}) v.setViewPadding(r, 0, vp, 0, vp);
        if (!wide) v.setViewPadding(R.id.weather_row, 0, vp, 0, vp);

        // ---- time
        if (s.bitmapTime) {
            v.removeAllViews(R.id.time_holder);
            v.setViewVisibility(R.id.time_holder, View.GONE);
            v.setViewVisibility(R.id.time_image, View.VISIBLE);
            Bitmap tb = edge(R.id.time_image, ClockRenderer.time(c, s, tz));
            v.setImageViewBitmap(R.id.time_image, tb);
            overflow(v, s, R.id.time_image, tb);
        } else {
            v.setViewVisibility(R.id.time_image, View.GONE);
            v.setViewVisibility(R.id.time_holder, View.VISIBLE);
            v.removeAllViews(R.id.time_holder);
            v.addView(R.id.time_holder, systemTime(c, s, tz));
        }
        click(c, v, R.id.time_area, Prefs.TAP_TIME, id, preview, s.highlight);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The time's box reaches down to the font's descent, which digits never use, so the gap below the time
            // grew with the time size. Pull the next row up so this gap is as large as the one between the date and
            // the weather line (the small text's own descent); it then scales with the fitted sizes. (Bitmap times
            // are cropped in ClockRenderer instead.) Always set: launchers reuse the views of the previous update.
            float trim = 0, top = 0;
            if (!s.bitmapTime) {
                Geom g = geom(s.font.family, s.type == WidgetType.TALL ? s.boldMinutes : s.boldHours);
                String dateFam = s.fontEverywhere && s.systemFont ? s.font.family : "sans-serif";
                trim = (g.descent - g.digitBottom) * spPx(c, s.timeSp) - geom(dateFam, false).descent * spPx(c, s.dateSp);
                // likewise above: the box starts at the font's ascent, well above the digits, which left an empty
                // band at the top of the widget; keep only a small gap above the digits
                Geom gh = geom(s.font.family, s.boldHours);
                top = (gh.ascent - gh.digitTop - TOP_GAP) * spPx(c, s.timeSp);
            }
            v.setViewLayoutMargin(R.id.time_area, RemoteViews.MARGIN_BOTTOM, -Math.max(0, trim), TypedValue.COMPLEX_UNIT_PX);
            v.setViewLayoutMargin(R.id.time_area, RemoteViews.MARGIN_TOP, -Math.max(0, top), TypedValue.COMPLEX_UNIT_PX);
        }

        // ---- date
        boolean showDate = Prefs.bool(c, Prefs.SHOW_DATE, true);
        boolean ampmToDate = !s.is24 && s.showAmPm && s.ampmInDate;
        int dateCode = Prefs.intStr(c, Prefs.DATE_FORMAT, 29);
        v.removeAllViews(R.id.date_holder);
        if (showDate || ampmToDate) {
            if (s.bitmapTexts || s.fxDate) {
                v.setViewVisibility(R.id.date_holder, View.GONE);
                v.setViewVisibility(R.id.date_image, View.VISIBLE);
                CharSequence d = showDate ? DateFormats.format(c, dateCode, tz, false, s.amCapital) : "";
                if (ampmToDate) d = ampmText(s, tz) + (showDate ? " - " + d : "");
                Bitmap db = edge(R.id.date_image, ClockRenderer.text(c, s, d.toString(), s.dateSp, s.cDate, s.fxDate));
                v.setImageViewBitmap(R.id.date_image, db);
                overflow(v, s, R.id.date_image, db);
            } else {
                v.setViewVisibility(R.id.date_image, View.GONE);
                v.setViewVisibility(R.id.date_holder, View.VISIBLE);
                String fam = s.fontEverywhere && s.systemFont ? s.font.family : "sans-serif";
                RemoteViews d = new RemoteViews(c.getPackageName(), WidgetLayouts.date(fam, s.shadow, showDate && DateFormats.upperCase(dateCode)));
                CharSequence fmt = showDate ? DateFormats.textClockFormat(dateCode, false) : "";
                if (ampmToDate) {
                    android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder("a");
                    if (showDate) b.append("' - '").append(fmt);
                    fmt = b;
                }
                d.setCharSequence(R.id.d_clock, "setFormat12Hour", fmt);
                d.setCharSequence(R.id.d_clock, "setFormat24Hour", fmt);
                if (tz != null) d.setString(R.id.d_clock, "setTimeZone", tz.getID());
                d.setTextColor(R.id.d_clock, s.cDate);
                d.setTextViewTextSize(R.id.d_clock, TypedValue.COMPLEX_UNIT_SP, s.dateSp);
                v.addView(R.id.date_holder, d);
            }
        } else {
            v.setViewVisibility(R.id.date_holder, View.GONE);
            v.setViewVisibility(R.id.date_image, View.GONE);
        }

        // ---- next alarm
        boolean[] reminder = {false};
        CharSequence alarm = nextAlarm(c, s, reminder);
        if (alarm != null) {
            v.setViewVisibility(R.id.alarm_row, View.VISIBLE);
            text(c, v, s, R.id.alarm_text, R.id.alarm_image, alarm, s.dateSp, s.cAlarm, s.fxAlarm);
            // alarm clock for alarms, calendar for calendar reminders
            v.setImageViewResource(R.id.alarm_icon, reminder[0] ? R.drawable.ic_calendar_month : R.drawable.ic_alarm);
            tint(v, R.id.alarm_icon, s.cAlarm);
            int isz = dp(c, s.dateSp);
            v.setInt(R.id.alarm_icon, "setMaxHeight", isz);
        } else {
            v.setViewVisibility(R.id.alarm_row, View.GONE);
        }
        click(c, v, R.id.date_area, Prefs.TAP_DATE, id, preview, s.highlight);

        // ---- battery
        int bat = Prefs.bool(c, Prefs.SHOW_BATTERY, false) ? battery(c) : -1;
        if (bat >= 0) {
            v.setViewVisibility(R.id.battery_row, View.VISIBLE);
            text(c, v, s, R.id.battery_text, R.id.battery_image, String.format(Locale.getDefault(), "%d%%", bat), s.dateSp, s.cBattery, s.fxBattery);
            tint(v, R.id.battery_icon, s.cBattery);
            click(c, v, R.id.battery_row, Prefs.TAP_BATTERY, id, preview, s.highlight);
        } else {
            v.setViewVisibility(R.id.battery_row, View.GONE);
        }

        // ---- weather
        boolean showWeather = Prefs.bool(c, Prefs.SHOW_WEATHER, true);
        WeatherData w = showWeather ? WeatherRepository.forWidget(c, id) : null;
        if (wide) {
            wideWeather(c, v, s, w, showWeather, id, preview);
        } else if (showWeather) {
            v.setViewVisibility(R.id.weather_row, View.VISIBLE);
            int isz = dp(c, s.dateSp * 1.15f);
            if (w == null) {
                v.setImageViewBitmap(R.id.weather_icon, WeatherIcons.tinted(c, R.drawable.ic_block, s.cWeather, isz));
                text(c, v, s, R.id.weather_text, R.id.weather_image, c.getString(R.string.weather_no_data), s.dateSp, s.cWeather, s.fxWeather);
            } else {
                v.setImageViewBitmap(R.id.weather_icon, WeatherIcons.bitmap(c, w.cond, w.isDay, s.weatherIcons, s.cWeather, isz));
                text(c, v, s, R.id.weather_text, R.id.weather_image, weatherLine(c, w), s.dateSp, s.cWeather, s.fxWeather);
            }
            click(c, v, R.id.weather_row, Prefs.TAP_WEATHER, id, preview, s.highlight);
        } else {
            v.setViewVisibility(R.id.weather_row, View.GONE);
        }

        return v;
    }

    private static String ampmText(WidgetStyle s, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz == null ? TimeZone.getDefault() : tz);
        String a = DateFormat.format("a", cal).toString();
        return s.amCapital ? a.toUpperCase(Locale.getDefault()) : a.toLowerCase(Locale.getDefault());
    }

    public static String weatherLine(Context c, WeatherData w) {
        StringBuilder b = new StringBuilder(Units.tempWithUnit(c, w.temp));
        if (Prefs.bool(c, Prefs.SHOW_COND_TEXT, true)) b.append("  ").append(condText(c, w));
        if (!w.alerts.isEmpty() && Prefs.bool(c, Prefs.SWA_ICON, true)) b.append("  ⚠");
        return b.toString();
    }

    /** Current condition as shown next to the temperature on the clock widgets, e.g. "(Cloudy)". */
    private static String condText(Context c, WeatherData w) {
        return c.getString(R.string.weather_cond_in_widget, c.getString(w.cond.text));
    }

    private static void wideWeather(Context c, RemoteViews v, WidgetStyle s, WeatherData w, boolean show, int id, boolean preview) {
        if (!show) {
            v.setViewVisibility(R.id.weather_col, View.GONE);
            return;
        }
        v.setViewVisibility(R.id.weather_col, View.VISIBLE);
        float big = s.dateSp * 2f;
        int isz = dp(c, big);
        if (w == null) {
            v.setImageViewBitmap(R.id.wide_weather_icon, WeatherIcons.tinted(c, R.drawable.ic_block, s.cWeather, isz));
            wideText(c, v, s, R.id.wide_temp, R.id.wide_temp_image, "--", big, s.cWeather);
            wideText(c, v, s, R.id.wide_cond, R.id.wide_cond_image, c.getString(R.string.weather_no_data), s.dateSp, s.cWeather);
            wideText(c, v, s, R.id.wide_loc, R.id.wide_loc_image, null, 0, 0);
        } else {
            v.setImageViewBitmap(R.id.wide_weather_icon, WeatherIcons.bitmap(c, w.cond, w.isDay, s.weatherIcons, s.cWeather, isz));
            wideText(c, v, s, R.id.wide_temp, R.id.wide_temp_image, Units.temp(c, w.temp), big, s.cWeather);
            if (Prefs.bool(c, Prefs.SHOW_COND_TEXT, true)) {
                String cond = condText(c, w);
                if (!w.alerts.isEmpty() && Prefs.bool(c, Prefs.SWA_ICON, true)) cond += "  ⚠";
                wideText(c, v, s, R.id.wide_cond, R.id.wide_cond_image, cond, s.dateSp, s.cWeather);
            } else {
                wideText(c, v, s, R.id.wide_cond, R.id.wide_cond_image, null, 0, 0);
            }
            StringBuilder loc = new StringBuilder();
            if (Prefs.bool(c, Prefs.WIDE_SHOW_LOCATION, true)) loc.append(w.place);
            if (Prefs.bool(c, Prefs.WIDE_SHOW_UPDATE_TIME, true)) {
                if (loc.length() > 0) loc.append(", ");
                loc.append(DateFormat.getTimeFormat(c).format(new java.util.Date(w.fetchedAt)));
            }
            wideText(c, v, s, R.id.wide_loc, R.id.wide_loc_image, loc.length() > 0 ? loc : null, s.dateSp * 0.9f, s.cWeather);
        }
        click(c, v, R.id.weather_col, Prefs.TAP_WEATHER, id, preview, s.highlight);
    }

    /** A text of the wide widget's weather column: hidden (null), a TextView, or a bitmap with the font effects. */
    private static void wideText(Context c, RemoteViews v, WidgetStyle s, int textId, int imageId, CharSequence t, float sp, int color) {
        if (t == null) {
            v.setViewVisibility(textId, View.GONE);
            v.setViewVisibility(imageId, View.GONE);
        } else if (s.fxWeather) {
            v.setViewVisibility(textId, View.GONE);
            v.setViewVisibility(imageId, View.VISIBLE);
            Bitmap b = edge(imageId, ClockRenderer.text(c, s, t.toString(), sp, color, true));
            v.setImageViewBitmap(imageId, b);
            overflow(v, s, imageId, b);
        } else {
            v.setViewVisibility(imageId, View.GONE);
            setText(v, textId, t, sp, color);
        }
    }

    private static void setText(RemoteViews v, int id, CharSequence t, float sp, int color) {
        v.setViewVisibility(id, View.VISIBLE);
        v.setTextViewText(id, t);
        v.setTextColor(id, color);
        v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp);
    }

    private static RemoteViews systemTime(Context c, WidgetStyle s, TimeZone tz) {
        RemoteViews t = new RemoteViews(c.getPackageName(), WidgetLayouts.time(s.font.family, s.shadow));
        boolean tall = s.type == WidgetType.TALL;
        String hp = s.hourPattern();
        int hoursId = s.boldHours ? R.id.t_hb : R.id.t_h;
        int minId = tall ? (s.boldMinutes ? R.id.t_m2b : R.id.t_m2) : (s.boldMinutes ? R.id.t_mb : R.id.t_m);
        int[] all = {R.id.t_h, R.id.t_hb, R.id.t_m, R.id.t_mb, R.id.t_m2, R.id.t_m2b, R.id.t_s, R.id.t_ps, R.id.t_a};
        for (int i : all) {
            t.setViewVisibility(i, View.GONE);
            if (tz != null) t.setString(i, "setTimeZone", tz.getID());
        }
        format(t, hoursId, hp);
        format(t, minId, "mm");
        float size = s.timeSp;
        show(t, hoursId, size, s.cHours);
        float minSize = s.smallMinutes ? size * 0.5f : size;
        show(t, minId, minSize, s.cMin);
        // The row aligns its children at the bottom of their boxes; smaller texts have a smaller descent, so they
        // are lifted by the difference to sit on the baseline of the hours.
        Geom g = geom(s.font.family, s.boldHours);
        float bigPx = spPx(c, size);
        if (s.smallMinutes) {
            float diff = bigPx - spPx(c, minSize);
            float lift = g.descent * diff;                                   // bottom: same baseline
            if (s.smallMinutesAlign == 2) lift += g.digitTop * diff;         // top: same digit top
            else if (s.smallMinutesAlign == 0) lift += g.digitTop * diff / 2; // center
            t.setViewPadding(minId, 0, 0, 0, Math.round(lift));
        }
        // colon
        int colonId = s.boldColon ? R.id.t_colonb : R.id.t_colon;
        t.setViewVisibility(R.id.t_colon, View.GONE);
        t.setViewVisibility(R.id.t_colonb, View.GONE);
        if (tall) {
            t.setViewVisibility(R.id.t_row2, View.VISIBLE);
        } else {
            t.setViewVisibility(colonId, View.VISIBLE);
            t.setTextViewText(colonId, s.showColon ? ":" : " ");
            t.setTextViewTextSize(colonId, TypedValue.COMPLEX_UNIT_SP, size);
            t.setTextColor(colonId, s.cHours);
        }
        // seconds
        float secSize = size * 0.42f;
        int secLift = Math.round(g.descent * (bigPx - spPx(c, secSize)));
        for (int i : new int[]{R.id.t_s, R.id.t_sep, R.id.t_ps, R.id.t_psep}) t.setViewPadding(i, 0, 0, 0, secLift);
        if (s.showSeconds) {
            String sep = s.secSeparator();
            format(t, R.id.t_s, "ss");
            show(t, R.id.t_s, secSize, s.cSec);
            setSep(t, R.id.t_sep, sep, secSize, s.cSec, View.VISIBLE);
            if (!s.secondsCentered) {
                // phantom copy on the left keeps HH:MM where it would be without seconds
                format(t, R.id.t_ps, "ss");
                show(t, R.id.t_ps, secSize, s.cSec);
                t.setViewVisibility(R.id.t_ps, View.INVISIBLE);
                setSep(t, R.id.t_psep, sep, secSize, s.cSec, View.INVISIBLE);
            } else {
                t.setViewVisibility(R.id.t_psep, View.GONE);
            }
        } else {
            t.setViewVisibility(R.id.t_sep, View.GONE);
            t.setViewVisibility(R.id.t_psep, View.GONE);
        }
        // AM/PM in the time area
        if (s.showAmPm && !s.ampmInDate && !tall) {
            format(t, R.id.t_a, "a");
            show(t, R.id.t_a, size * 0.3f, s.cAmPm);
            t.setViewPadding(R.id.t_a, dp(c, 3), 0, 0, Math.round(g.descent * (bigPx - spPx(c, size * 0.3f))));
        }
        return t;
    }

    private static void setSep(RemoteViews t, int id, String sep, float sp, int color, int vis) {
        if (sep.isEmpty()) {
            t.setViewVisibility(id, View.GONE);
            return;
        }
        t.setViewVisibility(id, vis);
        t.setTextViewText(id, sep);
        t.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(id, color);
    }

    private static void format(RemoteViews t, int id, String pattern) {
        t.setCharSequence(id, "setFormat12Hour", pattern);
        t.setCharSequence(id, "setFormat24Hour", pattern);
    }

    private static void show(RemoteViews t, int id, float sp, int color) {
        t.setViewVisibility(id, View.VISIBLE);
        t.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(id, color);
    }


    // ------------------------------------------------------------------ forecast widget
    public static RemoteViews forecast(Context c, int id, boolean preview) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
        boolean themeColors = Prefs.intStr(c, Prefs.FW_COLORS, 0) == 1;
        WidgetStyle s = new WidgetStyle(c, WidgetType.FORECAST);
        int fg, fg2, plate;
        if (themeColors) {
            int night = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            int theme = Prefs.intStr(c, Prefs.APP_THEME, 2);
            boolean dark = theme == 0 || (theme == 2 && night == android.content.res.Configuration.UI_MODE_NIGHT_YES);
            fg = dark ? 0xFFFFFFFF : 0xFF1C1B1F;
            fg2 = fg;
            plate = dark ? 0xCC1C1B1F : 0xCCFFFFFF;
        } else {
            fg = s.cHours;
            fg2 = s.cWeather;
            plate = s.backplateColor;
        }
        int alpha = Math.round(255 * (100 - Prefs.integer(c, Prefs.FW_OPACITY, 0)) / 100f);
        fg = WidgetStyle.withAlpha(fg, alpha);
        fg2 = WidgetStyle.withAlpha(fg2, alpha);
        if (Prefs.bool(c, Prefs.FW_BACKPLATE, true)) {
            v.setViewVisibility(R.id.backplate, View.VISIBLE);
            v.setImageViewResource(R.id.backplate, s.rounded ? R.drawable.backplate_rounded : R.drawable.backplate_square);
            tint(v, R.id.backplate, plate);
        } else {
            v.setViewVisibility(R.id.backplate, View.GONE);
        }
        int icons = Prefs.intStr(c, Prefs.FW_ICONS, 1);
        WeatherData w = WeatherRepository.forWidget(c, id);
        int[] txt = {R.id.fw_loc, R.id.fw_updated, R.id.fw_temp, R.id.fw_hilo, R.id.fw_feels, R.id.fw_cond, R.id.fw_details};
        for (int t : txt) v.setTextColor(t, t == R.id.fw_temp ? fg : fg2);
        tint(v, R.id.fw_pin, fg2);
        tint(v, R.id.fw_refresh, fg2);
        boolean highlight = s.highlight;
        click(c, v, R.id.fw_top, Prefs.FW_TAP_TOP, id, preview, highlight);
        click(c, v, R.id.fw_bottom, Prefs.FW_TAP_BOTTOM, id, preview, highlight);
        if (!preview) {
            v.setOnClickPendingIntent(R.id.fw_refresh, PendingIntent.getBroadcast(c, 900, new Intent(c, WidgetActionReceiver.class)
                    .setAction(WidgetActionReceiver.ACTION_REFRESH), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        int[][] cells = {{R.id.fw_c0, R.id.fw_c0_t, R.id.fw_c0_i, R.id.fw_c0_v}, {R.id.fw_c1, R.id.fw_c1_t, R.id.fw_c1_i, R.id.fw_c1_v},
                {R.id.fw_c2, R.id.fw_c2_t, R.id.fw_c2_i, R.id.fw_c2_v}, {R.id.fw_c3, R.id.fw_c3_t, R.id.fw_c3_i, R.id.fw_c3_v},
                {R.id.fw_c4, R.id.fw_c4_t, R.id.fw_c4_i, R.id.fw_c4_v}, {R.id.fw_c5, R.id.fw_c5_t, R.id.fw_c5_i, R.id.fw_c5_v}};
        if (w == null) {
            v.setViewVisibility(R.id.fw_content, View.GONE);
            v.setViewVisibility(R.id.fw_empty, View.VISIBLE);
            v.setTextColor(R.id.fw_empty, fg2);
            if (!highlight) v.setInt(R.id.fw_empty, "setBackgroundResource", 0);
            if (!preview) v.setOnClickPendingIntent(R.id.fw_empty, PendingIntent.getBroadcast(c, 901, new Intent(c, WidgetActionReceiver.class)
                    .setAction(WidgetActionReceiver.ACTION_REFRESH), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            return v;
        }
        v.setViewVisibility(R.id.fw_content, View.VISIBLE);
        v.setViewVisibility(R.id.fw_empty, View.GONE);
        v.setTextViewText(R.id.fw_loc, w.place + (w.alerts.isEmpty() || !Prefs.bool(c, Prefs.SWA_ICON, true) ? "" : "  ⚠"));
        v.setTextViewText(R.id.fw_updated, DateFormat.getTimeFormat(c).format(new java.util.Date(w.fetchedAt)));
        v.setTextViewText(R.id.fw_temp, Units.tempWithUnit(c, w.temp));
        WeatherData.Day today = w.today();
        boolean invert = Prefs.bool(c, Prefs.INVERT_LOW_HIGH, false);
        if (today != null) {
            String hi = "↑" + Units.temp(c, today.max), lo = "↓" + Units.temp(c, today.min);
            v.setTextViewText(R.id.fw_hilo, invert ? lo + "  " + hi : hi + "  " + lo);
        } else {
            v.setTextViewText(R.id.fw_hilo, "");
        }
        if (Prefs.bool(c, Prefs.FW_FEELS, true) && !Double.isNaN(w.feels)) {
            v.setViewVisibility(R.id.fw_feels, View.VISIBLE);
            v.setTextViewText(R.id.fw_feels, c.getString(R.string.weather_feels_like) + " " + Units.temp(c, w.feels));
        } else {
            v.setViewVisibility(R.id.fw_feels, View.GONE);
        }
        v.setImageViewBitmap(R.id.fw_icon, WeatherIcons.bitmap(c, w.cond, w.isDay, icons, fg2, dp(c, 40)));
        v.setTextViewText(R.id.fw_cond, c.getString(w.cond.text));
        StringBuilder det = new StringBuilder();
        if (Prefs.bool(c, Prefs.FW_WIND, true) && !Double.isNaN(w.wind)) det.append(Units.wind(c, w.wind)).append(' ').append(Units.windDir(w.windDir));
        if (Prefs.bool(c, Prefs.FW_HUMIDITY, true) && !Double.isNaN(w.humidity)) line(det).append("💧 ").append(Units.percent(w.humidity));
        if (Prefs.bool(c, Prefs.FW_PRESSURE, true) && !Double.isNaN(w.pressure)) line(det).append(Units.pressure(c, w.pressure));
        if (Prefs.bool(c, Prefs.FW_AQI, false) && w.aqi >= 0) line(det).append("AQI ").append(w.aqi);
        v.setTextViewText(R.id.fw_details, det);
        v.setViewVisibility(R.id.fw_details, det.length() == 0 ? View.GONE : View.VISIBLE);

        boolean hourly = Prefs.intStr(c, Prefs.FW_MODE, 0) == 1;
        TimeZone tz = TimeZone.getTimeZone(w.tz.isEmpty() ? TimeZone.getDefault().getID() : w.tz);
        java.text.SimpleDateFormat dayFmt = new java.text.SimpleDateFormat("EEE", Locale.getDefault());
        dayFmt.setTimeZone(tz);
        java.text.DateFormat hourFmt = DateFormat.getTimeFormat(c);
        hourFmt.setTimeZone(tz);
        int isz = dp(c, 24);
        long now = System.currentTimeMillis();
        List<Object> items = new ArrayList<>();
        if (hourly) {
            for (WeatherData.Hour h : w.hourly) if (h.time >= now - 1800_000L && items.size() < 6) items.add(h);
        } else {
            long todayStart = Weather.localMidnight(now, tz);
            for (WeatherData.Day d : w.daily) if (d.time >= todayStart && items.size() < 6) items.add(d);
        }
        for (int i = 0; i < cells.length; i++) {
            int[] cell = cells[i];
            if (i >= items.size()) {
                v.setViewVisibility(cell[0], View.INVISIBLE);
                continue;
            }
            v.setViewVisibility(cell[0], View.VISIBLE);
            v.setTextColor(cell[1], fg2);
            v.setTextColor(cell[3], fg2);
            Object o = items.get(i);
            if (o instanceof WeatherData.Hour) {
                WeatherData.Hour h = (WeatherData.Hour) o;
                v.setTextViewText(cell[1], hourFmt.format(new java.util.Date(h.time)));
                v.setImageViewBitmap(cell[2], WeatherIcons.bitmap(c, h.cond, h.isDay, icons, fg2, isz));
                v.setTextViewText(cell[3], Units.temp(c, h.temp));
            } else {
                WeatherData.Day d = (WeatherData.Day) o;
                v.setTextViewText(cell[1], dayFmt.format(new java.util.Date(d.time + 12 * 3600_000L)));
                v.setImageViewBitmap(cell[2], WeatherIcons.bitmap(c, d.cond, true, icons, fg2, isz));
                String hi = Units.temp(c, d.max), lo = Units.temp(c, d.min);
                v.setTextViewText(cell[3], invert ? lo + " " + hi : hi + " " + lo);
            }
        }
        return v;
    }

    private static StringBuilder line(StringBuilder b) {
        if (b.length() > 0) b.append('\n');
        return b;
    }
}
