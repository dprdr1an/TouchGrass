package com.touchgrass.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.touchgrass.app.R;

/**
 * Weekly goal ring. Purely visual: the screen sets a text contentDescription and shows the
 * numbers as real TextViews, so nothing depends on reading the drawing.
 */
public class ProgressRingView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private int percent;

    public ProgressRingView(Context context) {
        this(context, null);
    }

    public ProgressRingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float stroke = 12 * getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(stroke);
        track.setColor(context.getColor(R.color.green_track));
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(stroke);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(context.getColor(R.color.green));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** 0-100+; the ring is full at 100. */
    public void setPercent(int percent) {
        this.percent = Math.max(0, percent);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float inset = track.getStrokeWidth() / 2f;
        float size = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom());
        float left = getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - size) / 2f;
        float top = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - size) / 2f;
        bounds.set(left + inset, top + inset, left + size - inset, top + size - inset);
        canvas.drawArc(bounds, 0, 360, false, track);
        float sweep = Math.min(100, percent) * 3.6f;
        if (sweep > 0) canvas.drawArc(bounds, -90, sweep, false, arc);
    }
}
