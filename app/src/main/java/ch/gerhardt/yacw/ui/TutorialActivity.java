package ch.gerhardt.yacw.ui;

import android.os.Bundle;
import android.text.Html;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;

/** Welcome / help pages (Help → Tutorial). */
public class TutorialActivity extends AppCompatActivity {
    private static final int[][] PAGES = {
            {R.string.tutorial_welcome_title, R.string.tutorial_welcome, R.mipmap.ic_launcher},
            {R.string.tutorial_howtoTitle, R.string.tutorial_howtoMsg, R.drawable.ic_touch_app},
            {R.string.tutorial_addTitle, R.string.tutorial_addMsg, R.drawable.ic_add},
            {R.string.tutorial_settingsTitle, R.string.tutorial_settingsMsg, R.drawable.ic_settings}};
    private int page;
    private ImageView img;
    private TextView title, msg;
    private MaterialButton next;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // counts as seen once shown: leaving it with the back gesture (which no longer calls onBackPressed on
        // Android 16+) must not bring it back on the next start
        Prefs.get(this).edit().putBoolean(Prefs.FIRST_RUN_DONE, true).apply();
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Dialogs.dp(this, 32);
        ViewCompat.setOnApplyWindowInsetsListener(l, (v, ins) -> {
            Insets i = ins.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(p + i.left, p + i.top, p + i.right, p + i.bottom);
            return ins;
        });
        img = new ImageView(this);
        l.addView(img, new LinearLayout.LayoutParams(Dialogs.dp(this, 120), Dialogs.dp(this, 120)));
        title = new TextView(this);
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, p, 0, p / 2);
        l.addView(title);
        msg = new TextView(this);
        msg.setTextSize(17);
        msg.setGravity(Gravity.CENTER);
        l.addView(msg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        next = new MaterialButton(this);
        l.addView(next);
        next.setOnClickListener(v -> {
            if (page < PAGES.length - 1) {
                page++;
                show();
            } else {
                Prefs.get(this).edit().putBoolean(Prefs.FIRST_RUN_DONE, true).apply();
                finish();
            }
        });
        setContentView(l);
        show();
    }

    private void show() {
        int[] pg = PAGES[page];
        title.setText(getString(pg[0], getString(R.string.app_name)));
        msg.setText(Html.fromHtml(getString(pg[1], getString(R.string.app_name)).replace("\n", "<br>"), Html.FROM_HTML_MODE_LEGACY));
        img.setImageResource(pg[2]);
        if (pg[2] != R.mipmap.ic_launcher) {
            img.setColorFilter(com.google.android.material.color.MaterialColors.getColor(img, androidx.appcompat.R.attr.colorPrimary));
        }
        next.setText(page < PAGES.length - 1 ? R.string.next : R.string.done);
    }
}
