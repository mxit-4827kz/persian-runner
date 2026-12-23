package com.persianrunner;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;

public final class BackgroundRenderer {

    // Achaemenid palette constants shared with Hud & GameRenderer
    public static final int COLOR_GOLD = 0xFFD4AF37;
    public static final int COLOR_GOLD_DIM = 0x99D4AF37;
    public static final int COLOR_TURQUOISE = 0xFF2E8B8B;
    public static final int COLOR_BRICK = 0xFF8B4513;
    public static final int COLOR_BRICK_DARK = 0xFF5D2D0C;
    public static final int COLOR_LAPIS = 0xFF1B3A6B;
    public static final int COLOR_NIGHT = 0xFF0E1E3A;
    public static final int COLOR_CREAM = 0xFFF5E6C8;

    // 5-layer parallax speed ratios
    private static final float SPEED_SKY = 0.10f;
    private static final float SPEED_FAR = 0.25f;
    private static final float SPEED_MID = 0.50f;
    private static final float SPEED_NEAR = 1.00f;
    private static final float SPEED_FG = 1.30f;

    private float width;
    private float height;
    private float horizonY;
    private float roadTopHalfWidth;
    private float roadBottomHalfWidth;

    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint trackShadePaint = new Paint();
    private final Paint laneLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crossSlabPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Reusable Rects & Paths (zero allocations in draw)
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final Path roadPath = new Path();

    public BackgroundRenderer() {
        trackShadePaint.setStyle(Paint.Style.FILL);
        trackShadePaint.setColor(0x4A181210);

        laneLinePaint.setStyle(Paint.Style.STROKE);
        laneLinePaint.setColor(COLOR_GOLD_DIM);
        laneLinePaint.setStrokeCap(Paint.Cap.ROUND);

        crossSlabPaint.setStyle(Paint.Style.STROKE);
        crossSlabPaint.setColor(0x44D4AF37);
    }

    public void onSizeChanged(int w, int h) {
        width = w;
        height = h;
        horizonY = h * 0.44f;
        roadTopHalfWidth = w * 0.16f;
        roadBottomHalfWidth = w * 0.46f;

        laneLinePaint.setStrokeWidth(Math.max(2f, w * 0.0055f));
        crossSlabPaint.setStrokeWidth(Math.max(1.5f, w * 0.003f));

        float cx = width * 0.5f;
        roadPath.reset();
        roadPath.moveTo(cx - roadTopHalfWidth, horizonY);
        roadPath.lineTo(cx + roadTopHalfWidth, horizonY);
        roadPath.lineTo(cx + roadBottomHalfWidth, height);
        roadPath.lineTo(cx - roadBottomHalfWidth, height);
        roadPath.close();
    }

    public float getHorizonY() {
        return horizonY;
    }

    public float projectDepth(float z) {
        float clamped = z < 0f ? 0f : (z > 1.25f ? 1.25f : z);
        return clamped * clamped;
    }

    public float projectY(float z) {
        float p = projectDepth(z);
        return horizonY + p * (height - horizonY);
    }

    public float projectRoadHalfWidth(float z) {
        float p = projectDepth(z);
        return roadTopHalfWidth + p * (roadBottomHalfWidth - roadTopHalfWidth);
    }

    public float projectLaneX(float lanePos, float z) {
        float cx = width * 0.5f;
        float halfW = projectRoadHalfWidth(z);
        float norm = (lanePos - 1.0f) * 0.6667f;
        return cx + norm * halfW;
    }

    public float projectScale(float z) {
        float p = projectDepth(z);
        return 0.24f + 0.76f * p;
    }

