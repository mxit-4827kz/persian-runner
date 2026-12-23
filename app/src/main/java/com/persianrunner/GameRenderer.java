package com.persianrunner;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.ArrayList;

public final class GameRenderer {

    // Sprite sheet cell dimensions
    private static final int PLAYER_CELL_W = 128;
    private static final int PLAYER_CELL_H = 256;
    private static final int OBS_CELL_W = 256;
    private static final int OBS_CELL_H = 512;
    private static final int COIN_CELL_SIZE = 64;

    public static final class Particle {
        public static final int TYPE_DUST = 0;
        public static final int TYPE_SPARKLE = 1;

        public int type;
        public float x;
        public float y;
        public float vx;
        public float vy;
        public float radius;
        public float life;
        public float maxLife;

        public void init(int type, float x, float y, float vx, float vy, float radius, float maxLife) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.radius = radius;
            this.life = maxLife;
            this.maxLife = maxLife;
        }

        public boolean update(float dt) {
            life -= dt;
            if (life <= 0f) {
                life = 0f;
                return false;
            }
            x += vx * dt;
            y += vy * dt;
            if (type == TYPE_DUST) {
                radius += 16f * dt;
            }
            return true;
        }
    }

    private final GameAssets assets;
    private final BackgroundRenderer backgroundRenderer;
    private final Hud hud;

    private final Paint spritePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadowPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint dustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Reusable Rects — zero allocations in onDraw
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    // Small cached 64x32 soft oval shadow bitmap (replaces expensive blur/shadowLayer)
    private Bitmap softShadowBitmap;

    private float width;
    private float height;

    public GameRenderer(GameAssets assets, BackgroundRenderer backgroundRenderer, Hud hud) {
        this.assets = assets;
        this.backgroundRenderer = backgroundRenderer;
        this.hud = hud;

        dustPaint.setStyle(Paint.Style.FILL);
        dustPaint.setColor(0xFFD9BE96);

        sparklePaint.setStyle(Paint.Style.FILL);
        sparklePaint.setColor(0xFFFFE57F);

        flashPaint.setStyle(Paint.Style.STROKE);
        flashPaint.setColor(BackgroundRenderer.COLOR_GOLD);

        buildSoftShadowBitmap();
    }

    private void buildSoftShadowBitmap() {
        int w = 64;
        int h = 32;
        softShadowBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(softShadowBitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(
                w * 0.5f, h * 0.5f, w * 0.5f,
                new int[]{0xBB000000, 0x66000000, 0x00000000},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, 0.5f, w * 0.5f, h * 0.5f);
        c.drawCircle(w * 0.5f, h * 0.5f, w * 0.5f, p);
        c.restore();
    }

    public void onSizeChanged(int w, int h) {
        width = w;
        height = h;
        backgroundRenderer.onSizeChanged(w, h, assets);
        hud.onSizeChanged(w, h);
    }

    public void draw(
            Canvas canvas,
            GameState state,
            Player player,
            ArrayList<Obstacle> obstacles,
            ArrayList<Coin> coins,
            ArrayList<Particle> particles) {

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

        // 1. Seamless perspective background & road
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

        // 5. Draw pooled dust particles behind feet
        drawParticles(canvas, particles, Particle.TYPE_DUST);

        // 6. Draw larger Immortal Guard player (~18.5% screen height) with dynamic soft shadow
        drawPlayer(canvas, player);

        // 7. Draw foreground entities past player Z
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

        // 8. Draw pooled golden coin sparkles & pickup pulse ring
        drawParticles(canvas, particles, Particle.TYPE_SPARKLE);
        if (state.coinFlashTimer > 0f) {
            float progress = 1f - (state.coinFlashTimer / 0.24f);
            float r = width * (0.03f + 0.075f * progress);
            flashPaint.setAlpha((int) ((1f - progress) * 220f));
            flashPaint.setStrokeWidth(Math.max(2f, width * 0.007f * (1f - progress)));
            canvas.drawCircle(state.coinFlashX, state.coinFlashY, r, flashPaint);
        }

        if (shaking) {
            canvas.restore();
        }

        // 9. Cinematic soft corner vignette
        backgroundRenderer.drawVignette(canvas);

        // 10. Compact Persian HUD & full-screen overlays
        hud.draw(canvas, assets, state);
    }

    private void drawSoftShadow(Canvas canvas, float cx, float cy, float halfW, float halfH, int alpha) {
        if (softShadowBitmap == null || softShadowBitmap.isRecycled()) {
            return;
        }
        shadowPaint.setAlpha(alpha);
        dstRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
        canvas.drawBitmap(softShadowBitmap, null, dstRect, shadowPaint);
    }

    private void drawCoin(Canvas canvas, Coin coin) {
        Bitmap coinSheet = assets.getCoinSheet();
        if (coinSheet == null || coinSheet.isRecycled()) {
            return;
        }
        float x = backgroundRenderer.projectLaneX(coin.lane, coin.z);
        float groundY = backgroundRenderer.projectY(coin.z);
        float scale = backgroundRenderer.projectScale(coin.z);
        float size = height * 0.056f * scale;
        float lift = size * 0.65f + (coin.heightOffset * height * 0.14f * scale);
        float y = groundY - lift;

        // Soft elliptical ground shadow under coin
        float shadowFactor = Math.max(0.45f, 1.0f - coin.heightOffset * 0.5f);
        drawSoftShadow(canvas, x, groundY, size * 0.44f * shadowFactor, size * 0.16f * shadowFactor,
                (int) (135 * shadowFactor));

        int col = coin.frameIndex;

        // Gentle golden glow from row 1 of coin_sheet
        srcRect.set(col * COIN_CELL_SIZE, COIN_CELL_SIZE, (col + 1) * COIN_CELL_SIZE, COIN_CELL_SIZE * 2);
        float glowSize = size * 1.55f;
        dstRect.set(x - glowSize * 0.5f, y - glowSize * 0.5f, x + glowSize * 0.5f, y + glowSize * 0.5f);
        canvas.drawBitmap(coinSheet, srcRect, dstRect, spritePaint);

        // 8-frame spinning Daric coin from row 0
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
        float laneW = backgroundRenderer.projectRoadHalfWidth(obs.z) * 0.66f;

        float drawW;
        float drawH;
        switch (obs.type) {
            case PILLAR:
                drawW = laneW * 0.84f;
                drawH = drawW * 2.0f;
                break;
            case FIRE_ALTAR:
                drawW = laneW * 0.90f;
                drawH = drawW * 1.65f;
                break;
            case SHIELD:
                drawW = laneW * 0.82f;
                drawH = drawW * 1.48f;
                break;
            case BRICK_WALL:
            default:
                drawW = laneW * 1.06f;
                drawH = drawW * 1.56f;
                break;
        }

        // Soft elliptical ground shadow
        drawSoftShadow(canvas, x, y + scale * 2f, drawW * 0.56f, drawW * 0.18f, 185);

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

        // Player sized to ~18.5% of screen height for strong presence
        float drawH = height * 0.185f;
        float drawW = drawH * 0.56f;

        // Soft dynamic ground shadow (shrinks and fades as player jumps)
        float shadowFactor = Math.max(0.38f, 1.0f - player.jumpHeight * 0.68f);
        int shadowAlpha = (int) (200f * shadowFactor);
        drawSoftShadow(canvas, x, groundY + 4f, drawW * 0.54f * shadowFactor,
                drawW * 0.18f * shadowFactor, shadowAlpha);

        float jumpOffsetPx = player.jumpHeight * height * 0.18f;
        float footY = groundY - jumpOffsetPx;

        srcRect.set(
                player.animCol * PLAYER_CELL_W,
                player.animRow * PLAYER_CELL_H,
                (player.animCol + 1) * PLAYER_CELL_W,
                (player.animRow + 1) * PLAYER_CELL_H);
        dstRect.set(x - drawW * 0.5f, footY - drawH, x + drawW * 0.5f, footY + 6f);
        canvas.drawBitmap(sheet, srcRect, dstRect, spritePaint);
    }

    private void drawParticles(Canvas canvas, ArrayList<Particle> particles, int typeFilter) {
        int count = particles.size();
        for (int i = 0; i < count; i++) {
            Particle p = particles.get(i);
            if (p.type != typeFilter || p.life <= 0f) {
                continue;
            }
            float ratio = p.life / p.maxLife;
            if (typeFilter == Particle.TYPE_DUST) {
                dustPaint.setAlpha((int) (ratio * 130f));
                canvas.drawCircle(p.x, p.y, p.radius, dustPaint);
            } else {
                sparklePaint.setAlpha((int) (ratio * 240f));
                canvas.drawCircle(p.x, p.y, p.radius * ratio, sparklePaint);
            }
        }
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
        if (softShadowBitmap != null && !softShadowBitmap.isRecycled()) {
            softShadowBitmap.recycle();
            softShadowBitmap = null;
        }
    }
}
