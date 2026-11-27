package com.masroufi.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.masroufi.app.R;
import com.masroufi.app.model.CategoryStats;
import com.masroufi.app.util.Categories;
import com.masroufi.app.util.CurrencyUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom Canvas Donut/Ring Chart for the Dashboard tab!
 * Draws one colored slice for each spending category and shows the monthly total in the middle.
 */
public class SpendingRingView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slicePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint amountPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private final List<CategoryStats> categories = new ArrayList<>();
    private long totalSpentMillimes = 0L;
    private boolean hideAmounts = false;

    public SpendingRingView(Context context) {
        super(context);
        init(context);
    }

    public SpendingRingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SpendingRingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private float density = 1f;

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        float strokeWidth = 18f * density;

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidth);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.divider_hairline));

        slicePaint.setStyle(Paint.Style.STROKE);
        slicePaint.setStrokeWidth(strokeWidth);
        slicePaint.setStrokeCap(Paint.Cap.BUTT);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(12f * density);
        labelPaint.setColor(ContextCompat.getColor(context, R.color.ink_secondary));

        amountPaint.setTextAlign(Paint.Align.CENTER);
        amountPaint.setTextSize(16f * density);
        amountPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        amountPaint.setColor(ContextCompat.getColor(context, R.color.ink_primary));
    }

    public void setData(List<CategoryStats> stats, boolean hideAmounts) {
        categories.clear();
        totalSpentMillimes = 0L;
        this.hideAmounts = hideAmounts;
        if (stats != null) {
            categories.addAll(stats);
            for (CategoryStats s : stats) {
                totalSpentMillimes += s.spentMillimes;
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float pad = trackPaint.getStrokeWidth() / 2f + 8f;
        float size = Math.min(w, h) - pad * 2f;
        if (size <= 0) {
            return;
        }

        float left = (w - size) / 2f;
        float top = (h - size) / 2f;
        arcBounds.set(left, top, left + size, top + size);

        // Background track ring
        canvas.drawOval(arcBounds, trackPaint);

        if (!categories.isEmpty() && totalSpentMillimes > 0) {
            float gapDegrees = categories.size() > 1 ? 2.5f : 0f;
            float startAngle = -90f;
            for (CategoryStats item : categories) {
                float sweep = (item.spentMillimes * 360f) / totalSpentMillimes;
                float drawSweep = Math.max(2f, sweep - gapDegrees);
                slicePaint.setColor(ContextCompat.getColor(
                        getContext(), Categories.getAccentColorRes(item.category)));
                canvas.drawArc(arcBounds, startAngle, drawSweep, false, slicePaint);
                startAngle += sweep;
            }
        }

        float centerX = w / 2f;
        float centerY = h / 2f;
        canvas.drawText("This month", centerX, centerY - 10f * density, labelPaint);
        String amountText = CurrencyUtils.formatMaybeHidden(totalSpentMillimes, hideAmounts);
        canvas.drawText(amountText, centerX, centerY + 14f * density, amountPaint);
    }
}
