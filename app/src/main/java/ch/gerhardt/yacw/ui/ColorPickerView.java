package ch.gerhardt.yacw.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** Saturation/value square, hue bar and optional alpha bar. */
public class ColorPickerView extends View {
    public interface Listener { void onColor(int color); }

    private final float d;
    private final boolean withAlpha;
    private final float[] hsv = new float[3];
    private int alpha = 255;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF sv = new RectF(), hue = new RectF(), al = new RectF();
    private int dragging = -1;
    private Listener listener;
    private Shader checker;

    public ColorPickerView(Context c, int color, boolean withAlpha) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        this.withAlpha = withAlpha;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2 * d);
        stroke.setColor(Color.WHITE);
        setColor(color);
    }

    public void setListener(Listener l) { listener = l; }

    public void setColor(int color) {
        Color.colorToHSV(color, hsv);
        alpha = withAlpha ? Color.alpha(color) : 255;
        invalidate();
    }

    public int color() {
        return Color.HSVToColor(alpha, hsv);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        int height = Math.round(width * 0.62f + (withAlpha ? 44 : 0) * d);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float bar = 28 * d, gap = 14 * d;
        sv.set(0, 0, w - bar - gap, w * 0.62f);
        hue.set(w - bar, 0, w, sv.bottom);
        al.set(0, sv.bottom + gap, w, sv.bottom + gap + bar);
        Bitmap b = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        b.setPixel(0, 0, 0xFFCCCCCC); b.setPixel(1, 1, 0xFFCCCCCC); b.setPixel(1, 0, 0xFFFFFFFF); b.setPixel(0, 1, 0xFFFFFFFF);
        Bitmap big = Bitmap.createScaledBitmap(b, Math.round(16 * d), Math.round(16 * d), false);
        checker = new BitmapShader(big, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    @Override
    protected void onDraw(Canvas c) {
        int pure = Color.HSVToColor(new float[]{hsv[0], 1, 1});
        Shader val = new LinearGradient(sv.left, sv.top, sv.left, sv.bottom, Color.WHITE, Color.BLACK, Shader.TileMode.CLAMP);
        Shader sat = new LinearGradient(sv.left, sv.top, sv.right, sv.top, Color.WHITE, pure, Shader.TileMode.CLAMP);
        p.setShader(new ComposeShader(val, sat, PorterDuff.Mode.MULTIPLY));
        c.drawRoundRect(sv, 6 * d, 6 * d, p);
        int[] hues = new int[7];
        for (int i = 0; i < 7; i++) hues[i] = Color.HSVToColor(new float[]{360f - i * 60f, 1, 1});
        p.setShader(new LinearGradient(hue.left, hue.top, hue.left, hue.bottom, hues, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(hue, 6 * d, 6 * d, p);
        if (withAlpha) {
            p.setShader(checker);
            c.drawRoundRect(al, 6 * d, 6 * d, p);
            int rgb = Color.HSVToColor(hsv);
            p.setShader(new LinearGradient(al.left, al.top, al.right, al.top, rgb & 0xFFFFFF, rgb | 0xFF000000, Shader.TileMode.CLAMP));
            c.drawRoundRect(al, 6 * d, 6 * d, p);
        }
        p.setShader(null);
        // markers
        float x = sv.left + hsv[1] * sv.width(), y = sv.top + (1 - hsv[2]) * sv.height();
        stroke.setColor(Color.BLACK);
        c.drawCircle(x, y, 9 * d, stroke);
        stroke.setColor(Color.WHITE);
        c.drawCircle(x, y, 7 * d, stroke);
        float hy = hue.top + (1 - hsv[0] / 360f) * hue.height();
        c.drawRect(hue.left - 2 * d, hy - 3 * d, hue.right + 2 * d, hy + 3 * d, stroke);
        if (withAlpha) {
            float ax = al.left + alpha / 255f * al.width();
            c.drawRect(ax - 3 * d, al.top - 2 * d, ax + 3 * d, al.bottom + 2 * d, stroke);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            if (hue.contains(x, y) || (x > sv.right && y < sv.bottom)) dragging = 1;
            else if (withAlpha && y > sv.bottom) dragging = 2;
            else dragging = 0;
        }
        if (dragging == 0) {
            hsv[1] = clamp((x - sv.left) / sv.width());
            hsv[2] = 1 - clamp((y - sv.top) / sv.height());
        } else if (dragging == 1) {
            hsv[0] = 360f * (1 - clamp((y - hue.top) / hue.height()));
        } else if (dragging == 2) {
            alpha = Math.round(255 * clamp((x - al.left) / al.width()));
        }
        if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) dragging = -1;
        invalidate();
        if (listener != null) listener.onColor(color());
        return true;
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }
}
