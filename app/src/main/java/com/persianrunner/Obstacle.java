package com.persianrunner;

public final class Obstacle {

    public enum Type {
        PILLAR,      // Frame 0: Tall Persepolis column - must change lane
        FIRE_ALTAR,  // Frame 1: Achaemenid fire altar - jump over or change lane
        SHIELD,      // Frame 2: War shield - jump over or change lane
        BRICK_WALL   // Frame 3: Susa glazed brick archway - slide under or change lane
    }

    public int lane;
    public float z;
    public Type type = Type.PILLAR;
    public int spriteIndex;
    public boolean active;
    public float zHalfDepth;
    public float clearanceHeight;
    public boolean requiresSlide;
    public boolean allowJumpOver;
    public float animPhase;

    public void init(int lane, float startZ, Type type, float animPhase) {
        this.lane = lane;
        this.z = startZ;
        this.type = type;
        this.active = true;
        this.animPhase = animPhase;
        switch (type) {
            case PILLAR:
                this.spriteIndex = 0;
                this.zHalfDepth = 0.042f;
                this.clearanceHeight = 2.0f;
                this.allowJumpOver = false;
                this.requiresSlide = false;
                break;
            case FIRE_ALTAR:
                this.spriteIndex = 1;
                this.zHalfDepth = 0.038f;
                this.clearanceHeight = 0.42f;
                this.allowJumpOver = true;
                this.requiresSlide = false;
                break;
            case SHIELD:
                this.spriteIndex = 2;
                this.zHalfDepth = 0.034f;
                this.clearanceHeight = 0.34f;
                this.allowJumpOver = true;
                this.requiresSlide = false;
                break;
            case BRICK_WALL:
            default:
                this.spriteIndex = 3;
                this.zHalfDepth = 0.040f;
                this.clearanceHeight = 0.0f;
                this.allowJumpOver = false;
                this.requiresSlide = true;
                break;
        }
    }

    public void update(float dt) {
        animPhase += dt;
    }

    public void reset() {
        lane = 1;
        z = 0f;
        spriteIndex = 0;
        active = false;
        animPhase = 0f;
    }
}
