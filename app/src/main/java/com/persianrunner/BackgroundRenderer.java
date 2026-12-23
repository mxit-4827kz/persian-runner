package com.persianrunner;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

public final class BackgroundRenderer {

    // Achaemenid palette
    public static final int COLOR_GOLD = 0xFFD4AF37;
    public static final int COLOR_GOLD_DIM = 0x99D4AF37;
    public static final int COLOR_TURQUOISE = 0xFF2E8B8B;
    public static final int COLOR_BRICK = 0xFF8B4513;
    public static final int COLOR_BRICK_DARK = 0xFF5D2D0C;
    public static final int COLOR_LAPIS = 0xFF1B3A6B;
    public static final int COLOR_NIGHT = 0xFF0E1E3A;
    public static final int COLOR_CREAM = 0xFFF5E6C8;
    public static final int COLOR_SAND = 0xFFC9A46A;
    public static final int COLOR_ROAD_TOP = 0xFF2D2522;
    public static final int COLOR_ROAD_BOTTOM = 0xFF473931;

    private float width;
    private float height;
    private float horizonY;
    private float roadTopHalfWidth;
    private float roadBottomHalfWidth;

    private final Paint skyPaint = new Paint();
    private final Paint desertPaint = new Paint();
    private final Paint roadPaint = new Paint();
    private final Paint brickPaint = new Paint();
    private final Paint goldStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goldFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint turquoisePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint silhouettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint columnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tileLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path roadPath = new Path();
    private final Path leftShoulderPath = new Path();
    private final Path rightShoulderPath = new Path();
    private final Path faravaharPath = new Path();
    private final Path rosettePath = new Path();
    private final Path treeOfLifePath = new Path();
    private final Path distantPalacePath = new Path();
    private final RectF tempRect = new RectF();

    public BackgroundRenderer() {
        goldStrokePaint.setStyle(Paint.Style.STROKE);
        goldStrokePaint.setColor(COLOR_GOLD);
        goldStrokePaint.setStrokeCap(Paint.Cap.ROUND);

        goldFillPaint.setStyle(Paint.Style.FILL);
        goldFillPaint.setColor(COLOR_GOLD);

        turquoisePaint.setStyle(Paint.Style.FILL);
        turquoisePaint.setColor(COLOR_TURQUOISE);

        brickPaint.setStyle(Paint.Style.FILL);
        brickPaint.setColor(COLOR_BRICK);

        silhouettePaint.setStyle(Paint.Style.FILL);
        silhouettePaint.setColor(0xFF162B4D);

        columnPaint.setStyle(Paint.Style.FILL);
        columnPaint.setColor(0xFFD8C29D);

        tileLinePaint.setStyle(Paint.Style.STROKE);
        tileLinePaint.setColor(0x55D4AF37);
    }

    public void onSizeChanged(int w, int h) {
        width = w;
        height = h;
        horizonY = h * 0.30f;
        roadTopHalfWidth = w * 0.14f;
        roadBottomHalfWidth = w * 0.46f;

        // Multi-layer Achaemenid sky gradient
        skyPaint.setShader(new LinearGradient(
                0f, 0f, 0f, horizonY,
                new int[]{COLOR_NIGHT, COLOR_LAPIS, COLOR_TURQUOISE, COLOR_SAND},
                new float[]{0f, 0.42f, 0.78f, 1f},
                Shader.TileMode.CLAMP));

        // Warm sandstone desert floor gradient
        desertPaint.setShader(new LinearGradient(
                0f, horizonY, 0f, h,
                new int[]{COLOR_BRICK_DARK, COLOR_BRICK, 0xFF6B3410},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));

        // Royal stone road gradient
        roadPaint.setShader(new LinearGradient(
                0f, horizonY, 0f, h,
                COLOR_ROAD_TOP, COLOR_ROAD_BOTTOM,
                Shader.TileMode.CLAMP));

        goldStrokePaint.setStrokeWidth(Math.max(2f, w * 0.005f));
        tileLinePaint.setStrokeWidth(Math.max(1.5f, w * 0.003f));

        buildRoadGeometry();
        buildDistantPalace();
        buildFaravaharPath();
        buildRosettePath(Math.min(w, h) * 0.032f);
        buildTreeOfLifePath(Math.min(w, h) * 0.055f);
    }

