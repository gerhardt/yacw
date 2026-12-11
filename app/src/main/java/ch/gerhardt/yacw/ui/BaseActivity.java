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
    private ActivityResultLauncher<String[]> imageLauncher;
    private java.util.function.Consumer<Uri> afterImage;
    private ActivityResultLauncher<String> backupLauncher;
    private ActivityResultLauncher<String[]> restoreLauncher;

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
        imageLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), u -> {
            java.util.function.Consumer<Uri> r = afterImage;
            afterImage = null;
            if (r != null && u != null) r.accept(u);
        });
        backupLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), this::saveBackup);
        restoreLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::restoreBackup);
    }

    // ------------------------------------------------------------------ back up and restore
    /** General → Back up settings: the user chooses where the file goes. */
    public void backup() {
        backupLauncher.launch(Backup.fileName());
    }

    /** General → Restore settings: the user chooses a backup file. */
    public void restore() {
        restoreLauncher.launch(new String[]{"application/zip", "application/octet-stream", "application/x-zip-compressed"});
    }

    private void saveBackup(Uri u) {
        if (u == null) return;
        new Thread(() -> {
            boolean ok;
            try {
                Backup.save(this, u);
                ok = true;
            } catch (Exception e) {
                android.util.Log.w("YACW", "backup failed", e);
                ok = false;
            }
            final boolean done = ok;
            runOnUiThread(() -> Toast.makeText(this, done ? R.string.backup_saved : R.string.backup_save_failed, Toast.LENGTH_SHORT).show());
        }).start();
    }

    private void restoreBackup(Uri u) {
        if (u == null) return;
        new Thread(() -> {
            Backup.Content b;
            try {
                b = Backup.read(this, u);
            } catch (Exception e) {
                android.util.Log.w("YACW", "not a backup", e);
                runOnUiThread(() -> Toast.makeText(this, R.string.backup_bad_file, Toast.LENGTH_LONG).show());
                return;
            }
            runOnUiThread(() -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.backup_restore)
                    .setMessage(R.string.backup_restore_confirm)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.backup_restore_button, (d, w) -> new Thread(() -> {
                        boolean ok;
                        try {
                            Backup.apply(this, b);
                            ok = true;
                        } catch (Exception e) {
                            android.util.Log.w("YACW", "restore failed", e);
                            ok = false;
                        }
                        final boolean done = ok;
                        runOnUiThread(() -> {
                            Toast.makeText(this, done ? R.string.backup_restored : R.string.backup_bad_file, Toast.LENGTH_SHORT).show();
                            WidgetUpdater.updateAll(this);
                            ch.gerhardt.yacw.App.applyTheme(this);
                            recreate();
                        });
                    }).start())
                    .show());
        }).start();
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

    /** Lets the user choose a picture (image fill of the font effects). */
    public void pickImage(java.util.function.Consumer<Uri> after) {
        afterImage = after;
        imageLauncher.launch(new String[]{"image/*"});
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
