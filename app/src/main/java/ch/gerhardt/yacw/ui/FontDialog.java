package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

import ch.gerhardt.yacw.Prefs;
import ch.gerhardt.yacw.R;
import ch.gerhardt.yacw.fonts.FontManager;
import ch.gerhardt.yacw.widget.WidgetUpdater;

/**
 * Time font chooser: grid of "12:34" samples. "SYSTEM" fonts are rendered by the launcher; bundled fonts and the
 * user's installed fonts (any number, .ttf/.otf) are drawn by the app. Long-press one of your fonts to rename/remove it.
 */
public final class FontDialog {
    private FontDialog() {}

    public static void show(BaseActivity a) {
        boolean[] all = {!FontManager.current(a).isSystem()};
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        // the list gets about half the screen at most; it is the only part that shrinks when the dialog does not
        // fit (small screens, large font size or display zoom), so the note and the buttons below always stay visible
        int listH = Math.max(Dialogs.dp(a, 160), Math.round(dm.heightPixels * 0.5f));
        RecyclerView rv = new RecyclerView(a) {
            @Override
            protected void onMeasure(int w, int h) {
                if (MeasureSpec.getMode(h) != MeasureSpec.EXACTLY) {
                    int max = MeasureSpec.getMode(h) == MeasureSpec.AT_MOST ? Math.min(listH, MeasureSpec.getSize(h)) : listH;
                    h = MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
                }
                super.onMeasure(w, h);
            }
        };
        rv.setLayoutManager(new LinearLayoutManager(a));
        // tinted list panel
        rv.setBackgroundColor(MaterialColors.getColor(a, com.google.android.material.R.attr.colorSecondaryContainer, 0xFFD0E4E8));
        // weight 1: when the dialog gets less height than it asks for, the list absorbs the difference
        box.addView(rv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        TextView info = new TextView(a);
        info.setPadding(Dialogs.dp(a, 10), 0, Dialogs.dp(a, 4), 0);
        info.setTextSize(13);
        // explanatory note: always exactly three lines high (so the dialog keeps its size when the text changes),
        // scrollable when the text is longer (long translations)
        int noteH = info.getLineHeight() * 3 + Dialogs.dp(a, 4);
        android.widget.ScrollView noteScroll = new android.widget.ScrollView(a) {
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(noteH, MeasureSpec.EXACTLY));
            }
        };
        noteScroll.setScrollbarFadingEnabled(false);
        LinearLayout foot = new LinearLayout(a);
        foot.setGravity(Gravity.TOP);
        foot.setPadding(Dialogs.dp(a, 20), Dialogs.dp(a, 10), Dialogs.dp(a, 20), 0);
        android.widget.ImageView ic = new android.widget.ImageView(a);
        ic.setImageResource(R.drawable.ic_info);
        ic.setColorFilter(MaterialColors.getColor(a, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF444444));
        foot.addView(ic, new LinearLayout.LayoutParams(Dialogs.dp(a, 18), Dialogs.dp(a, 18)));
        noteScroll.addView(info);
        foot.addView(noteScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(foot);
        // "Show all / Only SYSTEM" and "Install fonts…" side by side inside the dialog, so the dialog's own
        // button bar holds only "Cancel" and never stacks (long labels in some languages)
        MaterialButton toggle = new MaterialButton(a, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        MaterialButton install = new MaterialButton(a, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        MaterialButton[] buttons = {toggle, install};
        // side by side when every word of both labels fits into half the width, otherwise one below the other
        // (large font size or long translations), so a label is never broken inside a word or cut off
        LinearLayout actions = new LinearLayout(a) {
            @Override
            protected void onMeasure(int w, int h) {
                int half = (MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight()) / 2 - Dialogs.dp(a, 8);
                boolean fits = true;
                for (MaterialButton b : buttons) {
                    float word = 0;
                    for (String part : b.getText().toString().split("\\s+")) word = Math.max(word, b.getPaint().measureText(part));
                    if (word > half - b.getPaddingLeft() - b.getPaddingRight()) fits = false;
                }
                setOrientation(fits ? HORIZONTAL : VERTICAL);
                for (MaterialButton b : buttons) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
                    lp.width = fits ? 0 : ViewGroup.LayoutParams.MATCH_PARENT;
                    lp.weight = fits ? 1 : 0;
                }
                super.onMeasure(w, h);
            }
        };
        actions.setPadding(Dialogs.dp(a, 12), Dialogs.dp(a, 4), Dialogs.dp(a, 12), 0);
        install.setText(R.string.font_install);
        for (MaterialButton b : buttons) {
            b.setMaxLines(2);
            b.setPadding(Dialogs.dp(a, 12), b.getPaddingTop(), Dialogs.dp(a, 12), b.getPaddingBottom());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Dialogs.dp(a, 4), 0, Dialogs.dp(a, 4), 0);
            actions.addView(b, lp);
        }
        box.addView(actions);
        AlertDialog[] d = new AlertDialog[1];
        Adapter ad = new Adapter(a, f -> {
            boolean before = FontManager.current(a).isSystem();
            Prefs.get(a).edit().putString(Prefs.TIME_FONT, f.id).apply();
            WidgetUpdater.updateAll(a);
            // "Show seconds" works with SYSTEM fonts only; say so when a font change shows or hides them
            if (Prefs.bool(a, Prefs.SHOW_SECONDS, false) && Prefs.intStr(a, Prefs.DISPLAY_METHOD, 0) != 2 && before != f.isSystem()) {
                Toast.makeText(a, f.isSystem() ? R.string.seconds_now_shown : R.string.seconds_now_hidden, Toast.LENGTH_LONG).show();
            }
            if (d[0] != null) d[0].dismiss();
        });
        rv.setAdapter(ad);
        Runnable refresh = () -> {
            ad.set(FontManager.all(a, all[0]));
            info.setText(all[0] ? R.string.font_showing_all : R.string.font_showing_system);
            noteScroll.scrollTo(0, 0);
            toggle.setText(all[0] ? R.string.font_show_system : R.string.font_show_all);
        };
        ad.onChanged = refresh;
        toggle.setOnClickListener(v -> {
            all[0] = !all[0];
            refresh.run();
        });
        install.setOnClickListener(v -> a.pickFonts(() -> {
            all[0] = true;
            refresh.run();
        }));
        d[0] = new MaterialAlertDialogBuilder(a).setTitle(R.string.pref_timeFontTitle).setView(box)
                .setNegativeButton(R.string.cancel, null).create();
        d[0].setOnShowListener(x -> {
            refresh.run();
            int pos = ad.indexOfCurrent();
            if (pos > 2) rv.scrollToPosition(pos - 2);
        });
        d[0].show();
    }

