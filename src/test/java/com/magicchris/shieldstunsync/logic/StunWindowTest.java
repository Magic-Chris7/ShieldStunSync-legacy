package com.magicchris.shieldstunsync.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 以 100 tick 窗口验证判定边界与一次性消耗。 */
class StunWindowTest {

    private static final UUID VICTIM = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final int BREAK_TICK = 1000;
    private static final int WINDOW = 100;

    @Test
    void acceptsFollowUpInsideWindow() {
        StunWindow window = new StunWindow(VICTIM, BREAK_TICK, WINDOW);
        assertTrue(window.matches(VICTIM, 1000), "同 tick");
        assertTrue(window.matches(VICTIM, 1001), "下 1 tick");
        assertTrue(window.matches(VICTIM, 1050), "窗口中间");
        assertTrue(window.matches(VICTIM, 1099), "窗口末尾前 1 tick");
        assertTrue(window.matches(VICTIM, 1100), "窗口末尾");
    }

    @Test
    void rejectsFollowUpOutsideWindow() {
        StunWindow window = new StunWindow(VICTIM, BREAK_TICK, WINDOW);
        assertFalse(window.matches(VICTIM, 1101), "超出 1 tick");
        assertFalse(window.matches(VICTIM, 1200), "超出 100 tick");
        assertFalse(window.matches(VICTIM, 999), "早于破盾");
    }

    @Test
    void rejectsOtherVictim() {
        StunWindow window = new StunWindow(VICTIM, BREAK_TICK, WINDOW);
        assertFalse(window.matches(OTHER, 1005));
    }

    @Test
    void clearsInvulnerabilityOnlyOnce() {
        StunWindow window = new StunWindow(VICTIM, BREAK_TICK, WINDOW);
        assertFalse(window.isCleared());
        assertTrue(window.markCleared());
        assertTrue(window.isCleared());
        assertFalse(window.markCleared(), "第二次挥砍不应重复清除");
    }

    @Test
    void reportsElapsedTicks() {
        StunWindow window = new StunWindow(VICTIM, BREAK_TICK, WINDOW);
        assertEquals(0, window.elapsed(1000));
        assertEquals(50, window.elapsed(1050));
        assertEquals(100, window.elapsed(1100));
    }
}
