package com.wanshang.zhixue.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Interactive 4-corner draggable crop rectangle optimized for small watch touchscreens.
 */
public class CropOverlayView extends View {

    private final Paint dimPaint = new Paint();
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF cropRect = new RectF();
    private boolean initialized = false;

    private static final int DRAG_NONE = 0;
    private static final int DRAG_TL = 1;
    private static final int DRAG_TR = 2;
    private static final int DRAG_BL = 3;
    private static final int DRAG_BR = 4;
    private static final int DRAG_MOVE = 5;

    private int activeMode = DRAG_NONE;
    private float lastX, lastY;
    private float touchRadius;
    private float minSize;

    public CropOverlayView(Context context) {
        super(context);
        init();
    }

    public CropOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        touchRadius = 28f * d;
        minSize = 60f * d;

        dimPaint.setColor(Color.parseColor("#88000000"));
        borderPaint.setColor(Color.parseColor("#29B6F6"));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2.5f * d);

        handlePaint.setColor(Color.WHITE);
        handlePaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (!initialized && w > 0 && h > 0) {
            float marginX = w * 0.08f;
            float marginY = h * 0.10f;
            cropRect.set(marginX, marginY, w - marginX, h - marginY);
            initialized = true;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!initialized) return;
        int w = getWidth();
        int h = getHeight();

        // Dim regions outside crop rectangle
        canvas.drawRect(0, 0, w, cropRect.top, dimPaint);
        canvas.drawRect(0, cropRect.bottom, w, h, dimPaint);
        canvas.drawRect(0, cropRect.top, cropRect.left, cropRect.bottom, dimPaint);
        canvas.drawRect(cropRect.right, cropRect.top, w, cropRect.bottom, dimPaint);

        // Border
        canvas.drawRect(cropRect, borderPaint);

        // Corner handles
        float r = 7f * getResources().getDisplayMetrics().density;
        canvas.drawCircle(cropRect.left, cropRect.top, r, handlePaint);
        canvas.drawCircle(cropRect.right, cropRect.top, r, handlePaint);
        canvas.drawCircle(cropRect.left, cropRect.bottom, r, handlePaint);
        canvas.drawCircle(cropRect.right, cropRect.bottom, r, handlePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!initialized) return false;
        float x = event.getX();
        float y = event.getY();

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                activeMode = detectMode(x, y);
                lastX = x;
                lastY = y;
                return activeMode != DRAG_NONE;

            case MotionEvent.ACTION_MOVE:
                float dx = x - lastX;
                float dy = y - lastY;
                applyDrag(dx, dy);
                lastX = x;
                lastY = y;
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                activeMode = DRAG_NONE;
                return true;
        }
        return super.onTouchEvent(event);
    }

    private int detectMode(float x, float y) {
        if (dist(x, y, cropRect.left, cropRect.top) <= touchRadius) return DRAG_TL;
        if (dist(x, y, cropRect.right, cropRect.top) <= touchRadius) return DRAG_TR;
        if (dist(x, y, cropRect.left, cropRect.bottom) <= touchRadius) return DRAG_BL;
        if (dist(x, y, cropRect.right, cropRect.bottom) <= touchRadius) return DRAG_BR;
        if (cropRect.contains(x, y)) return DRAG_MOVE;
        return DRAG_NONE;
    }

    private void applyDrag(float dx, float dy) {
        int w = getWidth();
        int h = getHeight();
        switch (activeMode) {
            case DRAG_TL:
                cropRect.left = clamp(cropRect.left + dx, 0, cropRect.right - minSize);
                cropRect.top = clamp(cropRect.top + dy, 0, cropRect.bottom - minSize);
                break;
            case DRAG_TR:
                cropRect.right = clamp(cropRect.right + dx, cropRect.left + minSize, w);
                cropRect.top = clamp(cropRect.top + dy, 0, cropRect.bottom - minSize);
                break;
            case DRAG_BL:
                cropRect.left = clamp(cropRect.left + dx, 0, cropRect.right - minSize);
                cropRect.bottom = clamp(cropRect.bottom + dy, cropRect.top + minSize, h);
                break;
            case DRAG_BR:
                cropRect.right = clamp(cropRect.right + dx, cropRect.left + minSize, w);
                cropRect.bottom = clamp(cropRect.bottom + dy, cropRect.top + minSize, h);
                break;
            case DRAG_MOVE:
                float cw = cropRect.width();
                float ch = cropRect.height();
                float nl = clamp(cropRect.left + dx, 0, w - cw);
                float nt = clamp(cropRect.top + dy, 0, h - ch);
                cropRect.set(nl, nt, nl + cw, nt + ch);
                break;
        }
    }

    private float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x1 - x2, y1 - y2);
    }

    private float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * Returns normalized [0..1] crop rect relative to the ImageView's displayed bitmap bounds.
     */
    public RectF getNormalizedCropRelativeTo(RectF imageBounds) {
        if (!initialized || imageBounds == null || imageBounds.width() <= 0 || imageBounds.height() <= 0) {
            return new RectF(0f, 0f, 1f, 1f);
        }
        float l = clamp((cropRect.left - imageBounds.left) / imageBounds.width(), 0f, 1f);
        float t = clamp((cropRect.top - imageBounds.top) / imageBounds.height(), 0f, 1f);
        float r = clamp((cropRect.right - imageBounds.left) / imageBounds.width(), 0f, 1f);
        float b = clamp((cropRect.bottom - imageBounds.top) / imageBounds.height(), 0f, 1f);
        if (r - l < 0.05f || b - t < 0.05f) {
            return new RectF(0f, 0f, 1f, 1f);
        }
        return new RectF(l, t, r, b);
    }
}
