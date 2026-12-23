package com.persianrunner;

public final class Player {

    public static final int LANE_LEFT = 0;
    public static final int LANE_CENTER = 1;
    public static final int LANE_RIGHT = 2;

    public static final int RUN_FRAME_COUNT = 8;

    private static final float LANE_LERP_SPEED = 14.0f;
    private static final float JUMP_VELOCITY = 2.95f;
    private static final float GRAVITY = 7.8f;
    private static final float FAST_DROP_GRAVITY = 20.0f;
    private static final float SLIDE_DURATION = 0.58f;
    private static final float RUN_FRAME_TIME = 0.068f;

    public static final int DUST_COUNT = 12;

    public int targetLane = LANE_CENTER;
    public float lanePos = 1.0f;
    public float jumpHeight = 0f;
    public float jumpVel = 0f;
    public boolean isJumping;
    public boolean fastDropping;

    public boolean isSliding;
    public float slideTimer;

    // Sprite sheet frame indices (player_sheet.webp: 8 cols x 2 rows of 128x256)
    public int animRow;
    public int animCol;
    private int runFrameIndex;
    private float animTimer;

    // Primitive pooled dust particles behind feet (zero allocations)
    public final float[] dustX = new float[DUST_COUNT];
    public final float[] dustY = new float[DUST_COUNT];
    public final float[] dustLife = new float[DUST_COUNT];
    public final float[] dustRadius = new float[DUST_COUNT];
    private int dustIndex;
    private float dustEmitTimer;

    public void reset() {
        targetLane = LANE_CENTER;
        lanePos = 1.0f;
        jumpHeight = 0f;
        jumpVel = 0f;
        isJumping = false;
        fastDropping = false;
        isSliding = false;
        slideTimer = 0f;
        animRow = 0;
        animCol = 0;
        runFrameIndex = 0;
        animTimer = 0f;
        dustIndex = 0;
        dustEmitTimer = 0f;
        for (int i = 0; i < DUST_COUNT; i++) {
            dustLife[i] = 0f;
        }
    }

    public void moveLeft() {
        if (targetLane > LANE_LEFT) {
            targetLane--;
        }
    }

    public void moveRight() {
        if (targetLane < LANE_RIGHT) {
            targetLane++;
        }
    }

    public void jump() {
        if (!isJumping) {
            isJumping = true;
            fastDropping = false;
            isSliding = false;
            slideTimer = 0f;
            jumpVel = JUMP_VELOCITY;
        }
    }

    public void slide() {
        if (isJumping) {
            fastDropping = true;
            if (jumpVel > -1.2f) {
                jumpVel = -1.2f;
            }
        }
        isSliding = true;
        slideTimer = SLIDE_DURATION;
    }

    public void update(float dt, float speedRatio, float screenFootX, float screenFootY) {
        // Smooth lane lerp
        float t = LANE_LERP_SPEED * dt;
        if (t > 1f) {
            t = 1f;
        }
        lanePos += (targetLane - lanePos) * t;

        // Jump physics
        if (isJumping) {
            float g = fastDropping ? FAST_DROP_GRAVITY : GRAVITY;
            jumpVel -= g * dt;
            jumpHeight += jumpVel * dt;
            if (jumpHeight <= 0f) {
                jumpHeight = 0f;
                jumpVel = 0f;
                isJumping = false;
                fastDropping = false;
            }
        }

        // Slide timer
        if (isSliding) {
            slideTimer -= dt;
            if (slideTimer <= 0f) {
                slideTimer = 0f;
                isSliding = false;
            }
        }

        // DeltaTime-driven sprite sheet frame selection
        if (isSliding && !isJumping) {
            animRow = 1;
            animCol = 3; // Slide crouch frame
        } else if (isJumping) {
            animRow = 1;
            if (jumpVel > 0.7f) {
                animCol = 0; // Jump up
            } else if (jumpVel > -0.7f) {
                animCol = 1; // Jump apex
            } else {
                animCol = 2; // Falling
            }
        } else {
            animRow = 0;
            float frameStep = RUN_FRAME_TIME / (0.85f + 0.55f * speedRatio);
            animTimer += dt;
            if (animTimer >= frameStep) {
                animTimer -= frameStep;
                runFrameIndex = (runFrameIndex + 1) % RUN_FRAME_COUNT;
            }
            animCol = runFrameIndex;
        }

        // Update pooled foot dust particles
        for (int i = 0; i < DUST_COUNT; i++) {
            if (dustLife[i] > 0f) {
                dustLife[i] -= dt * 2.5f;
                if (dustLife[i] < 0f) {
                    dustLife[i] = 0f;
                }
                dustY[i] += 100f * dt;
                dustRadius[i] += 20f * dt;
            }
        }

        if (!isJumping && screenFootY > 0f) {
            dustEmitTimer += dt;
            if (dustEmitTimer >= 0.055f) {
                dustEmitTimer = 0f;
                dustX[dustIndex] = screenFootX + ((dustIndex & 1) == 0 ? -10f : 10f);
                dustY[dustIndex] = screenFootY + 4f;
                dustLife[dustIndex] = 1.0f;
                dustRadius[dustIndex] = isSliding ? 11f : 7f;
                dustIndex = (dustIndex + 1) % DUST_COUNT;
            }
        }
    }

    public boolean collidesWith(Obstacle obs) {
        if (!obs.active) {
            return false;
        }
        float dz = obs.z - GameState.PLAYER_Z;
        if (dz < -obs.zHalfDepth || dz > obs.zHalfDepth) {
            return false;
        }
        float dLane = lanePos - obs.lane;
        if (dLane < -0.40f || dLane > 0.40f) {
            return false;
        }
        if (obs.allowJumpOver && jumpHeight > obs.clearanceHeight) {
            return false;
        }
        if (obs.requiresSlide && isSliding && jumpHeight < 0.15f) {
            return false;
        }
        return true;
    }

    public boolean collects(Coin coin) {
        if (!coin.active || coin.collected) {
            return false;
        }
        float dz = coin.z - GameState.PLAYER_Z;
        if (dz < -0.055f || dz > 0.055f) {
            return false;
        }
        float dLane = lanePos - coin.lane;
        if (dLane < -0.46f || dLane > 0.46f) {
            return false;
        }
        float dh = jumpHeight - coin.heightOffset;
        return dh > -0.48f && dh < 0.48f;
    }
}
