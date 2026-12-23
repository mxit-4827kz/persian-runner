package com.persianrunner;

public final class GameState {

    public enum Mode {
        MENU,
        PLAYING,
        PAUSED,
        GAME_OVER
    }

    public static final float PLAYER_Z = 0.86f;
    public static final float BASE_SPEED = 0.44f;
    public static final float MAX_SPEED = 0.96f;
    public static final float SPEED_ACCEL = 0.011f;
    public static final float DISTANCE_SCORE_RATE = 14.0f;

    public Mode mode = Mode.MENU;
    public int score;
    public int bestScore;
    public int coins;
    public float distance;
    public float speed = BASE_SPEED;
    public float elapsedTime;
    public float worldScroll;

    // Lightweight visual feedback timers
    public float shakeTimer;
    public float shakeDuration;
    public float shakeIntensity;
    public float coinFlashTimer;
    public float coinFlashX;
    public float coinFlashY;

    // Guard to prevent accidental immediate tap-restart on collision
    public float gameOverLockTimer;
    public boolean isNewBest;

    public void resetForPlay() {
        mode = Mode.PLAYING;
        score = 0;
        coins = 0;
        distance = 0f;
        speed = BASE_SPEED;
        elapsedTime = 0f;
        worldScroll = 0f;
        shakeTimer = 0f;
        shakeDuration = 0f;
        shakeIntensity = 0f;
        coinFlashTimer = 0f;
        gameOverLockTimer = 0f;
        isNewBest = false;
    }

    public void updatePlaying(float dt) {
        elapsedTime += dt;
        if (speed < MAX_SPEED) {
            speed += SPEED_ACCEL * dt;
            if (speed > MAX_SPEED) {
                speed = MAX_SPEED;
            }
        }
        distance += speed * DISTANCE_SCORE_RATE * dt;
        worldScroll += speed * dt;
        score = (int) distance + coins;
        if (score > bestScore) {
            bestScore = score;
            isNewBest = true;
        }
        updateEffects(dt);
    }

    public void updateEffects(float dt) {
        if (shakeTimer > 0f) {
            shakeTimer -= dt;
            if (shakeTimer < 0f) {
                shakeTimer = 0f;
            }
        }
        if (coinFlashTimer > 0f) {
            coinFlashTimer -= dt;
            if (coinFlashTimer < 0f) {
                coinFlashTimer = 0f;
            }
        }
        if (mode == Mode.GAME_OVER && gameOverLockTimer > 0f) {
            gameOverLockTimer -= dt;
            if (gameOverLockTimer < 0f) {
                gameOverLockTimer = 0f;
            }
        }
    }

    public void addCoin(int value, float screenX, float screenY) {
        coins += value;
        score = (int) distance + coins;
        if (score > bestScore) {
            bestScore = score;
            isNewBest = true;
        }
        coinFlashTimer = 0.24f;
        coinFlashX = screenX;
        coinFlashY = screenY;
    }

    public void triggerShake(float duration, float intensity) {
        shakeDuration = duration;
        shakeTimer = duration;
        shakeIntensity = intensity;
    }

    public void triggerGameOver() {
        mode = Mode.GAME_OVER;
        gameOverLockTimer = 0.35f;
        triggerShake(0.28f, 14f);
    }
}
