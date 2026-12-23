package com.persianrunner;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;

public final class GameView extends View implements Choreographer.FrameCallback {

    private static final String PREFS_NAME = "persian_runner_prefs";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final float MAX_DELTA_TIME = 0.05f;
    private static final float DESPAWN_Z = 1.20f;

    private final GameState state = new GameState();
    private final Player player = new Player();
    private final ObstacleFactory obstacleFactory = new ObstacleFactory();
    private final BackgroundRenderer backgroundRenderer = new BackgroundRenderer();
    private final Hud hud;
    private final GameRenderer renderer;

    private final GameObjectPool<Obstacle> obstaclePool;
    private final GameObjectPool<Coin> coinPool;
    private final ArrayList<Obstacle> activeObstacles = new ArrayList<Obstacle>(24);
    private final ArrayList<Coin> activeCoins = new ArrayList<Coin>(36);

    private SharedPreferences prefs;
    private int persistedBestScore;

    private boolean loopRunning;
    private long lastFrameNanos;

    // Swipe gesture tracking (zero allocations)
    private float touchDownX;
    private float touchDownY;
    private boolean swipeConsumed;
    private final float swipeThresholdPx;

    public GameView(Context context) {
        super(context);
        setFocusable(true);
        setFocusableInTouchMode(true);

        float density = context.getResources().getDisplayMetrics().density;
        swipeThresholdPx = 28f * density;

        prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        persistedBestScore = prefs.getInt(KEY_BEST_SCORE, 0);
        state.bestScore = persistedBestScore;

        hud = new Hud(context);
        renderer = new GameRenderer(backgroundRenderer, hud);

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
        if (state.mode == GameState.Mode.PLAYING) {
            state.updatePlaying(dt);

            float speedRatio = (state.speed - GameState.BASE_SPEED)
                    / (GameState.MAX_SPEED - GameState.BASE_SPEED);
            float footX = backgroundRenderer.projectLaneX(player.lanePos, GameState.PLAYER_Z);
            float footY = backgroundRenderer.projectY(GameState.PLAYER_Z);
            player.update(dt, speedRatio, footX, footY);

            obstacleFactory.update(dt, state, obstaclePool, coinPool, activeObstacles, activeCoins);

            // Advance and check obstacles
            float zStep = state.speed * dt;
            for (int i = activeObstacles.size() - 1; i >= 0; i--) {
                Obstacle obs = activeObstacles.get(i);
                obs.z += zStep;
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

            // Advance and check Daric coins
            for (int i = activeCoins.size() - 1; i >= 0; i--) {
                Coin coin = activeCoins.get(i);
                coin.z += zStep;
                if (player.collects(coin)) {
                    coin.collected = true;
                    float cx = backgroundRenderer.projectLaneX(coin.lane, coin.z);
                    float cy = backgroundRenderer.projectY(coin.z) - getHeight() * 0.05f;
                    state.addCoin(Coin.VALUE, cx, cy);
                    saveBestIfNeeded();
                }
                if (coin.collected || coin.z > DESPAWN_Z) {
                    activeCoins.remove(i);
                    coin.reset();
                    coinPool.recycle(coin);
                }
            }
        } else {
            // Keep gentle idle scroll on menu & decay shake/lock timers on game over
            if (state.mode == GameState.Mode.MENU) {
                state.worldScroll += 0.14f * dt;
            }
            state.updateEffects(dt);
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

    private void returnToMenu() {
        recycleAllActive();
        player.reset();
        obstacleFactory.reset();
        state.mode = GameState.Mode.MENU;
        state.shakeTimer = 0f;
        state.coinFlashTimer = 0f;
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
    }

    @Override
    protected void onDraw(Canvas canvas) {
        renderer.draw(canvas, state, player, activeObstacles, activeCoins);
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
                    returnToMenu();
                } else {
                    // Tapping "دوباره" or anywhere on Game Over restarts immediately
                    startNewRun();
                }
                performClick();
            }
            return true;
        }

        // PLAYING mode: pause tap + responsive swipe controls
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
        renderer.release();
        prefs = null;
    }
}
