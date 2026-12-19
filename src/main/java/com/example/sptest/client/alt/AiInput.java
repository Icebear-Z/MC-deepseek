package com.example.sptest.client.alt;

/**
 * AI 驱动小号用的"虚拟按键"。
 * 由 AI 大脑每秒写入一次，AltSession.tickBackgroundMovement 会像读键盘一样读它。
 */
public final class AiInput {

    public boolean forward;
    public boolean backward;
    public boolean left;
    public boolean right;
    public boolean jump;
    public boolean sneak;
    public boolean sprint;
    /** 朝向（度）。 */
    public float yaw;
    public float pitch;

    public AiInput() {
    }

    public AiInput(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static AiInput idle(float yaw, float pitch) {
        return new AiInput(yaw, pitch);
    }

    public AiInput forward(float yaw, float pitch) {
        this.forward = true;
        this.yaw = yaw;
        this.pitch = pitch;
        return this;
    }
}
