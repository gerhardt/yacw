package ch.gerhardt.yacw.debug;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ch.gerhardt.yacw.widget.WidgetUpdater;

/**
 * Debug builds only: refreshes all widgets, with extra weather=true also the weather (used by the emulator test
 * scripts after editing the preferences). With extra reminderInMin=N it registers an "alarm clock" entry N minutes
 * ahead the way a calendar app does (N=0 removes it), to test how the widget treats calendar reminders.
 * With extra fxSheet=true it draws every font-effect look into fx_looks.png (and the time it took into
 * fx_times.txt) in the app's external files folder, to check the effects without tapping through them.
 */
public class RefreshReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i.hasExtra("reminderInMin")) {
            AlarmManager am = c.getSystemService(AlarmManager.class);
            PendingIntent op = PendingIntent.getBroadcast(c, 4711, new Intent(c, RefreshReceiver.class), PendingIntent.FLAG_IMMUTABLE);
            int min = i.getIntExtra("reminderInMin", 0);
            if (min <= 0) {
                am.cancel(op);
            } else {
                PendingIntent show = PendingIntent.getBroadcast(c, 4712, new Intent(c, RefreshReceiver.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(System.currentTimeMillis() + min * 60_000L, show), op);
            }
        }
        if (i.getBooleanExtra("fxSheet", false)) {
            PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    fxSheet(c, i.getIntExtra("sp", 48), i.getStringExtra("text"));
                } finally {
                    pr.finish();
                }
            }).start();
            return;
        }
        WidgetUpdater.updateAll(c);
        if (i.getBooleanExtra("weather", false)) ch.gerhardt.yacw.weather.WeatherJobService.refreshNow(c, true);
    }

    private static void fxSheet(Context c, int sp, String text) {
        java.util.Map<String, ?> stored = ch.gerhardt.yacw.Prefs.get(c).getAll();
        int n = ch.gerhardt.yacw.widget.fx.FxLooks.LOOKS.length;
        String[] names = c.getResources().getStringArray(ch.gerhardt.yacw.R.array.fx_looks);
        android.graphics.Bitmap[] b = new android.graphics.Bitmap[n];
        StringBuilder times = new StringBuilder();
        int cw = 0, cht = 0;
        for (int k = 0; k < n; k++) {
            long t0 = System.nanoTime();
            ch.gerhardt.yacw.widget.fx.FxParams p = ch.gerhardt.yacw.widget.fx.FxParams.of(c,
                    ch.gerhardt.yacw.widget.fx.FxLooks.preview(stored, k));
            b[k] = ch.gerhardt.yacw.widget.ClockRenderer.sample(c, p, text == null ? "12:34" : text, sp, 0xFFFFFFFF);
            times.append(names[k]).append(": ").append((System.nanoTime() - t0) / 1_000_000).append(" ms, ")
                    .append(b[k].getWidth()).append('x').append(b[k].getHeight()).append('\n');
            cw = Math.max(cw, b[k].getWidth());
            cht = Math.max(cht, b[k].getHeight());
        }
        int cols = 3, rows = (n + cols - 1) / cols, lab = 40;
        android.graphics.Bitmap sheet = android.graphics.Bitmap.createBitmap(cols * cw, rows * (cht + lab), android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(sheet);
        android.graphics.Paint bg = new android.graphics.Paint();
        bg.setShader(new android.graphics.LinearGradient(0, 0, 0, sheet.getHeight(), 0xFF5B7186, 0xFF1D232B, android.graphics.Shader.TileMode.CLAMP));
        cv.drawPaint(bg);
        android.graphics.Paint tp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFFF00);
        tp.setTextSize(30);
        for (int k = 0; k < n; k++) {
            int x = (k % cols) * cw, y = (k / cols) * (cht + lab);
            cv.drawText(k + " " + names[k], x + 8, y + 32, tp);
            cv.drawBitmap(b[k], x + (cw - b[k].getWidth()) / 2f, y + lab, null);
        }
        java.io.File dir = c.getExternalFilesDir(null);
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(dir, "fx_looks.png"))) {
            sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
        } catch (java.io.IOException ignored) {
        }
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(dir, "fx_times.txt"))) {
            o.write(times.toString().getBytes());
        } catch (java.io.IOException ignored) {
        }
    }
}
