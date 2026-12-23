package com.persianrunner;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.ArrayList;

public final class GameRenderer {

    // Sprite sheet cell dimensions
    private static final int PLAYER_CELL_W = 128;
    private static final int PLAYER_CELL_H = 256;
    private static final int OBS_CELL_W = 256;
    private static final int OBS_CELL_H = 512;
    private static final int COIN_CELL_SIZE = 64;

    private final GameAssets assets;
    private final BackgroundRenderer backgroundRenderer;
    private final Hud hud;

    private final Paint spritePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Reusable Rects — zero allocations in onDraw
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    private float width;
    private float height;

    public GameRenderer(GameAssets assets, BackgroundRenderer backgroundRenderer, Hud hud) {
        this.assets = assets;
        this.backgroundRenderer = backgroundRenderer;
        this.hud = hud;

        shadowPaint.setStyle(Paint.Style.FILL);
        shadowPaint.setColor(0x55000000);

        dustPaint.setStyle(Paint.Style.FILL);
        dustPaint.setColor(0x99F5E6C8);

        flashPaint.setStyle(Paint.Style.STROKE);
        flashPaint.setColor(BackgroundRenderer.COLOR_GOLD);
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

        // 1. 4 background parallax layers (bg_sky, bg_far, bg_mid, bg_near) + lane guides
        backgroundRenderer.draw(canvas, assets, state.worldScroll);

        // 2. Sort active entities back-to-front in place (zero allocation)
        sortObstaclesByZ(obstacles);
        sortCoinsByZ(coins);

        // 3. Draw coins behind player
        int coinCount = coins.size();
        for (int i = 0; i < coinCount; i++) {
            Coin c = coins.get(i);
            if (c.active && !c.collected && c.z > 0.02f && c.z <= GameState.PLAYER_Z) {
                drawCoin(canvas, c);
            }
        }

        // 4. Draw obstacles behind player
        int obsCount = obstacles.size();
        for (int i = 0; i < obsCount; i++) {
            Obstacle o = obstacles.get(i);
            if (o.active && o.z > 0.02f && o.z <= GameState.PLAYER_Z) {
                drawObstacle(canvas, o);
            }
        }

        // 5. Draw Immortal Guard player + dust trail
        drawPlayer(canvas, player);

        // 6. Draw foreground entities past player Z
        for (int i = 0; i < coinCount; i++) {
            Coin c = coins.get(i);
            if (c.active && !c.collected && c.z > GameState.PLAYER_Z) {
                drawCoin(canvas, c);
            }
        }
        for (int i = 0; i < obsCount; i++) {
            Obstacle o = obstacles.get(i);
            if (o.active && o.z > GameState.PLAYER_Z) {
                drawObstacle(canvas, o);
            }
        }

        // 7. Coin pickup sparkle alpha/scale ring
        if (state.coinFlashTimer > 0f) {
            float progress = 1f - (state.coinFlashTimer / 0.24f);
            float r = width * (0.03f + 0.075f * progress);
            flashPaint.setAlpha((int) ((1f - progress) * 230f));
            flashPaint.setStrokeWidth(Math.max(2f, width * 0.008f * (1f - progress)));
            canvas.drawCircle(state.coinFlashX, state.coinFlashY, r, flashPaint);
        }

        // 8. Layer 5 foreground depth accents (bg_fg)
        backgroundRenderer.drawForeground(canvas, assets, state.worldScroll);

        if (shaking) {
            canvas.restore();
        }

        // 9. HUD & full-screen Menu/GameOver overlays (unaffected by shake)
        hud.draw(canvas, assets, state);
    }

    private void drawCoin(Canvas canvas, Coin coin) {
        Bitmap coinSheet = assets.getCoinSheet();
        if (coinSheet == null || coinSheet.isRecycled()) {
            return;
        }
        float x = backgroundRenderer.projectLaneX(coin.lane, coin.z);
        float baseY = backgroundRenderer.projectY(coin.z);
        float scale = backgroundRenderer.projectScale(coin.z);
        float size = width * 0.092f * scale;
        float y = baseY - size * 0.65f - (coin.heightOffset * height * 0.14f * scale);

        int col = coin.frameIndex;

        // Soft golden aura from row 1 of coin_sheet
        srcRect.set(col * COIN_CELL_SIZE, COIN_CELL_SIZE, (col + 1) * COIN_CELL_SIZE, COIN_CELL_SIZE * 2);
        float glowSize = size * 1.45f;
        dstRect.set(x - glowSize * 0.5f, y - glowSize * 0.5f, x + glowSize * 0.5f, y + glowSize * 0.5f);
        canvas.drawBitmap(coinSheet, srcRect, dstRect, spritePaint);

        // Spinning Daric coin frame from row 0 of coin_sheet
        srcRect.set(col * COIN_CELL_SIZE, 0, (col + 1) * COIN_CELL_SIZE, COIN_CELL_SIZE);
        dstRect.set(x - size * 0.5f, y - size * 0.5f, x + size * 0.5f, y + size * 0.5f);
        canvas.drawBitmap(coinSheet, srcRect, dstRect, spritePaint);
    }

