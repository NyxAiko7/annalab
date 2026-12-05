package ru.annalab.server.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** A rounded progress rail; the caller sets the height. */
public final class StatBar extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float shown;
    private ValueAnimator animator;

    public StatBar(Context context, int color, int trackColor) {
        super(context);
        track.setColor(trackColor);
        fill.setColor(color);
    }

    public void setColors(int color, int trackColor) {
        fill.setColor(color);
        track.setColor(trackColor);
        invalidate();
    }

    public void setProgress(float value, boolean animate) {
        float target = Math.max(0f, Math.min(1f, value));
        if (animator != null) animator.cancel();
        if (!animate || (android.os.Build.VERSION.SDK_INT >= 26
                && !ValueAnimator.areAnimatorsEnabled())) {
            shown = target;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(shown, target);
        animator.setDuration(620);
        animator.setInterpolator(new DecelerateInterpolator(1.4f));
        animator.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float h = getHeight();
        float radius = h / 2f;
        rect.set(0, 0, getWidth(), h);
        canvas.drawRoundRect(rect, radius, radius, track);
        if (shown > 0.001f) {
            rect.set(0, 0, Math.max(h, getWidth() * shown), h);
            canvas.drawRoundRect(rect, radius, radius, fill);
        }
    }
}