    private void buildRoadGeometry() {
        float cx = width * 0.5f;
        roadPath.reset();
        roadPath.moveTo(cx - roadTopHalfWidth, horizonY);
        roadPath.lineTo(cx + roadTopHalfWidth, horizonY);
        roadPath.lineTo(cx + roadBottomHalfWidth, height);
        roadPath.lineTo(cx - roadBottomHalfWidth, height);
        roadPath.close();

        float topCurb = roadTopHalfWidth * 0.14f;
        float botCurb = roadBottomHalfWidth * 0.10f;

        leftShoulderPath.reset();
        leftShoulderPath.moveTo(cx - roadTopHalfWidth - topCurb, horizonY);
        leftShoulderPath.lineTo(cx - roadTopHalfWidth, horizonY);
        leftShoulderPath.lineTo(cx - roadBottomHalfWidth, height);
        leftShoulderPath.lineTo(cx - roadBottomHalfWidth - botCurb, height);
        leftShoulderPath.close();

        rightShoulderPath.reset();
        rightShoulderPath.moveTo(cx + roadTopHalfWidth, horizonY);
        rightShoulderPath.lineTo(cx + roadTopHalfWidth + topCurb, horizonY);
        rightShoulderPath.lineTo(cx + roadBottomHalfWidth + botCurb, height);
        rightShoulderPath.lineTo(cx + roadBottomHalfWidth, height);
        rightShoulderPath.close();
    }

    private void buildDistantPalace() {
        distantPalacePath.reset();
        float base = horizonY + 2f;
        float hStep = horizonY * 0.18f;
        distantPalacePath.moveTo(0f, base);
        distantPalacePath.lineTo(0f, base - hStep * 0.55f);
        // Apadana stepped terrace and distant Persepolis colonnade
        int cols = 10;
        float stepW = width / (float) cols;
        for (int i = 0; i < cols; i++) {
            float x0 = i * stepW;
            float colW = stepW * 0.28f;
            float colH = (i % 3 == 1) ? hStep * 1.45f : hStep * 1.05f;
            distantPalacePath.lineTo(x0 + stepW * 0.2f, base - hStep * 0.55f);
            distantPalacePath.lineTo(x0 + stepW * 0.2f, base - colH);
            distantPalacePath.lineTo(x0 + stepW * 0.2f + colW, base - colH);
            distantPalacePath.lineTo(x0 + stepW * 0.2f + colW, base - hStep * 0.55f);
        }
        distantPalacePath.lineTo(width, base - hStep * 0.55f);
        distantPalacePath.lineTo(width, base);
        distantPalacePath.close();
    }

    private void buildFaravaharPath() {
        faravaharPath.reset();
        float cx = width * 0.5f;
        float cy = horizonY * 0.44f;
        float span = width * 0.20f;
        float wingH = horizonY * 0.095f;

        // Left wing (3 layered feather tiers simplified into crisp polygon)
        faravaharPath.moveTo(cx - span * 0.14f, cy - wingH * 0.5f);
        faravaharPath.lineTo(cx - span, cy - wingH * 0.65f);
        faravaharPath.lineTo(cx - span * 0.86f, cy + wingH * 0.15f);
        faravaharPath.lineTo(cx - span * 0.18f, cy + wingH * 0.45f);
        faravaharPath.close();

        // Right wing
        faravaharPath.moveTo(cx + span * 0.14f, cy - wingH * 0.5f);
        faravaharPath.lineTo(cx + span, cy - wingH * 0.65f);
        faravaharPath.lineTo(cx + span * 0.86f, cy + wingH * 0.15f);
        faravaharPath.lineTo(cx + span * 0.18f, cy + wingH * 0.45f);
        faravaharPath.close();

        // Tail fan
        faravaharPath.moveTo(cx - span * 0.12f, cy + wingH * 0.45f);
        faravaharPath.lineTo(cx + span * 0.12f, cy + wingH * 0.45f);
        faravaharPath.lineTo(cx + span * 0.22f, cy + wingH * 1.45f);
        faravaharPath.lineTo(cx - span * 0.22f, cy + wingH * 1.45f);
        faravaharPath.close();

        // Central ring
        faravaharPath.addCircle(cx, cy, wingH * 0.62f, Path.Direction.CW);
    }

