package ch.gerhardt.yacw.weather;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.CancellationSignal;

import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Device location via the platform LocationManager only (no Google Play Services). Approximate accuracy is enough. */
public final class LocationHelper {
    private LocationHelper() {}

    public static boolean hasPermission(Context c) {
        return ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasBackgroundPermission(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return hasPermission(c);
        return ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Blocking; call from a background thread. Returns null if no fix could be obtained. */
    @SuppressWarnings("MissingPermission")
    public static Location current(Context c, long timeoutMs) {
        if (!hasPermission(c)) return null;
        LocationManager lm = c.getSystemService(LocationManager.class);
        if (lm == null) return null;
        String provider = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) provider = LocationManager.FUSED_PROVIDER;
        else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) provider = LocationManager.NETWORK_PROVIDER;
        else if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) provider = LocationManager.GPS_PROVIDER;
        Location best = lastKnown(lm);
        if (provider != null) {
            AtomicReference<Location> ref = new AtomicReference<>();
            CountDownLatch latch = new CountDownLatch(1);
            CancellationSignal cs = new CancellationSignal();
            try {
                LocationManagerCompat.getCurrentLocation(lm, provider, cs, Executors.newSingleThreadExecutor(), l -> {
                    ref.set(l);
                    latch.countDown();
                });
                if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) cs.cancel();
            } catch (Exception ignored) {
            }
            if (ref.get() != null) best = ref.get();
        }
        return best;
    }

    @SuppressWarnings("MissingPermission")
    private static Location lastKnown(LocationManager lm) {
        Location best = null;
        for (String p : lm.getProviders(true)) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (Exception ignored) {
            }
        }
        return best;
    }
}
