package ch.gerhardt.yacw.ui;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.fonts.FontManager;
import ch.gerhardt.yacw.weather.WeatherJobService;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/** Permission and document launchers shared by the main screen and the sub-screens. */
public abstract class BaseActivity extends AppCompatActivity {
    private ActivityResultLauncher<String[]> locationLauncher;
    private ActivityResultLauncher<String> bgLocationLauncher, notificationLauncher;
    private ActivityResultLauncher<String[]> fontLauncher;
    private Runnable afterPermission;
    private Runnable afterFonts;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        locationLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
            WeatherJobService.refreshNow(this, true);
            done();
        });
        bgLocationLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), r -> done());
        notificationLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), r -> done());
        fontLauncher = registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::installFonts);
    }

    private void done() {
        Runnable r = afterPermission;
        afterPermission = null;
        if (r != null) r.run();
        onPermissionsChanged();
    }

    /** Called after any permission request returned. */
    protected void onPermissionsChanged() {}

    public void requestLocation(Runnable after) {
        afterPermission = after;
        locationLauncher.launch(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION});
    }

    public void requestBackgroundLocation(Runnable after) {
        afterPermission = after;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
        else done();
    }

    public void requestNotifications(Runnable after) {
        afterPermission = after;
        if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        else done();
    }

    public void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
                return;
            } catch (Exception ignored) {
            }
        }
        openAppSettings();
    }

    public void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    public void pickFonts(Runnable after) {
        afterFonts = after;
        fontLauncher.launch(new String[]{"font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/x-font-otf",
                "application/font-sfnt", "application/vnd.ms-opentype", "application/octet-stream"});
    }

    private void installFonts(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        new Thread(() -> {
            int ok = 0;
            StringBuilder bad = new StringBuilder();
            String last = null;
            for (Uri u : uris) {
                try {
                    String id = FontManager.install(this, u);
                    if (id == null) throw new java.io.IOException("not a font");
                    last = id;
                    ok++;
                } catch (Exception e) {
                    if (bad.length() > 0) bad.append(", ");
                    String n = null;
                    try {
                        n = FontManager.displayName(getContentResolver(), u);
                    } catch (Exception ignored) {
                    }
                    bad.append(n != null ? n : u.getLastPathSegment());
                }
            }
            final int n = ok;
            final String sel = last;
            runOnUiThread(() -> {
                if (n > 0) Toast.makeText(this, getString(R.string.font_installed, n), Toast.LENGTH_SHORT).show();
                if (bad.length() > 0) Toast.makeText(this, getString(R.string.font_install_bad, bad), Toast.LENGTH_LONG).show();
                if (n == 1 && sel != null) {
                    ch.gerhardt.yacw.Prefs.get(this).edit().putString(ch.gerhardt.yacw.Prefs.TIME_FONT, sel).apply();
                }
                WidgetUpdater.updateAll(this);
                if (afterFonts != null) afterFonts.run();
            });
        }).start();
    }
}
