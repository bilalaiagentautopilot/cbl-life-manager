package com.cbl.lifemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;

/**
 * The donut on the Home hero. Drawn instead of an ImageView because the arc has to
 * follow whatever fraction of today the user has actually finished.
 */
public class ProgressRing extends View {
    private static final float STROKE_DP = 7f;

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint caption = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    private String centreText = "";
    private String labelText = "";
    private float sweep;

    public ProgressRing(Context context, AttributeSet attrs) {
        super(context, attrs);
        float density = context.getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(STROKE_DP * density);
        track.setColor(context.getColor(R.color.hero_track));
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(STROKE_DP * density);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(context.getColor(R.color.accent2));
        number.setColor(context.getColor(R.color.white));
        number.setTextAlign(Paint.Align.CENTER);
        number.setFakeBoldText(true);
        number.setTextSize(15f * density);
        caption.setColor(context.getColor(R.color.hero_text_dim));
        caption.setTextAlign(Paint.Align.CENTER);
        caption.setTextSize(8.5f * density);
    }

    /** A fraction of zero still gets a ring, only the arc and the number stay empty. */
    public void setProgress(float fraction, String centre, String label) {
        sweep = Math.max(0f, Math.min(1f, fraction)) * 360f;
        centreText = centre == null ? "" : centre;
        labelText = label == null ? "" : label;
        setContentDescription(TextUtils.isEmpty(labelText) ? centreText
                : centreText + " " + labelText);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float half = STROKE_DP * getResources().getDisplayMetrics().density / 2f;
        float width = getWidth();
        float height = getHeight();
        box.set(half, half, width - half, height - half);
        canvas.drawArc(box, 0f, 360f, false, track);
        if (sweep > 1f) {
            canvas.drawArc(box, -90f, sweep, false, arc);
        }

        float centreX = width / 2f;
        float centreY = height / 2f;
        Paint.FontMetrics numberMetrics = number.getFontMetrics();
        Paint.FontMetrics captionMetrics = caption.getFontMetrics();
        float gap = 1f * getResources().getDisplayMetrics().density;
        float block = numberMetrics.bottom - numberMetrics.top
                + captionMetrics.bottom - captionMetrics.top + gap;
        float baseline = centreY - block / 2f - numberMetrics.top;
        canvas.drawText(centreText, centreX, baseline, number);
        canvas.drawText(labelText, centreX,
                baseline + numberMetrics.bottom - captionMetrics.top + gap, caption);
    }
}
