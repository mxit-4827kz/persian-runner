package com.persianrunner;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

public final class GameView extends View implements Choreographer.FrameCallback {

    private static final String PREFS_NAME = "persian_runner_prefs";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final float MAX_DELTA_TIME = 0.05f;
    private static final float DESPAWN_Z = 1.20f;
    private static final int MAX_ACTIVE_PARTICLES = 44;

    private final GameAssets assets;
    private final GameState state = new GameState();
    private final Player player = new Player();
    private final ObstacleFactory obstacleFactory = new ObstacleFactory();
    private final BackgroundRenderer backgroundRenderer = new BackgroundRenderer();
    private final Hud hud;
    private final GameRenderer renderer;
    private final Random random = new Random();

    private final GameObjectPool<Obstacle> obstaclePool;
    private final GameObjectPool<Coin> coinPool;
    private final GameObjectPool<GameRenderer.Particle> particlePool;
    private final ArrayList<Obstacle> activeObstacles = new ArrayList<Obstacle>(24);
    private final ArrayList<Coin> activeCoins = new ArrayList<Coin>(36);
    private final ArrayList<GameRenderer.Particle> activeParticles = new ArrayList<GameRenderer.Particle>(48);

    private SharedPreferences prefs;
    private int persistedBestScore;

    private boolean loopRunning;
    private long lastFrameNanos;

    // Swipe gesture tracking (zero allocations)
    private float touchDownX;
    private float touchDownY;
    private boolean swipeConsumed;
    private final float swipeThresholdPx;

