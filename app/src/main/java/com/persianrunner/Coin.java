package com.persianrunner;

public final class Coin {

    public static final int VALUE = 1;
    public static final int FRAME_COUNT = 8;
    private static final float FRAME_DURATION = 0.085f;

    public int lane;
    public float z;
    public float heightOffset;
    public int frameIndex;
    private float frameTimer;
    public boolean active;
    public boolean collected;

    public void init(int lane, float startZ, float heightOffset, float startPhase) {
        this.lane = lane;
        this.z = startZ;
        this.heightOffset = heightOffset;
        this.frameIndex = ((int) (Math.abs(startPhase) * 2.0f)) % FRAME_COUNT;
        this.frameTimer = 0f;
        this.active = true;
        this.collected = false;
    }

    public void update(float dt) {
        frameTimer += dt;
        if (frameTimer >= FRAME_DURATION) {
            frameTimer -= FRAME_DURATION;
            frameIndex = (frameIndex + 1) % FRAME_COUNT;
        }
    }

    public void reset() {
        lane = 1;
        z = 0f;
        heightOffset = 0f;
        frameIndex = 0;
        frameTimer = 0f;
        active = false;
        collected = false;
    }
}
