package com.magicchris.shieldstunsync.logic;

import java.util.UUID;

/** 一次破盾的判定窗口，纯逻辑，不依赖 Bukkit。 */
public final class StunWindow {

    private final UUID victimId;
    private final int breakTick;
    private final int windowTicks;
    private boolean invulnerabilityCleared;

    public StunWindow(UUID victimId, int breakTick, int windowTicks) {
        this.victimId = victimId;
        this.breakTick = breakTick;
        this.windowTicks = windowTicks;
    }

    public UUID getVictimId() {
        return victimId;
    }

    public int getBreakTick() {
        return breakTick;
    }

    public int getWindowTicks() {
        return windowTicks;
    }

    public int elapsed(int tick) {
        return tick - breakTick;
    }

    /** 追击是否命中同一个目标的窗口内。 */
    public boolean matches(UUID victim, int tick) {
        if (!victimId.equals(victim)) {
            return false;
        }
        int elapsed = elapsed(tick);
        return elapsed >= 0 && elapsed <= windowTicks;
    }

    public boolean isCleared() {
        return invulnerabilityCleared;
    }

    /** 每次破盾只允许清一次无敌刻。 */
    public boolean markCleared() {
        if (invulnerabilityCleared) {
            return false;
        }
        invulnerabilityCleared = true;
        return true;
    }
}