    private void buildRosettePath(float radius) {
        rosettePath.reset();
        // 12-petal Persepolis lotus rosette centered at (0, 0)
        int petals = 12;
        float innerR = radius * 0.36f;
        for (int i = 0; i < petals; i++) {
            double a0 = (i * 2.0 * Math.PI) / petals;
            double aMid = ((i + 0.5) * 2.0 * Math.PI) / petals;
            double a1 = ((i + 1.0) * 2.0 * Math.PI) / petals;
            float x0 = (float) (Math.cos(a0) * innerR);
            float y0 = (float) (Math.sin(a0) * innerR);
            float xm = (float) (Math.cos(aMid) * radius);
            float ym = (float) (Math.sin(aMid) * radius);
            float x1 = (float) (Math.cos(a1) * innerR);
            float y1 = (float) (Math.sin(a1) * innerR);
            if (i == 0) {
                rosettePath.moveTo(x0, y0);
            }
            rosettePath.quadTo(xm, ym, x1, y1);
        }
        rosettePath.close();
    }

    private void buildTreeOfLifePath(float size) {
        treeOfLifePath.reset();
        // Stylized Achaemenid Tree of Life centered at base (0, 0) going upward
        float trunkW = size * 0.14f;
        treeOfLifePath.addRect(-trunkW, -size, trunkW, 0f, Path.Direction.CW);
        // Three pairs of symmetrical curved branches
        for (int i = 0; i < 3; i++) {
            float y = -size * (0.30f + i * 0.26f);
            float bw = size * (0.55f - i * 0.10f);
            treeOfLifePath.moveTo(0f, y);
            treeOfLifePath.lineTo(-bw, y - size * 0.14f);
            treeOfLifePath.lineTo(-bw * 0.72f, y - size * 0.02f);
            treeOfLifePath.close();

            treeOfLifePath.moveTo(0f, y);
            treeOfLifePath.lineTo(bw, y - size * 0.14f);
            treeOfLifePath.lineTo(bw * 0.72f, y - size * 0.02f);
            treeOfLifePath.close();
        }
        // Crown lotus bud
        treeOfLifePath.addCircle(0f, -size * 1.06f, size * 0.16f, Path.Direction.CW);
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
        // lanePos: 0 -> left (-2/3), 1 -> center (0), 2 -> right (+2/3)
        float norm = (lanePos - 1.0f) * 0.6667f;
        return cx + norm * halfW;
    }

    public float projectScale(float z) {
        float p = projectDepth(z);
        return 0.22f + 0.78f * p;
    }