    public void draw(Canvas canvas, GameAssets assets, float worldScroll) {
        // Layer 1: Sky (very slow wrap parallax 0.10)
        drawWrappedLayer(canvas, assets.getBgSky(), worldScroll * SPEED_SKY, 0f, height, 255);

        // Layer 2: Distant Zagros & Persepolis silhouette (0.25)
        drawWrappedLayer(canvas, assets.getBgFar(), worldScroll * SPEED_FAR, 0f, height, 245);

        // Layer 3: Mid Persepolis bull-capital colonnade (0.50)
        drawWrappedLayer(canvas, assets.getBgMid(), worldScroll * SPEED_MID, 0f, height, 255);

        // Layer 4: Near carved stone road ground (1.00)
        drawWrappedLayer(canvas, assets.getBgNear(), worldScroll * SPEED_NEAR, 0f, height, 255);

        // Subtle perspective lane overlay so 3-lane navigation is unmistakably clear
        drawLaneGuides(canvas, worldScroll);
    }

    public void drawForeground(Canvas canvas, GameAssets assets, float worldScroll) {
        // Layer 5: Foreground drifting cypress/ornamental accents (1.30)
        Bitmap fg = assets.getBgFg();
        if (fg != null && !fg.isRecycled()) {
            drawWrappedLayerVertical(canvas, fg, worldScroll * SPEED_FG, 190);
        }
    }

    private void drawLaneGuides(Canvas canvas, float worldScroll) {
        canvas.drawPath(roadPath, trackShadePaint);

        float cx = width * 0.5f;
        float slabOffset = (worldScroll * 1.45f) % 1.0f;
        for (int i = 0; i < 8; i++) {
            float z = (i + slabOffset) / 8.0f;
            if (z < 0.05f || z > 1.05f) {
                continue;
            }
            float y = projectY(z);
            float halfW = projectRoadHalfWidth(z);
            canvas.drawLine(cx - halfW, y, cx + halfW, y, crossSlabPaint);
        }

        // Outer gold borders
        laneLinePaint.setColor(COLOR_GOLD);
        canvas.drawLine(cx - roadTopHalfWidth, horizonY, cx - roadBottomHalfWidth, height, laneLinePaint);
        canvas.drawLine(cx + roadTopHalfWidth, horizonY, cx + roadBottomHalfWidth, height, laneLinePaint);

        // Inner lane dividers
        laneLinePaint.setColor(COLOR_GOLD_DIM);
        float topDiv = roadTopHalfWidth * 0.3333f;
        float botDiv = roadBottomHalfWidth * 0.3333f;
        canvas.drawLine(cx - topDiv, horizonY, cx - botDiv, height, laneLinePaint);
        canvas.drawLine(cx + topDiv, horizonY, cx + botDiv, height, laneLinePaint);
    }

    private void drawWrappedLayer(
            Canvas canvas, Bitmap bmp, float scrollFactor, float topY, float bottomY, int alpha) {
        if (bmp == null || bmp.isRecycled() || width <= 0f) {
            return;
        }
        bitmapPaint.setAlpha(alpha);
        srcRect.set(0, 0, bmp.getWidth(), bmp.getHeight());

        float rawOffset = (scrollFactor * width * 0.38f) % width;
        if (rawOffset < 0f) {
            rawOffset += width;
        }

        // Draw wrapped seamlessly twice (no gap, zero allocations)
        dstRect.set(-rawOffset, topY, width - rawOffset, bottomY);
        canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint);

        dstRect.set(width - rawOffset, topY, width * 2f - rawOffset, bottomY);
        canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint);
        bitmapPaint.setAlpha(255);
    }

    private void drawWrappedLayerVertical(
            Canvas canvas, Bitmap bmp, float scrollFactor, int alpha) {
        if (bmp == null || bmp.isRecycled() || height <= 0f) {
            return;
        }
        bitmapPaint.setAlpha(alpha);
        srcRect.set(0, 0, bmp.getWidth(), bmp.getHeight());

        float rawOffset = (scrollFactor * height * 0.42f) % height;
        if (rawOffset < 0f) {
            rawOffset += height;
        }

        // Seamless vertical drift down screen for foreground depth
        dstRect.set(0f, rawOffset, width, rawOffset + height);
        canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint);

        dstRect.set(0f, rawOffset - height, width, rawOffset);
        canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint);
        bitmapPaint.setAlpha(255);
    }
}