    interface Pick { void onPick(FontManager.FontInfo f); }

    static final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final BaseActivity a;
        private final Pick pick;
        private List<FontManager.FontInfo> items;
        private String current;
        Runnable onChanged;

        Adapter(BaseActivity a, Pick pick) {
            this.a = a;
            this.pick = pick;
        }

        void set(List<FontManager.FontInfo> l) {
            items = l;
            current = FontManager.current(a).id;
            notifyDataSetChanged();
        }

        @Override
        public int getItemCount() {
            return items == null ? 0 : items.size();
        }

        int indexOfCurrent() {
            if (items == null) return 0;
            for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(current)) return i;
            return 0;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Dialogs.dp(a, 12), 0, 0, 0);
            row.setMinimumHeight(Dialogs.dp(a, 76));
            row.setBackgroundResource(R.drawable.tap_highlight);
            row.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            android.widget.RadioButton rb = new android.widget.RadioButton(a);
            rb.setClickable(false);
            rb.setFocusable(false);
            row.addView(rb);
            LinearLayout mid = new LinearLayout(a);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setGravity(Gravity.CENTER);
            TextView sample = new TextView(a);
            sample.setGravity(Gravity.CENTER);
            sample.setTextSize(42);
            sample.setSingleLine();
            int onList = MaterialColors.getColor(a, com.google.android.material.R.attr.colorOnSecondaryContainer, 0xFF1C1B1F);
            sample.setTextColor(onList);
            sample.setText(R.string.sample_time);
            mid.addView(sample);
            TextView label = new TextView(a);
            label.setTextSize(11);
            label.setSingleLine();
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setTextColor((onList & 0x00FFFFFF) | 0xB3000000); // 70 % of the sample colour, readable in light and dark
            label.setGravity(Gravity.CENTER);
            mid.addView(label);
            row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView badge = new TextView(a);
            badge.setTextSize(11);
            badge.setTextColor(0xFF1C1B1F);
            badge.setPadding(Dialogs.dp(a, 4), Dialogs.dp(a, 2), Dialogs.dp(a, 4), Dialogs.dp(a, 2));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Dialogs.dp(a, 64), ViewGroup.LayoutParams.WRAP_CONTENT);
            badge.setGravity(Gravity.CENTER);
            row.addView(badge, blp);
            return new RecyclerView.ViewHolder(row) {};
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int pos) {
            FontManager.FontInfo f = items.get(pos);
            LinearLayout row = (LinearLayout) h.itemView;
            android.widget.RadioButton rb = (android.widget.RadioButton) row.getChildAt(0);
            LinearLayout mid = (LinearLayout) row.getChildAt(1);
            TextView sample = (TextView) mid.getChildAt(0), label = (TextView) mid.getChildAt(1), badge = (TextView) row.getChildAt(2);
            sample.setTypeface(FontManager.typeface(a, f, false));
            label.setText(f.label);
            rb.setChecked(f.id.equals(current));
            if (f.type == FontManager.TYPE_SYSTEM || f.type == FontManager.TYPE_USER) {
                badge.setVisibility(View.VISIBLE);
                badge.setText(f.type == FontManager.TYPE_SYSTEM ? R.string.font_badge_system : R.string.font_badge_user);
                badge.setBackgroundColor(a.getColor(f.type == FontManager.TYPE_SYSTEM ? R.color.badge_system : R.color.badge_user));
                badge.setTextColor(f.type == FontManager.TYPE_SYSTEM ? 0xFF1C1B1F : 0xFFFFFFFF);
            } else {
                badge.setVisibility(View.INVISIBLE);
            }
            row.setOnClickListener(v -> pick.onPick(f));
            row.setOnLongClickListener(v -> {
                if (f.type != FontManager.TYPE_USER) return false;
                manage(f);
                return true;
            });
        }

        private void manage(FontManager.FontInfo f) {
            String[] opts = {a.getString(R.string.font_rename), a.getString(R.string.font_remove)};
            new MaterialAlertDialogBuilder(a).setTitle(a.getString(R.string.font_manage_title, f.label))
                    .setItems(opts, (d, w) -> {
                        if (w == 0) {
                            EditText et = new EditText(a);
                            et.setInputType(InputType.TYPE_CLASS_TEXT);
                            et.setText(f.label);
                            LinearLayout l = Dialogs.box(a);
                            l.addView(et);
                            new MaterialAlertDialogBuilder(a).setTitle(R.string.font_rename).setView(l)
                                    .setPositiveButton(R.string.ok, (d2, w2) -> {
                                        try {
                                            FontManager.rename(a, f, et.getText().toString().trim());
                                        } catch (Exception e) {
                                            Toast.makeText(a, String.valueOf(e.getMessage()), Toast.LENGTH_SHORT).show();
                                        }
                                        WidgetUpdater.updateAll(a);
                                        if (onChanged != null) onChanged.run();
                                    })
                                    .setNegativeButton(R.string.cancel, null).show();
                        } else {
                            new MaterialAlertDialogBuilder(a).setMessage(a.getString(R.string.font_remove_confirm, f.label))
                                    .setPositiveButton(R.string.font_remove, (d2, w2) -> {
                                        FontManager.remove(a, f);
                                        WidgetUpdater.updateAll(a);
                                        if (onChanged != null) onChanged.run();
                                    })
                                    .setNegativeButton(R.string.cancel, null).show();
                        }
                    }).show();
        }
    }
}
