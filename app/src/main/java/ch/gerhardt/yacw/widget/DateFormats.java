package ch.gerhardt.yacw.widget;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.StyleSpan;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** The 32 date formats (codes 0..31; the list shows them in the order of {@link #ORDER}). */
public final class DateFormats {
    private DateFormats() {}

    /** Display order of the list (codes as stored in the preference). */
    public static final int[] ORDER = {29, 30, 27, 28, 0, 1, 25, 26, 2, 3, 4, 5, 6, 7, 8, 9, 19, 20, 21, 10, 11, 12, 13, 14, 15, 16, 17, 18, 22, 23, 24, 31};

    /** Code 27 is shown in upper case ("SAT, DEC 5"). */
    public static boolean upperCase(int code) {
        return code == 27;
    }

    /** Returns a TextClock / DateFormat pattern for the code. */
    public static String pattern(int code) {
        Locale l = Locale.getDefault();
        switch (code) {
            case 0: return "EEEE, d MMMM";
            case 1: return "EEEE, MMMM d";
            case 2: {
                java.text.DateFormat df = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, l);
                String p = df instanceof SimpleDateFormat ? ((SimpleDateFormat) df).toPattern() : "d MMM yyyy";
                return p.replaceAll("(?<!y)y(?!y)", "yyyy");
            }
            case 3: return "EEEE d MMMM";
            case 4: return "EEEE MMMM d";
            case 5: return "c. d MMMM";
            case 6: return "c. MMMM d";
            case 7: return "d/MM/yyyy";
            case 8: return "MM/d/yyyy";
            case 9: return "yyyy/MM/d";
            case 10: return "dd.MM.yyyy";
            case 11: return "MM.dd.yyyy";
            case 12: return "yyyy.MM.dd";
            case 13: return "dd-MM-yyyy";
            case 14: return "MM-dd-yyyy";
            case 15: return "yyyy-MM-dd";
            case 16: return "EEEE, dd-MM-yyyy";
            case 17: return "c, dd-MM-yyyy";
            case 18: return "d. MMM. yyyy";
            case 19: return "yyyy/MM/d(c)";
            case 20: return "M/d(c)";
            case 21: return "MM/d(c)";
            case 22: return "c MMM d";
            case 23: return "cccc dd LLL yyyy";
            case 24: return "ccc, dd LLL yyyy";
            case 25: return "cccc d MMM";
            case 26: return "cccc MMM d";
            case 27: return DateFormat.getBestDateTimePattern(l, "EEEdMMM");
            case 28: return DateFormat.getBestDateTimePattern(l, "EEEdMMMyyyy");
            case 30: return DateFormat.getBestDateTimePattern(l, "EEEEMMMMd");
            case 31: return "EEE d MMM";
            default: return DateFormat.getBestDateTimePattern(l, "EEEMMMMd");
        }
    }

    /**
     * TextClock format: the pattern, with code 31 as a span-styled CharSequence (bold day), optionally followed by AM/PM.
     * Literal text in TextClock formats must be quoted, which DateFormat patterns already are.
     */
    public static CharSequence textClockFormat(int code, boolean appendAmPm) {
        String p = pattern(code);
        if (code != 31) return appendAmPm ? p + " a" : p;
        SpannableStringBuilder b = new SpannableStringBuilder("EEE ");
        int s = b.length();
        b.append("d");
        b.setSpan(new StyleSpan(Typeface.BOLD), s, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" MMM");
        if (appendAmPm) b.append(" a");
        return b;
    }

    /** Formatted date for bitmaps, samples and the date-format list. */
    public static CharSequence format(Context c, int code, TimeZone tz, boolean appendAmPm, boolean amCapital) {
        Calendar cal = Calendar.getInstance(tz == null ? TimeZone.getDefault() : tz);
        SimpleDateFormat f = new SimpleDateFormat(code == 31 ? "EEE d MMM" : pattern(code), Locale.getDefault());
        f.setTimeZone(cal.getTimeZone());
        String s = f.format(cal.getTime());
        String ampm = "";
        if (appendAmPm) {
            SimpleDateFormat a = new SimpleDateFormat("a", Locale.getDefault());
            a.setTimeZone(cal.getTimeZone());
            ampm = a.format(cal.getTime());
            ampm = " " + (amCapital ? ampm.toUpperCase(Locale.getDefault()) : ampm.toLowerCase(Locale.getDefault()));
        }
        if (code == 27) s = s.toUpperCase(Locale.getDefault());
        if (code != 31) return s + ampm;
        SimpleDateFormat d1 = new SimpleDateFormat("EEE ", Locale.getDefault());
        d1.setTimeZone(cal.getTimeZone());
        SpannableStringBuilder b = new SpannableStringBuilder(d1.format(cal.getTime()));
        int st = b.length();
        b.append(Integer.toString(cal.get(Calendar.DAY_OF_MONTH)));
        b.setSpan(new StyleSpan(Typeface.BOLD), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        SimpleDateFormat d2 = new SimpleDateFormat(" MMM", Locale.getDefault());
        d2.setTimeZone(cal.getTimeZone());
        b.append(d2.format(cal.getTime())).append(ampm);
        return b;
    }
}
