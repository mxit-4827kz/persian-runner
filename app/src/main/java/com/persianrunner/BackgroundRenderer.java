package com.persianrunner;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

public final class BackgroundRenderer {

    // Achaemenid palette constants shared with Hud & GameRenderer
    public static final int COLOR_GOLD = 0xFFD4AF37;
    public static final int COLOR_GOLD_SOFT = 0x48D4AF37;
    public static final int COLOR_TURQUOISE = 0xFF2E8B8B;
    public static final int COLOR_BRICK = 0xFF8B4513;
    public static final int COLOR_BRICK_DARK = 0xFF5D2D0C;
    public static final int COLOR_LAPIS = 0xFF1B3A6B;
    public static final int COLOR_NIGHT = 0xFF0E1E3A;
    public static final int COLOR_CREAM = 0xFFF5E6C8;

    // Parallax speed ratios
    private static final float SPEED_CLOUDS = 0.06f;
    private static final float SPEED_FAR = 0.20f;
    private static final float SPEED_MID = 0.45f;
    private static final float SPEED_ROAD = 1.00f;

    private float width;
    private float height;
    private float horizonY;
    private float roadTopHalfWidth;
    private float roadBottomHalfWidth;

    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint desertPaint = new Paint();
    private final Paint farShaderPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint midShaderPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint roadShaderPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint roadDepthTintPaint = new Paint();
    private final Paint curbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint laneInlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slabLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint horizonFogPaint = new Paint();
    private final Paint vignettePaint = new Paint();
    private final Paint cloudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private BitmapShader farShader;
    private BitmapShader midShader;
    private BitmapShader roadShader;
    private boolean shadersInitialized;

    // Reusable transforms, rects, and paths (zero allocations in draw)
    private final Matrix shaderMatrix = new Matrix();
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final Path roadPath = new Path();
    private final Path leftCurbPath = new Path();
    private final Path rightCurbPath = new Path();

    // Soft drifting cloud parameters (pre-allocated arrays)
    private final float[] cloudBaseX = {0.15f, 0.58f, 0.85f};
    private final float[] cloudBaseY = {0.13f, 0.21f, 0.16f};
    private final float[] cloudWidthRatio = {0.34f, 0.42f, 0.30f};
    private final float[] cloudSpeedRatio = {1.0f, 0.65f, 1.35f};

    public BackgroundRenderer() {
        curbPaint.setStyle(Paint.Style.FILL);
        curbPaint.setColor(0xCC6B3816);

        laneInlayPaint.setStyle(Paint.Style.STROKE);
        laneInlayPaint.setColor(COLOR_GOLD_SOFT);
        laneInlayPaint.setStrokeCap(Paint.Cap.ROUND);

        slabLinePaint.setStyle(Paint.Style.STROKE);
        slabLinePaint.setColor(0x28F5E6C8);

        cloudPaint.setStyle(Paint.Style.FILL);
        cloudPaint.setColor(0x28FFF2D6);
    }

