package ch.gerhardt.yacw.weather;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.PersistableBundle;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/** Periodic and on-demand weather refresh via the platform JobScheduler (no WorkManager / Play Services). */
public class WeatherJobService extends JobService {
    private static final int JOB_PERIODIC = 1001, JOB_NOW = 1002;

    @SuppressWarnings("deprecation")
    private static boolean needsNetwork(JobInfo j) {
        return android.os.Build.VERSION.SDK_INT >= 28 ? j.getRequiredNetwork() != null : j.getNetworkType() != JobInfo.NETWORK_TYPE_NONE;
    }

    public static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        int h = Prefs.intStr(c, Prefs.WEATHER_INTERVAL, 2);
        if (!Prefs.bool(c, Prefs.SHOW_WEATHER, true) || h < 0) {
            js.cancel(JOB_PERIODIC);
            return;
        }
        long period = h == 0 ? 30 * 60_000L : h * 3600_000L;
        // Breezy Weather sends its data itself: the job then only drops past hours, without the network
        int net = Breezy.selected(c) ? JobInfo.NETWORK_TYPE_NONE : JobInfo.NETWORK_TYPE_ANY;
        JobInfo existing = js.getPendingJob(JOB_PERIODIC);
        if (existing != null && existing.getIntervalMillis() == period && needsNetwork(existing) == (net != JobInfo.NETWORK_TYPE_NONE)) return;
        try {
            js.schedule(new JobInfo.Builder(JOB_PERIODIC, new ComponentName(c, WeatherJobService.class))
                .setPeriodic(period, Math.min(period / 2, 15 * 60_000L))
                .setRequiredNetworkType(net)
                .setPersisted(true)
                .build());
        } catch (RuntimeException e) {
            android.util.Log.w("YACW", "schedule failed", e);
        }
    }

    /** One-off refresh as soon as a network is available. */
    public static void refreshNow(Context c, boolean force) {
        PersistableBundle b = new PersistableBundle();
        b.putBoolean("force", force);
        try {
            c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(JOB_NOW, new ComponentName(c, WeatherJobService.class))
                    .setRequiredNetworkType(Breezy.selected(c) ? JobInfo.NETWORK_TYPE_NONE : JobInfo.NETWORK_TYPE_ANY)
                    .setExtras(b)
                    .build());
        } catch (RuntimeException e) {
            android.util.Log.w("YACW", "refresh failed", e);
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        boolean force = params.getJobId() == JOB_NOW && params.getExtras().getBoolean("force", false);
        new Thread(() -> {
            boolean ok = WeatherRepository.refresh(getApplicationContext(), force);
            WidgetUpdater.updateAll(getApplicationContext());
            jobFinished(params, !ok && params.getJobId() == JOB_PERIODIC);
        }, "weather-refresh").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
