package com.example.receiptscan.ui;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/** 2本指で拡大縮小、1本指で移動、ダブルタップで拡大／元に戻す画像ビュー。 */
public class ZoomImageView extends ImageView {
    static final float MAX_ZOOM = 8f, DOUBLE_TAP_ZOOM = 3f;
    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    /** 画面に収まる倍率（これが1倍）。 */
    private float baseScale = 1f;
    private final ScaleGestureDetector scaler;
    private final GestureDetector gestures;

    public ZoomImageView(Context c) {
        super(c);
        setScaleType(ScaleType.MATRIX);
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoomBy(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                matrix.postTranslate(-dx, -dy);
                apply();
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                if (zoom() > 1.05f) fit();
                else zoomBy(DOUBLE_TAP_ZOOM, e.getX(), e.getY());
                return true;
            }
        });
    }

    /** 今の倍率（画面に収まる大きさが1）。 */
    public float zoom() {
        matrix.getValues(values);
        return values[Matrix.MSCALE_X] / baseScale;
    }

    public void zoomBy(float factor, float fx, float fy) {
        float target = Math.max(1f, Math.min(MAX_ZOOM, zoom() * factor));
        float f = target / zoom();
        matrix.postScale(f, f, fx, fy);
        apply();
    }

    /** 画面に収まる大きさに戻す。 */
    public void fit() {
        Drawable d = getDrawable();
        int w = getWidth(), h = getHeight();
        if (d == null || w == 0 || h == 0) return;
        int dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
        baseScale = Math.min((float) w / dw, (float) h / dh);
        matrix.reset();
        matrix.postScale(baseScale, baseScale);
        matrix.postTranslate((w - dw * baseScale) / 2, (h - dh * baseScale) / 2);
        setImageMatrix(matrix);
    }

    /** 画像が画面からはみ出し過ぎないよう位置を補正して反映する。 */
    private void apply() {
        Drawable d = getDrawable();
        if (d == null) return;
        RectF r = new RectF(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        matrix.mapRect(r);
        float w = getWidth(), h = getHeight(), dx = 0, dy = 0;
        if (r.width() <= w) dx = (w - r.width()) / 2 - r.left;
        else if (r.left > 0) dx = -r.left;
        else if (r.right < w) dx = w - r.right;
        if (r.height() <= h) dy = (h - r.height()) / 2 - r.top;
        else if (r.top > 0) dy = -r.top;
        else if (r.bottom < h) dy = h - r.bottom;
        matrix.postTranslate(dx, dy);
        setImageMatrix(matrix);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fit();
    }

    @Override public void setImageDrawable(Drawable d) {
        super.setImageDrawable(d);
        fit();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        scaler.onTouchEvent(e);
        gestures.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return true;
    }
}
