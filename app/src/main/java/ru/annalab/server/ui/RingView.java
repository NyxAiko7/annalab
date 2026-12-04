package ru.annalab.server.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** The CPU ring. One value, one colour, a round cap. */
public final class RingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float progress;
    private float shown;
    private ValueAnimator animator;

    public RingView(Context context, int color, int trackColor) {
        super(context);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeCap(Paint.Cap.ROUND);
        track.setStrokeWidth(Ui.dp(context, 9));
        track.setColor(trackColor);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setStrokeWidth(Ui.dp(context, 9));
        arc.setColor(color);
    }

    public void setColors(int color, int trackColor) {
        arc.setColor(color);
        track.setColor(trackColor);
        invalidate();
    }

    public void setProgress(float value, boolean animate) {
        float target = Math.max(0f, Math.min(1f, value));
        if (animator != null) animator.cancel();
        if (!animate || (android.os.Build.VERSION.SDK_INT >= 26
                && !ValueAnimator.areAnimatorsEnabled())) {
            progress = target;
            shown = target;
            invalidate();
            return;
        }
        progress = target;
        animator = ValueAnimator.ofFloat(shown, target);
        animator.setDuration(760);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = arc.getStrokeWidth() / 2f + Ui.dp(getContext(), 1);
        float size = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = size / 2f - pad;
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
        canvas.drawCircle(cx, cy, radius, track);
        if (shown > 0.001f) {
            canvas.drawArc(oval, -90f, 360f * shown, false, arc);
        }
    }
}
