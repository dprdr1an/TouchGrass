package com.touchgrass.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.core.content.res.ResourcesCompat;

import com.touchgrass.app.R;

/**
 * Seven bars (Mon–Sun) of self-reported outdoor minutes. The screen sets the contentDescription to
 * a full text summary and also shows that summary on screen, so the chart is never the only way to
 * read the data.
 */
public class WeeklyBarChartView extends View {

    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barToday = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barEmpty = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelToday = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int[] values = new int[0];
    private String[] labels = new String[0];
    private int highlight = -1;

    public WeeklyBarChartView(Context context) {
        this(context, null);
    }

    public WeeklyBarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        bar.setColor(context.getColor(R.color.green_mid));
        barToday.setColor(context.getColor(R.color.green));
        barEmpty.setColor(context.getColor(R.color.green_track));
        label.setColor(context.getColor(R.color.text_secondary));
        label.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
        label.setTextAlign(Paint.Align.CENTER);
        labelToday.set(label);
        labelToday.setColor(context.getColor(R.color.text_primary));
        if (!isInEditMode()) {
            label.setTypeface(ResourcesCompat.getFont(context, R.font.dmsans_regular));
            labelToday.setTypeface(ResourcesCompat.getFont(context, R.font.dmsans_bold));
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /**
     * @param minutes   one value per day
     * @param dayLabels same length as minutes
     * @param today     index to emphasise, or -1
     */
    public void setData(int[] minutes, String[] dayLabels, int today) {
        values = minutes.clone();
        labels = dayLabels.clone();
        highlight = today;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = values.length;
        if (n == 0) return;
        float density = getResources().getDisplayMetrics().density;
        float labelHeight = label.getTextSize() + 8 * density;
        float left = getPaddingLeft();
        float top = getPaddingTop();
        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        float chartBottom = getHeight() - getPaddingBottom() - labelHeight;
        float chartHeight = Math.max(1, chartBottom - top);
        int max = 0;
        for (int v : values) max = Math.max(max, v);
        float slot = width / n;
        float barWidth = Math.min(slot * 0.55f, 28 * density);
        float radius = barWidth / 2f;
        float minBar = 4 * density;

        for (int i = 0; i < n; i++) {
            float cx = left + slot * i + slot / 2f;
            float h = max == 0 ? 0 : chartHeight * values[i] / (float) max;
            rect.set(cx - barWidth / 2f, top, cx + barWidth / 2f, chartBottom);
            canvas.drawRoundRect(rect, radius, radius, barEmpty);
            if (values[i] > 0) {
                rect.top = chartBottom - Math.max(minBar, h);
                canvas.drawRoundRect(rect, radius, radius, i == highlight ? barToday : bar);
            }
            if (i < labels.length) {
                canvas.drawText(labels[i], cx, getHeight() - getPaddingBottom() - 2 * density,
                        i == highlight ? labelToday : label);
            }
        }
    }
}
