package ru.annalab.server.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewParent;
import android.widget.ImageView;

/** A small ImageView with pinch-to-zoom, pan and double-tap zoom. */
public final class ZoomableImageView extends ImageView {
    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;
    private float baseScale = 1f;
    private float minScale = 1f;
    private final float maxScale = 6f;

    public ZoomableImageView(Context context) {
        super(context);
        setScaleType(ScaleType.MATRIX);
        setBackgroundColor(Color.BLACK);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        scaleAround(detector.getScaleFactor(),
                                detector.getFocusX(), detector.getFocusY());
                        return true;
                    }
                });
        gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onScroll(MotionEvent e1, MotionEvent e2,
                                            float distanceX, float distanceY) {
                        if (scaleDetector.isInProgress()) return true;
                        matrix.postTranslate(-distanceX, -distanceY);
                        clamp();
                        setImageMatrix(matrix);
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        float current = currentScale();
                        if (current > baseScale * 1.15f) {
                            fit();
                        } else {
                            scaleAround((baseScale * 2.5f) / current, e.getX(), e.getY());
                        }
                        return true;
                    }
                });
    }

    @Override
    public void setImageDrawable(Drawable drawable) {
        super.setImageDrawable(drawable);
        post(this::fit);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (drawableReady()) fit();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        ViewParent parent = getParent();
        if (parent != null) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                parent.requestDisallowInterceptTouchEvent(true);
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                parent.requestDisallowInterceptTouchEvent(false);
            }
        }
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        return true;
    }

    private boolean drawableReady() {
        Drawable d = getDrawable();
        return d != null && d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0
                && getWidth() > 0 && getHeight() > 0;
    }

    public void fit() {
        if (!drawableReady()) return;
        Drawable d = getDrawable();
        float width = d.getIntrinsicWidth();
        float height = d.getIntrinsicHeight();
        float scale = Math.min(getWidth() / width, getHeight() / height);
        baseScale = scale;
        minScale = scale;
        matrix.reset();
        matrix.postScale(scale, scale);
        matrix.postTranslate((getWidth() - width * scale) / 2f,
                (getHeight() - height * scale) / 2f);
        setImageMatrix(matrix);
    }

    private float currentScale() {
        matrix.getValues(values);
        return values[Matrix.MSCALE_X];
    }

    private void scaleAround(float factor, float focusX, float focusY) {
        float current = currentScale();
        float next = current * factor;
        if (next < minScale) factor = minScale / current;
        if (next > maxScale) factor = maxScale / current;
        matrix.postScale(factor, factor, focusX, focusY);
        clamp();
        setImageMatrix(matrix);
    }

    private void clamp() {
        Drawable d = getDrawable();
        if (d == null || getWidth() == 0 || getHeight() == 0) return;
        matrix.getValues(values);
        float scale = values[Matrix.MSCALE_X];
        float scaledWidth = d.getIntrinsicWidth() * scale;
        float scaledHeight = d.getIntrinsicHeight() * scale;
        float x = values[Matrix.MTRANS_X];
        float y = values[Matrix.MTRANS_Y];
        float dx;
        float dy;
        if (scaledWidth <= getWidth()) {
            dx = (getWidth() - scaledWidth) / 2f - x;
        } else {
            dx = Math.min(0f, Math.max(getWidth() - scaledWidth, x)) - x;
        }
        if (scaledHeight <= getHeight()) {
            dy = (getHeight() - scaledHeight) / 2f - y;
        } else {
            dy = Math.min(0f, Math.max(getHeight() - scaledHeight, y)) - y;
        }
        matrix.postTranslate(dx, dy);
    }
}
