package com.persianrunner;

public final class Coin {

    public static final int VALUE = 1;

    public int lane;
    public float z;
    public float heightOffset;
    public float spinPhase;
    public boolean active;
    public boolean collected;

    public void init(int lane, float startZ, float heightOffset, float spinPhase) {
        this.lane = lane;
        this.z = startZ;
        this.heightOffset = heightOffset;
        this.spinPhase = spinPhase;
        this.active = true;
        this.collected = false;
    }

    public void reset() {
        lane = 1;
        z = 0f;
        heightOffset = 0f;
        spinPhase = 0f;
        active = false;
        collected = false;
    }
}
