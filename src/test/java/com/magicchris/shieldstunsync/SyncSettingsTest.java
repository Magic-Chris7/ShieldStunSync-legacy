package com.magicchris.shieldstunsync;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** 验证延迟到窗口的换算与上限截断。 */
class SyncSettingsTest {

    private static SyncSettings settings(int base, int minPing, int assumePing, int max) {
        YamlConfiguration config = new YamlConfiguration();
        config.set("compensation.base-ticks", base);
        config.set("compensation.min-ping-ms", minPing);
        config.set("compensation.assume-ping-ms", assumePing);
        config.set("compensation.max-ticks", max);
        return SyncSettings.from(config);
    }

    @Test
    void mapsPingToWindow() {
        SyncSettings settings = settings(3, 40, 40, 5);
        assertEquals(3, settings.windowTicksFor(0));
        assertEquals(3, settings.windowTicksFor(40));
        assertEquals(4, settings.windowTicksFor(41));
        assertEquals(4, settings.windowTicksFor(60));
        assertEquals(4, settings.windowTicksFor(90));
        assertEquals(5, settings.windowTicksFor(100));
        assertEquals(5, settings.windowTicksFor(1000), "超过上限应封顶");
    }

    @Test
    void extraTicksGrowEvery50Ms() {
        assertEquals(0, SyncSettings.extraTicksFor(40, 40));
        assertEquals(1, SyncSettings.extraTicksFor(41, 40));
        assertEquals(1, SyncSettings.extraTicksFor(90, 40));
        assertEquals(2, SyncSettings.extraTicksFor(91, 40));
        assertEquals(2, SyncSettings.extraTicksFor(140, 40));
        assertEquals(3, SyncSettings.extraTicksFor(141, 40));
    }

    @Test
    void capsAtMaxTicks() {
        SyncSettings settings = settings(3, 40, 40, 20);
        assertEquals(20, settings.windowTicksFor(10000));
    }

    @Test
    void baseWinsWhenMaxIsSmaller() {
        SyncSettings settings = settings(5, 40, 40, 2);
        assertEquals(5, settings.getMaxTicks(), "上限不得低于基础窗口");
        assertEquals(5, settings.windowTicksFor(0));
    }
}