    public void onSizeChanged(int w, int h, GameAssets assets) {
        width = w;
        height = h;
        // Vanishing point at 37% height; road 45% wide at horizon -> 95% wide at bottom
        horizonY = h * 0.37f;
        roadTopHalfWidth = w * 0.225f;
        roadBottomHalfWidth = w * 0.475f;

        laneInlayPaint.setStrokeWidth(Math.max(1.5f, w * 0.0028f));
        slabLinePaint.setStrokeWidth(Math.max(1.2f, w * 0.0022f));

        float cx = width * 0.5f;
        roadPath.reset();
        roadPath.moveTo(cx - roadTopHalfWidth, horizonY);
        roadPath.lineTo(cx + roadTopHalfWidth, horizonY);
        roadPath.lineTo(cx + roadBottomHalfWidth, height);
        roadPath.lineTo(cx - roadBottomHalfWidth, height);
        roadPath.close();

        float topCurb = w * 0.018f;
        float botCurb = w * 0.036f;

        leftCurbPath.reset();
        leftCurbPath.moveTo(cx - roadTopHalfWidth - topCurb, horizonY);
        leftCurbPath.lineTo(cx - roadTopHalfWidth, horizonY);
        leftCurbPath.lineTo(cx - roadBottomHalfWidth, height);
        leftCurbPath.lineTo(cx - roadBottomHalfWidth - botCurb, height);
        leftCurbPath.close();

        rightCurbPath.reset();
        rightCurbPath.moveTo(cx + roadTopHalfWidth, horizonY);
        rightCurbPath.lineTo(cx + roadTopHalfWidth + topCurb, horizonY);
        rightCurbPath.lineTo(cx + roadBottomHalfWidth + botCurb, height);
        rightCurbPath.lineTo(cx + roadBottomHalfWidth, height);
        rightCurbPath.close();

        // Warm desert ground gradient outside the road
        desertPaint.setShader(new LinearGradient(
                0f, horizonY, 0f, height,
                new int[]{0xFF8C5A32, 0xFF6B3A19, 0xFF47240E},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));

        // Subtle atmospheric depth darkening toward the horizon on the road
        roadDepthTintPaint.setShader(new LinearGradient(
                0f, horizonY, 0f, height,
                new int[]{0x771E1815, 0x221E1815, 0x00000000},
                new float[]{0f, 0.35f, 1f},
                Shader.TileMode.CLAMP));

        // Cached horizon mist LinearGradient to seamlessly dissolve column-to-ground edge
        float fogTop = horizonY - h * 0.095f;
        float fogBot = horizonY + h * 0.095f;
        horizonFogPaint.setShader(new LinearGradient(
                0f, fogTop, 0f, fogBot,
                new int[]{0x00E2B572, 0xA8DFB270, 0x88C48F52, 0x00C48F52},
                new float[]{0f, 0.46f, 0.62f, 1f},
                Shader.TileMode.CLAMP));

        // Cached cinematic corner vignette (zero saveLayer, single drawRect)
        float radius = Math.max(w, h) * 0.78f;
        vignettePaint.setShader(new RadialGradient(
                w * 0.5f, h * 0.48f, radius,
                new int[]{0x00000000, 0x00000000, 0x52091224},
                new float[]{0f, 0.62f, 1f},
                Shader.TileMode.CLAMP));

        initShaders(assets);
    }

