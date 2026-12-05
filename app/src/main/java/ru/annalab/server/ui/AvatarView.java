package ru.annalab.server.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import ru.annalab.server.R;

/** Squircle crop of the supplied artwork. Used as the app's face everywhere. */
public final class AvatarView extends View {
    private static Bitmap source;
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint groundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Rect src = new Rect();
    private final RectF dst = new RectF();

    public AvatarView(Context context, int ringColor, int groundColor) {
        super(context);
        if (source == null) {
            source = BitmapFactory.decodeResource(context.getResources(), R.drawable.avatar);
        }
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Ui.dp(context, 1.5f));
        borderPaint.setColor(ringColor);
        groundPaint.setStyle(Paint.Style.FILL);
        groundPaint.setColor(groundColor);
    }

    public void setRingColor(int color) {
        borderPaint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = (size - borderPaint.getStrokeWidth()) / 2f;
        float corner = size * 0.3f;
        RectF box = new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
        canvas.drawRoundRect(box, corner, corner, groundPaint);
        if (source != null && radius > 0) {
            clip.reset();
            clip.addRoundRect(box, corner, corner, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            float side = Math.min(source.getWidth(), source.getHeight());
            int left = (source.getWidth() - (int) side) / 2;
            int top = (source.getHeight() - (int) side) / 2;
            src.set(left, top, left + (int) side, top + (int) side);
            dst.set(box);
            canvas.drawBitmap(source, src, dst, bitmapPaint);
            canvas.restore();
        }
        canvas.drawRoundRect(box, corner, corner, borderPaint);
    }
}
