package com.persianrunner;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.ArrayList;

public final class GameRenderer {

    private final BackgroundRenderer backgroundRenderer;
    private final Hud hud;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private final RectF tempRect = new RectF();
    private final Path tempPath = new Path();

    // Small cached radial-gradient glow bitmap for Daric coins (built once)
    private Bitmap coinGlowBitmap;

    private float width;
    private float height;

    public GameRenderer(BackgroundRenderer backgroundRenderer, Hud hud) {
        this.backgroundRenderer = backgroundRenderer;
        this.hud = hud;

        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        dustPaint.setStyle(Paint.Style.FILL);
        dustPaint.setColor(0x88F5E6C8);
        flashPaint.setStyle(Paint.Style.STROKE);
        flashPaint.setColor(BackgroundRenderer.COLOR_GOLD);

        buildCoinGlowBitmap();
    }

    private void buildCoinGlowBitmap() {
        int size = 64;
        coinGlowBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas glowCanvas = new Canvas(coinGlowBitmap);
        Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowPaint.setShader(new RadialGradient(
                size * 0.5f, size * 0.5f, size * 0.5f,
                new int[]{0xDDFFE885, 0x88D4AF37, 0x00D4AF37},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP));
        glowCanvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.5f, glowPaint);
    }

    public void onSizeChanged(int w, int h) {
        width = w;
        height = h;
        backgroundRenderer.onSizeChanged(w, h);
        hud.onSizeChanged(w, h);
    }

    public void draw(
            Canvas canvas,
            GameState state,
            Player player,
            ArrayList<Obstacle> obstacles,
            ArrayList<Coin> coins) {

        boolean shaking = state.shakeTimer > 0f && state.shakeDuration > 0f;
        if (shaking) {
            float ratio = state.shakeTimer / state.shakeDuration;
            float amp = state.shakeIntensity * ratio;
            float phase = state.shakeTimer * 65f;
            float sx = (float) Math.sin(phase) * amp;
            float sy = (float) Math.cos(phase * 1.3f) * amp * 0.5f;
            canvas.save();
            canvas.translate(sx, sy);
        }

        // 1. Multi-layer Achaemenid background & 3-lane track
        backgroundRenderer.draw(canvas, state.worldScroll);

        // 2. Sort active lists back-to-front in place (zero allocation insertion sort)
        sortObstaclesByZ(obstacles);
        sortCoinsByZ(coins);

        // 3. Draw coins behind player
        int coinCount = coins.size();
        for (int i = 0; i < coinCount; i++) {
            Coin c = coins.get(i);
            if (c.active && !c.collected && c.z > 0.02f && c.z <= GameState.PLAYER_Z) {
                drawCoin(canvas, c, state.elapsedTime);
            }
        }

        // 4. Draw obstacles behind player
        int obsCount = obstacles.size();
        for (int i = 0; i < obsCount; i++) {
            Obstacle o = obstacles.get(i);
            if (o.active && o.z > 0.02f && o.z <= GameState.PLAYER_Z) {
                drawObstacle(canvas, o, state.elapsedTime);
            }
        }

        // 5. Draw Immortal Guard player + dust trail
        drawPlayer(canvas, player);

        // 6. Draw foreground coins & obstacles that passed player line
        for (int i = 0; i < coinCount; i++) {
            Coin c = coins.get(i);
            if (c.active && !c.collected && c.z > GameState.PLAYER_Z) {
                drawCoin(canvas, c, state.elapsedTime);
            }
        }
        for (int i = 0; i < obsCount; i++) {
            Obstacle o = obstacles.get(i);
            if (o.active && o.z > GameState.PLAYER_Z) {
                drawObstacle(canvas, o, state.elapsedTime);
            }
        }

        // 7. Coin pickup sparkle ring
        if (state.coinFlashTimer > 0f) {
            float progress = 1f - (state.coinFlashTimer / 0.24f);
            float r = width * (0.03f + 0.07f * progress);
            flashPaint.setAlpha((int) ((1f - progress) * 220f));
            flashPaint.setStrokeWidth(Math.max(2f, width * 0.008f * (1f - progress)));
            canvas.drawCircle(state.coinFlashX, state.coinFlashY, r, flashPaint);
        }

        if (shaking) {
            canvas.restore();
        }

        // 8. HUD & Overlays (unaffected by camera shake)
        hud.draw(canvas, state);
    }

    private void drawCoin(Canvas canvas, Coin coin, float elapsedTime) {
        float x = backgroundRenderer.projectLaneX(coin.lane, coin.z);
        float baseY = backgroundRenderer.projectY(coin.z);
        float scale = backgroundRenderer.projectScale(coin.z);
        float r = width * 0.036f * scale;
        float y = baseY - r * 1.4f - (coin.heightOffset * height * 0.14f * scale);

        // Cached radial glow behind coin
        if (coinGlowBitmap != null && !coinGlowBitmap.isRecycled()) {
            float glowR = r * 1.85f;
            tempRect.set(x - glowR, y - glowR, x + glowR, y + glowR);
            canvas.drawBitmap(coinGlowBitmap, null, tempRect, bitmapPaint);
        }

        // Subtle horizontal spin
        float spin = (float) Math.abs(Math.cos(elapsedTime * 4.5f + coin.spinPhase));
        float rx = r * (0.42f + 0.58f * spin);

        // Daric gold body
        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        tempRect.set(x - rx, y - r, x + rx, y + r);
        canvas.drawOval(tempRect, fillPaint);

        // Inner stamped rim
        strokePaint.setColor(BackgroundRenderer.COLOR_CREAM);
        strokePaint.setStrokeWidth(Math.max(1.5f, r * 0.14f));
        tempRect.set(x - rx * 0.68f, y - r * 0.68f, x + rx * 0.68f, y + r * 0.68f);
        canvas.drawOval(tempRect, strokePaint);
    }

    private void drawObstacle(Canvas canvas, Obstacle obs, float elapsedTime) {
        float x = backgroundRenderer.projectLaneX(obs.lane, obs.z);
        float y = backgroundRenderer.projectY(obs.z);
        float scale = backgroundRenderer.projectScale(obs.z);
        float laneW = backgroundRenderer.projectRoadHalfWidth(obs.z) * 0.62f;

        switch (obs.type) {
            case PILLAR:
                drawPersepolisPillar(canvas, x, y, laneW, scale);
                break;
            case FIRE_ALTAR:
                drawFireAltar(canvas, x, y, laneW, scale, elapsedTime + obs.flamePhase);
                break;
            case SHIELD:
                drawShield(canvas, x, y, laneW, scale);
                break;
            case BRICK_WALL:
            default:
                drawBrickArchway(canvas, x, y, laneW, scale);
                break;
        }
    }

    private void drawPersepolisPillar(Canvas canvas, float x, float y, float laneW, float scale) {
        float w = laneW * 0.68f;
        float h = height * 0.25f * scale;

        // Ground shadow
        fillPaint.setColor(0x44000000);
        tempRect.set(x - w * 0.65f, y - h * 0.04f, x + w * 0.65f, y + h * 0.06f);
        canvas.drawOval(tempRect, fillPaint);

        // Stepped stone base
        fillPaint.setColor(BackgroundRenderer.COLOR_BRICK_DARK);
        tempRect.set(x - w * 0.62f, y - h * 0.14f, x + w * 0.62f, y);
        canvas.drawRect(tempRect, fillPaint);

        // Cream sandstone fluted column shaft
        fillPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        tempRect.set(x - w * 0.40f, y - h * 0.88f, x + w * 0.40f, y - h * 0.14f);
        canvas.drawRect(tempRect, fillPaint);

        // Subtle vertical flutes
        strokePaint.setColor(0x668B4513);
        strokePaint.setStrokeWidth(Math.max(1f, w * 0.04f));
        canvas.drawLine(x - w * 0.18f, y - h * 0.86f, x - w * 0.18f, y - h * 0.16f, strokePaint);
        canvas.drawLine(x + w * 0.18f, y - h * 0.86f, x + w * 0.18f, y - h * 0.16f, strokePaint);

        // Turquoise collar & golden double-bull capital silhouette
        fillPaint.setColor(BackgroundRenderer.COLOR_TURQUOISE);
        tempRect.set(x - w * 0.56f, y - h * 0.96f, x + w * 0.56f, y - h * 0.86f);
        canvas.drawRect(tempRect, fillPaint);

        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        tempRect.set(x - w * 0.72f, y - h * 1.06f, x + w * 0.72f, y - h * 0.95f);
        canvas.drawRect(tempRect, fillPaint);
    }

    private void drawFireAltar(Canvas canvas, float x, float y, float laneW, float scale, float phase) {
        float w = laneW * 0.72f;
        float h = height * 0.115f * scale;

        // Stepped stone altar pedestal
        fillPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        tempRect.set(x - w * 0.48f, y - h * 0.25f, x + w * 0.48f, y);
        canvas.drawRect(tempRect, fillPaint);

        fillPaint.setColor(BackgroundRenderer.COLOR_LAPIS);
        tempRect.set(x - w * 0.30f, y - h * 0.62f, x + w * 0.30f, y - h * 0.25f);
        canvas.drawRect(tempRect, fillPaint);

        // Golden fire bowl
        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        tempRect.set(x - w * 0.50f, y - h * 0.78f, x + w * 0.50f, y - h * 0.58f);
        canvas.drawRoundRect(tempRect, w * 0.12f, w * 0.12f, fillPaint);

        // Lightweight animated flame triangle
        float flicker = (float) Math.sin(phase * 9f) * w * 0.08f;
        tempPath.reset();
        tempPath.moveTo(x - w * 0.30f, y - h * 0.76f);
        tempPath.lineTo(x + flicker, y - h * 1.38f);
        tempPath.lineTo(x + w * 0.30f, y - h * 0.76f);
        tempPath.close();
        fillPaint.setColor(0xFFFF6D1F);
        canvas.drawPath(tempPath, fillPaint);

        tempPath.reset();
        tempPath.moveTo(x - w * 0.16f, y - h * 0.76f);
        tempPath.lineTo(x - flicker * 0.6f, y - h * 1.15f);
        tempPath.lineTo(x + w * 0.16f, y - h * 0.76f);
        tempPath.close();
        fillPaint.setColor(0xFFFFE066);
        canvas.drawPath(tempPath, fillPaint);
    }

    private void drawShield(Canvas canvas, float x, float y, float laneW, float scale) {
        float w = laneW * 0.80f;
        float h = height * 0.095f * scale;

        // Arched Achaemenid shield body
        fillPaint.setColor(BackgroundRenderer.COLOR_BRICK);
        tempRect.set(x - w * 0.5f, y - h, x + w * 0.5f, y);
        canvas.drawRoundRect(tempRect, w * 0.22f, h * 0.30f, fillPaint);

        // Golden rim
        strokePaint.setColor(BackgroundRenderer.COLOR_GOLD);
        strokePaint.setStrokeWidth(Math.max(2f, w * 0.07f));
        canvas.drawRoundRect(tempRect, w * 0.22f, h * 0.30f, strokePaint);

        // Turquoise boss medallion in center
        fillPaint.setColor(BackgroundRenderer.COLOR_TURQUOISE);
        canvas.drawCircle(x, y - h * 0.5f, Math.min(w, h) * 0.25f, fillPaint);
        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawCircle(x, y - h * 0.5f, Math.min(w, h) * 0.11f, fillPaint);
    }

    private void drawBrickArchway(Canvas canvas, float x, float y, float laneW, float scale) {
        float w = laneW * 0.94f;
        float totalH = height * 0.21f * scale;
        float clearanceY = y - totalH * 0.44f;
        float postW = w * 0.15f;

        // Left & right side brick posts leaving open slide gap in center
        fillPaint.setColor(BackgroundRenderer.COLOR_BRICK);
        tempRect.set(x - w * 0.5f, y - totalH, x - w * 0.5f + postW, y);
        canvas.drawRect(tempRect, fillPaint);
        tempRect.set(x + w * 0.5f - postW, y - totalH, x + w * 0.5f, y);
        canvas.drawRect(tempRect, fillPaint);

        // Overhead glazed brick beam (player must slide under)
        tempRect.set(x - w * 0.54f, y - totalH, x + w * 0.54f, clearanceY);
        canvas.drawRect(tempRect, fillPaint);

        // Susa turquoise glazed frieze stripe
        fillPaint.setColor(BackgroundRenderer.COLOR_TURQUOISE);
        tempRect.set(x - w * 0.54f, y - totalH * 0.78f, x + w * 0.54f, y - totalH * 0.62f);
        canvas.drawRect(tempRect, fillPaint);

        // Gold border trim to make slide-under barrier unmistakable
        strokePaint.setColor(BackgroundRenderer.COLOR_GOLD);
        strokePaint.setStrokeWidth(Math.max(2f, w * 0.04f));
        canvas.drawLine(x - w * 0.54f, clearanceY, x + w * 0.54f, clearanceY, strokePaint);
    }

    private void drawPlayer(Canvas canvas, Player player) {
        float x = backgroundRenderer.projectLaneX(player.lanePos, GameState.PLAYER_Z);
        float groundY = backgroundRenderer.projectY(GameState.PLAYER_Z);
        float scale = backgroundRenderer.projectScale(GameState.PLAYER_Z);

        // 1. Foot dust trail behind feet
        for (int i = 0; i < Player.DUST_COUNT; i++) {
            if (player.dustLife[i] > 0f) {
                dustPaint.setAlpha((int) (player.dustLife[i] * 135f));
                canvas.drawCircle(player.dustX[i], player.dustY[i], player.dustRadius[i], dustPaint);
            }
        }

        // 2. Ground shadow ellipse (shrinks during jump)
        float bodyW = width * 0.11f * scale;
        float fullH = height * 0.16f * scale;
        float shadowScale = Math.max(0.45f, 1.0f - player.jumpHeight * 0.65f);
        fillPaint.setColor(0x55000000);
        tempRect.set(
                x - bodyW * 0.55f * shadowScale,
                groundY - bodyW * 0.14f * shadowScale,
                x + bodyW * 0.55f * shadowScale,
                groundY + bodyW * 0.16f * shadowScale);
        canvas.drawOval(tempRect, fillPaint);

        // Vertical offset for jump & crouch compression for slide
        float jumpOffsetPx = player.jumpHeight * height * 0.17f;
        float footY = groundY - jumpOffsetPx;
        float h = player.isSliding ? fullH * 0.54f : fullH;

        // 3. Legs (2-frame stride animation)
        float legLen = h * 0.30f;
        float leftStride = (player.animFrame == 0) ? -legLen * 0.22f : legLen * 0.18f;
        float rightStride = -leftStride;
        if (player.isJumping) {
            leftStride = -legLen * 0.25f;
            rightStride = -legLen * 0.10f;
        }
        strokePaint.setColor(BackgroundRenderer.COLOR_BRICK_DARK);
        strokePaint.setStrokeWidth(Math.max(4f, bodyW * 0.18f));
        canvas.drawLine(x - bodyW * 0.20f, footY - legLen, x - bodyW * 0.24f, footY + leftStride, strokePaint);
        canvas.drawLine(x + bodyW * 0.20f, footY - legLen, x + bodyW * 0.24f, footY + rightStride, strokePaint);

        // 4. Immortal Guard Royal Lapis Tunic with Gold Trim
        float torsoBottom = footY - legLen * 0.85f;
        float torsoTop = footY - h * 0.76f;
        fillPaint.setColor(BackgroundRenderer.COLOR_LAPIS);
        tempRect.set(x - bodyW * 0.44f, torsoTop, x + bodyW * 0.44f, torsoBottom);
        canvas.drawRoundRect(tempRect, bodyW * 0.18f, bodyW * 0.18f, fillPaint);

        // Golden central robe stripe & belt
        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        tempRect.set(x - bodyW * 0.08f, torsoTop, x + bodyW * 0.08f, torsoBottom);
        canvas.drawRect(tempRect, fillPaint);
        tempRect.set(x - bodyW * 0.45f, torsoBottom - h * 0.09f, x + bodyW * 0.45f, torsoBottom - h * 0.02f);
        canvas.drawRect(tempRect, fillPaint);

        // Turquoise shoulder cape
        fillPaint.setColor(BackgroundRenderer.COLOR_TURQUOISE);
        tempRect.set(x - bodyW * 0.50f, torsoTop, x + bodyW * 0.50f, torsoTop + h * 0.14f);
        canvas.drawRoundRect(tempRect, bodyW * 0.16f, bodyW * 0.16f, fillPaint);

        // 5. Head & Achaemenid Fluted Tiara (کلاه سرباز جاویدان)
        float headR = bodyW * 0.28f;
        float headCy = torsoTop - headR * 0.85f;
        fillPaint.setColor(0xFFE0B48C);
        canvas.drawCircle(x, headCy, headR, fillPaint);

        // Dark beard silhouette
        fillPaint.setColor(0xFF2B1B12);
        tempRect.set(x - headR * 0.75f, headCy + headR * 0.15f, x + headR * 0.75f, headCy + headR * 1.05f);
        canvas.drawArc(tempRect, 0f, 180f, true, fillPaint);

        // Fluted golden-cream Persian tiara/crown hat
        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        tempRect.set(x - headR * 0.95f, headCy - headR * 1.65f, x + headR * 0.95f, headCy - headR * 0.45f);
        canvas.drawRoundRect(tempRect, headR * 0.25f, headR * 0.25f, fillPaint);

        fillPaint.setColor(BackgroundRenderer.COLOR_TURQUOISE);
        tempRect.set(x - headR * 0.98f, headCy - headR * 0.70f, x + headR * 0.98f, headCy - headR * 0.35f);
        canvas.drawRect(tempRect, fillPaint);

        // 6. Immortal Guard Spear (نیزه) held at side
        float spearX = x + bodyW * 0.56f;
        float spearBob = (player.animFrame == 0) ? -3f : 3f;
        strokePaint.setColor(BackgroundRenderer.COLOR_BRICK);
        strokePaint.setStrokeWidth(Math.max(3f, bodyW * 0.08f));
        canvas.drawLine(spearX, footY - h * 0.10f + spearBob, spearX, footY - h * 1.15f + spearBob, strokePaint);

        // Gold spearhead
        tempPath.reset();
        tempPath.moveTo(spearX, footY - h * 1.32f + spearBob);
        tempPath.lineTo(spearX - bodyW * 0.12f, footY - h * 1.12f + spearBob);
        tempPath.lineTo(spearX + bodyW * 0.12f, footY - h * 1.12f + spearBob);
        tempPath.close();
        fillPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawPath(tempPath, fillPaint);
    }

    private static void sortObstaclesByZ(ArrayList<Obstacle> list) {
        int n = list.size();
        for (int i = 1; i < n; i++) {
            Obstacle key = list.get(i);
            int j = i - 1;
            while (j >= 0 && list.get(j).z > key.z) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, key);
        }
    }

    private static void sortCoinsByZ(ArrayList<Coin> list) {
        int n = list.size();
        for (int i = 1; i < n; i++) {
            Coin key = list.get(i);
            int j = i - 1;
            while (j >= 0 && list.get(j).z > key.z) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, key);
        }
    }

    public void release() {
        if (coinGlowBitmap != null && !coinGlowBitmap.isRecycled()) {
            coinGlowBitmap.recycle();
            coinGlowBitmap = null;
        }
    }
}
