package com.persianrunner;

public final class Obstacle {

    public enum Type {
        PILLAR,      // Tall Persepolis column - must change lane
        FIRE_ALTAR,  // Achaemenid fire altar - jump over or change lane
        SHIELD,      // Low bronze/wicker shield - jump over or change lane
        BRICK_WALL   // Glazed brick archway - slide under or change lane
    }

    public int lane;
    public float z;
    public Type type = Type.PILLAR;
    public boolean active;
    public float zHalfDepth;
    public float clearanceHeight;
    public boolean requiresSlide;
    public boolean allowJumpOver;
    public float flamePhase;

    public void init(int lane, float startZ, Type type, float flamePhase) {
        this.lane = lane;
        this.z = startZ;
        this.type = type;
        this.active = true;
        this.flamePhase = flamePhase;
        switch (type) {
            case PILLAR:
                this.zHalfDepth = 0.042f;
                this.clearanceHeight = 2.0f;
                this.allowJumpOver = false;
                this.requiresSlide = false;
                break;
            case FIRE_ALTAR:
                this.zHalfDepth = 0.038f;
                this.clearanceHeight = 0.42f;
                this.allowJumpOver = true;
                this.requiresSlide = false;
                break;
            case SHIELD:
                this.zHalfDepth = 0.034f;
                this.clearanceHeight = 0.34f;
                this.allowJumpOver = true;
                this.requiresSlide = false;
                break;
            case BRICK_WALL:
            default:
                this.zHalfDepth = 0.040f;
                this.clearanceHeight = 0.0f;
                this.allowJumpOver = false;
                this.requiresSlide = true;
                break;
        }
    }

    public void reset() {
        lane = 1;
        z = 0f;
        active = false;
        flamePhase = 0f;
    }
}