    private void drawObstacle(Canvas canvas, Obstacle obs) {
        Bitmap obsSheet = assets.getObstaclesSheet();
        if (obsSheet == null || obsSheet.isRecycled()) {
            return;
        }
        float x = backgroundRenderer.projectLaneX(obs.lane, obs.z);
        float y = backgroundRenderer.projectY(obs.z);
        float scale = backgroundRenderer.projectScale(obs.z);
        float laneW = backgroundRenderer.projectRoadHalfWidth(obs.z) * 0.78f;

        float drawW;
        float drawH;
        switch (obs.type) {
            case PILLAR:
                drawW = laneW * 0.86f;
                drawH = drawW * 2.0f;
                break;
            case FIRE_ALTAR:
                drawW = laneW * 0.90f;
                drawH = drawW * 1.68f;
                break;
            case SHIELD:
                drawW = laneW * 0.82f;
                drawH = drawW * 1.50f;
                break;
            case BRICK_WALL:
            default:
                drawW = laneW * 1.05f;
                drawH = drawW * 1.58f;
                break;
        }

        // Ground shadow ellipse
        dstRect.set(x - drawW * 0.48f, y - drawW * 0.12f, x + drawW * 0.48f, y + drawW * 0.14f);
        canvas.drawOval(dstRect, shadowPaint);

        // Subtle flame pulse scaling for fire altar
        float yPulse = (obs.type == Obstacle.Type.FIRE_ALTAR)
                ? (float) Math.sin(obs.animPhase * 9.0f) * drawH * 0.02f
                : 0f;

        int idx = obs.spriteIndex;
        srcRect.set(idx * OBS_CELL_W, 0, (idx + 1) * OBS_CELL_W, OBS_CELL_H);
        dstRect.set(x - drawW * 0.5f, y - drawH + yPulse, x + drawW * 0.5f, y + scale * 4f);
        canvas.drawBitmap(obsSheet, srcRect, dstRect, spritePaint);
    }

    private void drawPlayer(Canvas canvas, Player player) {
        Bitmap sheet = assets.getPlayerSheet();
        if (sheet == null || sheet.isRecycled()) {
            return;
        }
        float x = backgroundRenderer.projectLaneX(player.lanePos, GameState.PLAYER_Z);
        float groundY = backgroundRenderer.projectY(GameState.PLAYER_Z);
        float scale = backgroundRenderer.projectScale(GameState.PLAYER_Z);

        // 1. Pooled foot dust trail behind feet
        for (int i = 0; i < Player.DUST_COUNT; i++) {
            if (player.dustLife[i] > 0f) {
                dustPaint.setAlpha((int) (player.dustLife[i] * 140f));
                canvas.drawCircle(player.dustX[i], player.dustY[i], player.dustRadius[i], dustPaint);
            }
        }

        // 2. Ground shadow ellipse (shrinks during jump)
        float drawW = width * 0.25f * scale;
        float drawH = drawW * 2.0f;
        float shadowScale = Math.max(0.45f, 1.0f - player.jumpHeight * 0.65f);
        dstRect.set(
                x - drawW * 0.36f * shadowScale,
                groundY - drawW * 0.08f * shadowScale,
                x + drawW * 0.36f * shadowScale,
                groundY + drawW * 0.10f * shadowScale);
        canvas.drawOval(dstRect, shadowPaint);

        // 3. Immortal Guard sprite from player_sheet.webp (128x256 per cell)
        float jumpOffsetPx = player.jumpHeight * height * 0.17f;
        float footY = groundY - jumpOffsetPx;

        srcRect.set(
                player.animCol * PLAYER_CELL_W,
                player.animRow * PLAYER_CELL_H,
                (player.animCol + 1) * PLAYER_CELL_W,
                (player.animRow + 1) * PLAYER_CELL_H);
        dstRect.set(x - drawW * 0.5f, footY - drawH, x + drawW * 0.5f, footY + 6f);
        canvas.drawBitmap(sheet, srcRect, dstRect, spritePaint);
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
}