    public GameView(Context context, GameAssets assets) {
        super(context);
        this.assets = assets;
        setFocusable(true);
        setFocusableInTouchMode(true);

        float density = context.getResources().getDisplayMetrics().density;
        swipeThresholdPx = 28f * density;

        prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        persistedBestScore = prefs.getInt(KEY_BEST_SCORE, 0);
        state.bestScore = persistedBestScore;

        hud = new Hud(context);
        renderer = new GameRenderer(assets, backgroundRenderer, hud);

        obstaclePool = new GameObjectPool<Obstacle>(
                new GameObjectPool.Factory<Obstacle>() {
                    @Override
                    public Obstacle create() {
                        return new Obstacle();
                    }
                }, 16, 32);

        coinPool = new GameObjectPool<Coin>(
                new GameObjectPool.Factory<Coin>() {
                    @Override
                    public Coin create() {
                        return new Coin();
                    }
                }, 28, 48);

        particlePool = new GameObjectPool<GameRenderer.Particle>(
                new GameObjectPool.Factory<GameRenderer.Particle>() {
                    @Override
                    public GameRenderer.Particle create() {
                        return new GameRenderer.Particle();
                    }
                }, 40, 48);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            renderer.onSizeChanged(w, h);
        }
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!loopRunning) {
            return;
        }
        float dt = 0f;
        if (lastFrameNanos != 0L) {
            dt = (frameTimeNanos - lastFrameNanos) * 1e-9f;
            if (dt < 0f) {
                dt = 0f;
            } else if (dt > MAX_DELTA_TIME) {
                dt = MAX_DELTA_TIME;
            }
        }
        lastFrameNanos = frameTimeNanos;

        updateGame(dt);
        invalidate();

        Choreographer.getInstance().postFrameCallback(this);
    }

    private void updateGame(float dt) {
        updateParticles(dt);

        if (state.mode == GameState.Mode.PLAYING) {
            state.updatePlaying(dt);

            float speedRatio = (state.speed - GameState.BASE_SPEED)
                    / (GameState.MAX_SPEED - GameState.BASE_SPEED);
            player.update(dt, speedRatio);

            float footX = backgroundRenderer.projectLaneX(player.lanePos, GameState.PLAYER_Z);
            float footY = backgroundRenderer.projectY(GameState.PLAYER_Z);
            if (player.emitFootDust) {
                spawnDust(footX, footY, player.isSliding ? 2 : 1);
            }
            if (player.justLanded) {
                spawnDust(footX, footY, 4);
            }

            obstacleFactory.update(dt, state, obstaclePool, coinPool, activeObstacles, activeCoins);

            float zStep = state.speed * dt;
            for (int i = activeObstacles.size() - 1; i >= 0; i--) {
                Obstacle obs = activeObstacles.get(i);
                obs.z += zStep;
                obs.update(dt);
                if (player.collidesWith(obs)) {
                    onPlayerCollision();
                    return;
                }
                if (obs.z > DESPAWN_Z) {
                    activeObstacles.remove(i);
                    obs.reset();
                    obstaclePool.recycle(obs);
                }
            }

            for (int i = activeCoins.size() - 1; i >= 0; i--) {
                Coin coin = activeCoins.get(i);
                coin.z += zStep;
                coin.update(dt);
                if (player.collects(coin)) {
                    coin.collected = true;
                    float cx = backgroundRenderer.projectLaneX(coin.lane, coin.z);
                    float cy = backgroundRenderer.projectY(coin.z) - getHeight() * 0.06f;
                    state.addCoin(Coin.VALUE, cx, cy);
                    spawnSparkles(cx, cy, 6);
                    saveBestIfNeeded();
                }
                if (coin.collected || coin.z > DESPAWN_Z) {
                    activeCoins.remove(i);
                    coin.reset();
                    coinPool.recycle(coin);
                }
            }
        } else {
            if (state.mode == GameState.Mode.MENU) {
                state.worldScroll += 0.14f * dt;
            }
            state.updateEffects(dt);
        }
    }

    private void updateParticles(float dt) {
        for (int i = activeParticles.size() - 1; i >= 0; i--) {
            GameRenderer.Particle p = activeParticles.get(i);
            if (!p.update(dt)) {
                activeParticles.remove(i);
                particlePool.recycle(p);
            }
        }
    }

    private void spawnDust(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            if (activeParticles.size() >= MAX_ACTIVE_PARTICLES) {
                return;
            }
            GameRenderer.Particle p = particlePool.obtain();
            float vx = (random.nextFloat() - 0.5f) * 65f;
            float vy = 65f + random.nextFloat() * 55f;
            float r = 5f + random.nextFloat() * 5f;
            p.init(GameRenderer.Particle.TYPE_DUST, x + (random.nextFloat() - 0.5f) * 20f, y, vx, vy, r, 0.36f);
            activeParticles.add(p);
        }
    }

    private void spawnSparkles(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            if (activeParticles.size() >= MAX_ACTIVE_PARTICLES) {
                return;
            }
            GameRenderer.Particle p = particlePool.obtain();
            float angle = (float) (i * (6.2831853 / count) + random.nextFloat() * 0.4f);
            float spd = 95f + random.nextFloat() * 90f;
            p.init(GameRenderer.Particle.TYPE_SPARKLE, x, y,
                    (float) Math.cos(angle) * spd,
                    (float) Math.sin(angle) * spd,
                    4.5f + random.nextFloat() * 3.5f,
                    0.34f);
            activeParticles.add(p);
        }
    }

    private void onPlayerCollision() {
        state.triggerGameOver();
        saveBestIfNeeded();
    }

    private void saveBestIfNeeded() {
        if (state.bestScore > persistedBestScore && prefs != null) {
            persistedBestScore = state.bestScore;
            prefs.edit().putInt(KEY_BEST_SCORE, persistedBestScore).apply();
        }
    }

    private void startNewRun() {
        recycleAllActive();
        player.reset();
        obstacleFactory.reset();
        state.resetForPlay();
    }

    private void recycleAllActive() {
        for (int i = activeObstacles.size() - 1; i >= 0; i--) {
            Obstacle o = activeObstacles.remove(i);
            o.reset();
            obstaclePool.recycle(o);
        }
        for (int i = activeCoins.size() - 1; i >= 0; i--) {
            Coin c = activeCoins.remove(i);
            c.reset();
            coinPool.recycle(c);
        }
        for (int i = activeParticles.size() - 1; i >= 0; i--) {
            particlePool.recycle(activeParticles.remove(i));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        renderer.draw(canvas, state, player, activeObstacles, activeCoins, activeParticles);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();

        if (state.mode == GameState.Mode.MENU) {
            if (action == MotionEvent.ACTION_UP) {
                startNewRun();
                performClick();
            }
            return true;
        }

        if (state.mode == GameState.Mode.PAUSED) {
            if (action == MotionEvent.ACTION_UP) {
                state.mode = GameState.Mode.PLAYING;
                lastFrameNanos = 0L;
                performClick();
            }
            return true;
        }

        if (state.mode == GameState.Mode.GAME_OVER) {
            if (action == MotionEvent.ACTION_UP && state.gameOverLockTimer <= 0f) {
                if (hud.hitSecondaryButton(x, y)) {
                    Context ctx = getContext();
                    if (ctx instanceof Activity) {
                        ((Activity) ctx).finish();
                    }
                } else {
                    startNewRun();
                }
                performClick();
            }
            return true;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDownX = x;
                touchDownY = y;
                swipeConsumed = false;
                if (hud.hitPauseButton(x, y)) {
                    state.mode = GameState.Mode.PAUSED;
                    swipeConsumed = true;
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!swipeConsumed) {
                    float dx = x - touchDownX;
                    float dy = y - touchDownY;
                    if (Math.abs(dx) >= swipeThresholdPx || Math.abs(dy) >= swipeThresholdPx) {
                        if (Math.abs(dx) > Math.abs(dy)) {
                            if (dx > 0f) {
                                player.moveRight();
                            } else {
                                player.moveLeft();
                            }
                        } else {
                            if (dy < 0f) {
                                player.jump();
                            } else {
                                player.slide();
                            }
                        }
                        swipeConsumed = true;
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
                performClick();
                return true;

            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    public boolean handleBackPressed() {
        if (state.mode == GameState.Mode.PLAYING) {
            state.mode = GameState.Mode.PAUSED;
            return true;
        }
        if (state.mode == GameState.Mode.PAUSED) {
            state.mode = GameState.Mode.PLAYING;
            lastFrameNanos = 0L;
            return true;
        }
        return false;
    }

    public void resumeGame() {
        if (!loopRunning) {
            loopRunning = true;
            lastFrameNanos = 0L;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    public void pauseGame() {
        if (loopRunning) {
            loopRunning = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }
        if (state.mode == GameState.Mode.PLAYING) {
            state.mode = GameState.Mode.PAUSED;
        }
        saveBestIfNeeded();
    }

    public void destroyGame() {
        pauseGame();
        recycleAllActive();
        obstaclePool.clear();
        coinPool.clear();
        particlePool.clear();
        renderer.release();
        prefs = null;
    }
}
