package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.weather.Geo;
import ch.gerhardt.yacw.weather.Weather;

/** "Select city" dialog (Open-Meteo geocoding, keyless). */
public final class CitySearch {
    private CitySearch() {}

    public static void show(Context c, Consumer<Weather.Loc> result) {
        LinearLayout l = Dialogs.box(c);
        EditText q = new EditText(c);
        q.setSingleLine();
        q.setHint(R.string.city_search_title);
        q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        l.addView(q);
        ProgressBar pb = new ProgressBar(c);
        pb.setVisibility(android.view.View.GONE);
        l.addView(pb);
        TextView status = new TextView(c);
        l.addView(status);
        ListView list = new ListView(c);
        l.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Dialogs.dp(c, 320)));
        List<Weather.Loc> found = new ArrayList<>();
        ArrayAdapter<String> ad = new ArrayAdapter<>(c, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(ad);
        AlertDialog d = new MaterialAlertDialogBuilder(c).setTitle(R.string.city_search_title).setView(l)
                .setNegativeButton(R.string.cancel, null).show();
        Handler h = new Handler(Looper.getMainLooper());
        Runnable search = () -> {
            String s = q.getText().toString().trim();
            if (s.length() < 2) return;
            pb.setVisibility(android.view.View.VISIBLE);
            status.setText("");
            new Thread(() -> {
                try {
                    List<Weather.Loc> r = Geo.search(s);
                    h.post(() -> {
                        pb.setVisibility(android.view.View.GONE);
                        found.clear();
                        found.addAll(r);
                        ad.clear();
                        for (Weather.Loc x : r) ad.add(x.label());
                        status.setText(r.isEmpty() ? c.getString(R.string.city_search_none) : "");
                    });
                } catch (Exception e) {
                    h.post(() -> {
                        pb.setVisibility(android.view.View.GONE);
                        status.setText(c.getString(R.string.city_search_error, e.getMessage()));
                    });
                }
            }).start();
        };
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int x, int y) {}
            public void onTextChanged(CharSequence a, int b, int x, int y) {}
            public void afterTextChanged(android.text.Editable e) {
                h.removeCallbacks(search);
                h.postDelayed(search, 600);
            }
        });
        q.setOnEditorActionListener((v, id, ev) -> {
            if (id == EditorInfo.IME_ACTION_SEARCH || (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                h.removeCallbacks(search);
                search.run();
                return true;
            }
            return false;
        });
        list.setOnItemClickListener((p, v, pos, id) -> {
            d.dismiss();
            result.accept(found.get(pos));
        });
    }
}
