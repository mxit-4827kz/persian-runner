package com.persianrunner;

import java.util.ArrayList;
import java.util.Random;

public final class ObstacleFactory {

    private final Random random = new Random();
    private final Obstacle.Type[] obstacleTypes = Obstacle.Type.values();
    private float spawnCooldown;
    private int lastSafeLane = 1;

    public void reset() {
        spawnCooldown = 0.55f;
        lastSafeLane = 1;
    }

    public void update(
            float dt,
            GameState state,
            GameObjectPool<Obstacle> obstaclePool,
            GameObjectPool<Coin> coinPool,
            ArrayList<Obstacle> activeObstacles,
            ArrayList<Coin> activeCoins) {

        spawnCooldown -= dt;
        if (spawnCooldown > 0f) {
            return;
        }

        // Always guarantee at least one completely safe lane
        int safeLane = pickSafeLane();
        lastSafeLane = safeLane;

        // Higher speeds slightly increase chance of 2-lane waves while staying fair
        float speedNorm = (state.speed - GameState.BASE_SPEED)
                / (GameState.MAX_SPEED - GameState.BASE_SPEED);
        int obstacleCount = (random.nextFloat() < (0.45f + 0.30f * speedNorm)) ? 2 : 1;

        int spawned = 0;
        for (int lane = 0; lane < 3; lane++) {
            if (lane == safeLane) {
                continue;
            }
            if (obstacleCount == 1 && spawned == 0 && lane == 0 && random.nextBoolean()) {
                continue;
            }
            if (spawned < obstacleCount) {
                Obstacle obs = obstaclePool.obtain();
                Obstacle.Type type = obstacleTypes[random.nextInt(obstacleTypes.length)];
                obs.init(lane, 0.02f, type, random.nextFloat() * 6.28f);
                activeObstacles.add(obs);
                spawned++;
            }
        }

        // Spawn a trail of golden Daric coins along the guaranteed safe lane
        if (random.nextFloat() < 0.78f) {
            int count = 3 + random.nextInt(3);
            boolean highArc = random.nextFloat() < 0.22f;
            for (int i = 0; i < count; i++) {
                Coin coin = coinPool.obtain();
                float zOffset = 0.02f - i * 0.055f;
                float hOffset = highArc ? (i == 1 || i == 2 ? 0.55f : 0.2f) : 0.08f;
                coin.init(safeLane, zOffset, hOffset, i * 0.7f);
                activeCoins.add(coin);
            }
        }

        // Fair spacing scaled smoothly with current speed
        float baseInterval = 1.18f - 0.44f * speedNorm;
        if (baseInterval < 0.68f) {
            baseInterval = 0.68f;
        }
        spawnCooldown = baseInterval + random.nextFloat() * 0.24f;
    }

    private int pickSafeLane() {
        // Keep safe lane reachable within 1 lane step when speed is high
        int r = random.nextInt(3);
        if (Math.abs(r - lastSafeLane) > 1 && random.nextFloat() < 0.65f) {
            return 1;
        }
        return r;
    }
}