    private void initShaders(GameAssets assets) {
        if (assets == null) {
            return;
        }
        Bitmap far = assets.getBgFar();
        if (far != null && !far.isRecycled()) {
            farShader = new BitmapShader(far, Shader.TileMode.MIRROR, Shader.TileMode.CLAMP);
            farShaderPaint.setShader(farShader);
        }
        Bitmap mid = assets.getBgMid();
        if (mid != null && !mid.isRecycled()) {
            midShader = new BitmapShader(mid, Shader.TileMode.MIRROR, Shader.TileMode.CLAMP);
            midShaderPaint.setShader(midShader);
        }
        Bitmap near = assets.getBgNear();
        if (near != null && !near.isRecycled()) {
            roadShader = new BitmapShader(near, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
            roadShaderPaint.setShader(roadShader);
        }
        shadersInitialized = true;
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
        // 3 equal lanes inside the perspective trapezoid
        float norm = (lanePos - 1.0f) * 0.6667f;
        return cx + norm * halfW;
    }

    public float projectScale(float z) {
        float p = projectDepth(z);
        return 0.34f + 0.66f * p;
    }

    public void draw(Canvas canvas, GameAssets assets, float worldScroll) {
        if (!shadersInitialized && assets != null && assets.isLoaded()) {
            initShaders(assets);
        }

        // 1. Static full-bleed sky (zero vertical seam!)
        Bitmap sky = assets.getBgSky();
        if (sky != null && !sky.isRecycled()) {
            srcRect.set(0, 0, sky.getWidth(), sky.getHeight());
            dstRect.set(0f, 0f, width, height * 0.52f);
            canvas.drawBitmap(sky, srcRect, dstRect, bitmapPaint);
        }

        // 2. Gentle seamless drifting atmospheric clouds
        drawDriftingClouds(canvas, worldScroll);

        // 3. Distant Zagros & Persepolis silhouette (BitmapShader TileMode.MIRROR -> zero seam)
        drawMirroredHorizonLayer(canvas, assets.getBgFar(), farShader, farShaderPaint,
                worldScroll * SPEED_FAR, 0f, height * 0.56f, 235);

        // 4. Mid Persepolis bull-capital colonnade (BitmapShader TileMode.MIRROR -> zero seam)
        drawMirroredHorizonLayer(canvas, assets.getBgMid(), midShader, midShaderPaint,
                worldScroll * SPEED_MID, 0f, height * 0.58f, 250);

        // 5. Desert flanks below horizon
        canvas.drawRect(0f, horizonY, width, height, desertPaint);

        // 6. Forward-scrolling royal sandstone road inside true perspective trapezoid
        Bitmap near = assets.getBgNear();
        if (roadShader != null && near != null && !near.isRecycled()) {
            float scaleX = width / (float) near.getWidth();
            float scaleY = (height - horizonY) / (float) near.getHeight();
            float scrollPx = (worldScroll * SPEED_ROAD * (height - horizonY) * 1.15f) % (near.getHeight() * scaleY);
            shaderMatrix.reset();
            shaderMatrix.setScale(scaleX, scaleY);
            shaderMatrix.postTranslate(0f, horizonY + scrollPx);
            roadShader.setLocalMatrix(shaderMatrix);
            canvas.drawPath(roadPath, roadShaderPaint);
        }

        // Subtle atmospheric depth shading & sandstone curbs
        canvas.drawPath(roadPath, roadDepthTintPaint);
        canvas.drawPath(leftCurbPath, curbPaint);
        canvas.drawPath(rightCurbPath, curbPaint);

        // 7. Delicate perspective stone paving cross-slabs & subtle golden lane inlays
        drawPerspectiveRoadDetails(canvas, worldScroll);

        // 8. Cached horizon mist gradient dissolving the column-to-road boundary
        canvas.drawRect(0f, horizonY - height * 0.095f, width, horizonY + height * 0.095f, horizonFogPaint);
    }

    public void drawVignette(Canvas canvas) {
        canvas.drawRect(0f, 0f, width, height, vignettePaint);
    }

    private void drawDriftingClouds(Canvas canvas, float worldScroll) {
        for (int i = 0; i < cloudBaseX.length; i++) {
            float cw = width * cloudWidthRatio[i];
            float ch = cw * 0.24f;
            float span = width + cw * 1.4f;
            float cx = ((cloudBaseX[i] * span + worldScroll * width * SPEED_CLOUDS * cloudSpeedRatio[i]) % span) - cw * 0.7f;
            float cy = height * cloudBaseY[i];
            dstRect.set(cx - cw * 0.5f, cy - ch * 0.5f, cx + cw * 0.5f, cy + ch * 0.5f);
            canvas.drawOval(dstRect, cloudPaint);
            dstRect.set(cx - cw * 0.30f, cy - ch * 0.80f, cx + cw * 0.22f, cy + ch * 0.20f);
            canvas.drawOval(dstRect, cloudPaint);
        }
    }

    private void drawMirroredHorizonLayer(
            Canvas canvas,
            Bitmap bmp,
            BitmapShader shader,
            Paint paint,
            float scrollFactor,
            float topY,
            float bottomY,
            int alpha) {
        if (bmp == null || bmp.isRecycled() || shader == null || width <= 0f) {
            return;
        }
        float scaleX = width / (float) bmp.getWidth();
        float scaleY = (bottomY - topY) / (float) bmp.getHeight();
        float shiftX = -(scrollFactor * width * 0.32f);

        shaderMatrix.reset();
        shaderMatrix.setScale(scaleX, scaleY);
        shaderMatrix.postTranslate(shiftX, topY);
        shader.setLocalMatrix(shaderMatrix);

        paint.setAlpha(alpha);
        canvas.drawRect(0f, topY, width, bottomY, paint);
    }

    private void drawPerspectiveRoadDetails(Canvas canvas, float worldScroll) {
        float cx = width * 0.5f;

        // Subtle stone paving cross-slabs scrolling forward with true depth spacing
        float slabOffset = (worldScroll * 1.45f) % 1.0f;
        for (int i = 0; i < 8; i++) {
            float z = (i + slabOffset) / 8.0f;
            if (z < 0.06f || z > 1.04f) {
                continue;
            }
            float y = projectY(z);
            float halfW = projectRoadHalfWidth(z);
            canvas.drawLine(cx - halfW, y, cx + halfW, y, slabLinePaint);
        }

        // Delicate low-alpha golden lane inlays (replacing thick artificial yellow lines)
        float topDiv = roadTopHalfWidth * 0.3333f;
        float botDiv = roadBottomHalfWidth * 0.3333f;
        canvas.drawLine(cx - topDiv, horizonY, cx - botDiv, height, laneInlayPaint);
        canvas.drawLine(cx + topDiv, horizonY, cx + botDiv, height, laneInlayPaint);

        // Fine edge inlay along road curbs
        canvas.drawLine(cx - roadTopHalfWidth, horizonY, cx - roadBottomHalfWidth, height, laneInlayPaint);
        canvas.drawLine(cx + roadTopHalfWidth, horizonY, cx + roadBottomHalfWidth, height, laneInlayPaint);
    }
}