    public void draw(Canvas canvas, float worldScroll) {
        // 1. Sky & Desert backdrop
        canvas.drawRect(0f, 0f, width, horizonY, skyPaint);
        canvas.drawRect(0f, horizonY, width, height, desertPaint);

        // 2. Distant Persepolis palace silhouette with slow parallax drift
        float parallaxShift = (worldScroll * 14f) % (width * 0.20f);
        canvas.save();
        canvas.translate(-parallaxShift * 0.25f, 0f);
        canvas.drawPath(distantPalacePath, silhouettePaint);
        canvas.restore();

        // 3. Faravahar golden emblem in sky
        goldFillPaint.setColor(0x55D4AF37);
        canvas.drawPath(faravaharPath, goldFillPaint);
        goldStrokePaint.setColor(0x99D4AF37);
        canvas.drawPath(faravaharPath, goldStrokePaint);

        // 4. Stylized Tree of Life reliefs flanking the horizon
        turquoisePaint.setColor(0xAA2E8B8B);
        canvas.save();
        canvas.translate(width * 0.12f, horizonY + 2f);
        canvas.drawPath(treeOfLifePath, turquoisePaint);
        canvas.restore();

        canvas.save();
        canvas.translate(width * 0.88f, horizonY + 2f);
        canvas.drawPath(treeOfLifePath, turquoisePaint);
        canvas.restore();

        // 5. Royal stone road and brick shoulders
        canvas.drawPath(roadPath, roadPaint);
        brickPaint.setColor(COLOR_BRICK);
        canvas.drawPath(leftShoulderPath, brickPaint);
        canvas.drawPath(rightShoulderPath, brickPaint);

        // 6. Scrolling stone-slab crossbars on the track
        float slabOffset = (worldScroll * 1.4f) % 1.0f;
        for (int i = 0; i < 8; i++) {
            float z = (i + slabOffset) / 8.0f;
            if (z < 0.05f || z > 1.05f) {
                continue;
            }
            float y = projectY(z);
            float halfW = projectRoadHalfWidth(z);
            float cx = width * 0.5f;
            canvas.drawLine(cx - halfW, y, cx + halfW, y, tileLinePaint);
        }

        // 7. Three-lane golden dividers & road edge trim
        float cx = width * 0.5f;
        goldStrokePaint.setColor(COLOR_GOLD);
        canvas.drawLine(cx - roadTopHalfWidth, horizonY, cx - roadBottomHalfWidth, height, goldStrokePaint);
        canvas.drawLine(cx + roadTopHalfWidth, horizonY, cx + roadBottomHalfWidth, height, goldStrokePaint);

        goldStrokePaint.setColor(COLOR_GOLD_DIM);
        float topDiv = roadTopHalfWidth * 0.3333f;
        float botDiv = roadBottomHalfWidth * 0.3333f;
        canvas.drawLine(cx - topDiv, horizonY, cx - botDiv, height, goldStrokePaint);
        canvas.drawLine(cx + topDiv, horizonY, cx + botDiv, height, goldStrokePaint);

        // 8. Roadside Persepolis columns & 12-petal lotus medallions scrolling in parallax
        float colOffset = (worldScroll * 0.85f) % 1.0f;
        for (int i = 0; i < 5; i++) {
            float z = (i + colOffset) / 5.0f;
            if (z < 0.08f || z > 1.08f) {
                continue;
            }
            drawRoadsideColumn(canvas, z, -1);
            drawRoadsideColumn(canvas, z, 1);
        }

        // 9. Twin 12-petal Persepolis lotus rosettes framing upper horizon corners
        goldFillPaint.setColor(0x66D4AF37);
        canvas.save();
        canvas.translate(width * 0.12f, horizonY * 0.36f);
        canvas.drawPath(rosettePath, goldFillPaint);
        canvas.restore();

        canvas.save();
        canvas.translate(width * 0.88f, horizonY * 0.36f);
        canvas.drawPath(rosettePath, goldFillPaint);
        canvas.restore();
    }

    private void drawRoadsideColumn(Canvas canvas, float z, int side) {
        float cx = width * 0.5f;
        float y = projectY(z);
        float halfW = projectRoadHalfWidth(z);
        float scale = projectScale(z);

        float colW = width * 0.055f * scale;
        float colH = height * 0.22f * scale;
        float x = cx + side * (halfW + colW * 1.15f);

        // Pedestal base
        brickPaint.setColor(COLOR_BRICK_DARK);
        tempRect.set(x - colW * 0.72f, y - colH * 0.14f, x + colW * 0.72f, y);
        canvas.drawRect(tempRect, brickPaint);

        // Fluted sandstone shaft
        columnPaint.setColor(COLOR_CREAM);
        tempRect.set(x - colW * 0.45f, y - colH, x + colW * 0.45f, y - colH * 0.14f);
        canvas.drawRect(tempRect, columnPaint);

        // Turquoise & gold capital band
        turquoisePaint.setColor(COLOR_TURQUOISE);
        tempRect.set(x - colW * 0.68f, y - colH * 1.10f, x + colW * 0.68f, y - colH * 0.96f);
        canvas.drawRect(tempRect, turquoisePaint);

        goldFillPaint.setColor(COLOR_GOLD);
        tempRect.set(x - colW * 0.78f, y - colH * 1.17f, x + colW * 0.78f, y - colH * 1.09f);
        canvas.drawRect(tempRect, goldFillPaint);
    }
}
