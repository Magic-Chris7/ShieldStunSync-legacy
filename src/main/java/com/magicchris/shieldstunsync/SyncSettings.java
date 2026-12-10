package com.magicchris.shieldstunsync;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.configuration.file.FileConfiguration;

/** 配置快照。 */
public final class SyncSettings {

    private static final int TICK_RATE = 20;

    private final boolean enabled;
    private final Set<String> worlds;
    private final int baseTicks;
    private final int minPingMs;
    private final int assumePingMs;
    private final int pingSampleInterval;
    private final int spikeThresholdMs;
    private final int maxTicks;
    private final boolean requireAxeFollowup;
    private final boolean clearInvulnerability;
    private final double maxDistance;
    private final String feedbackSound;

    private SyncSettings(boolean enabled,
                         Set<String> worlds,
                         int baseTicks,
                         int minPingMs,
                         int assumePingMs,
                         int pingSampleInterval,
                         int spikeThresholdMs,
                         int maxTicks,
                         boolean requireAxeFollowup,
                         boolean clearInvulnerability,
                         double maxDistance,
                         String feedbackSound) {
        this.enabled = enabled;
        this.worlds = worlds;
        this.baseTicks = baseTicks;
        this.minPingMs = minPingMs;
        this.assumePingMs = assumePingMs;
        this.pingSampleInterval = pingSampleInterval;
        this.spikeThresholdMs = spikeThresholdMs;
        this.maxTicks = maxTicks;
        this.requireAxeFollowup = requireAxeFollowup;
        this.clearInvulnerability = clearInvulnerability;
        this.maxDistance = maxDistance;
        this.feedbackSound = feedbackSound;
    }

    public static SyncSettings from(FileConfiguration config) {
        Set<String> worlds = new HashSet<>();
        for (String world : config.getStringList("worlds")) {
            if (world == null || world.trim().isEmpty()) {
                continue;
            }
            worlds.add(world.trim().toLowerCase(Locale.ROOT));
        }

        int baseTicks = clamp(config.getInt("compensation.base-ticks", 1), 0, 10);
        int maxTicks = clamp(config.getInt("compensation.max-ticks", 4), 1, 20);
        if (maxTicks < baseTicks) {
            maxTicks = baseTicks;
        }

        double maxDistance = config.getDouble("compensation.max-distance", 4.5);
        if (!(maxDistance > 0.0) || maxDistance > 64.0) {
            maxDistance = 4.5;
        }

        return new SyncSettings(
                config.getBoolean("enabled", true),
                Collections.unmodifiableSet(worlds),
                baseTicks,
                clamp(config.getInt("compensation.min-ping-ms", 25), 0, 500),
                clamp(config.getInt("compensation.assume-ping-ms", 30), 0, 500),
                Math.max(1, config.getInt("compensation.ping-sample-interval", 5)),
                clamp(config.getInt("compensation.spike-threshold-ms", 20), 0, 1000),
                maxTicks,
                config.getBoolean("compensation.require-axe-followup", true),
                config.getBoolean("compensation.clear-invulnerability", true),
                maxDistance,
                config.getString("feedback.sound", "BLOCK_ANVIL_LAND"));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 延迟换算成额外补偿 tick，低于基线返回 0。 */
    public static int extraTicksFor(int pingMs, int minPingMs) {
        if (pingMs <= minPingMs) {
            return 0;
        }
        double compensatedMs = pingMs - minPingMs;
        return (int) Math.ceil(compensatedMs * TICK_RATE / 1000.0);
    }

    public int windowTicksFor(int pingMs) {
        return Math.min(maxTicks, baseTicks + extraTicksFor(pingMs, minPingMs));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isWorldEnabled(String worldName) {
        return worlds.isEmpty() || (worldName != null && worlds.contains(worldName.toLowerCase(Locale.ROOT)));
    }

    public Set<String> getWorlds() {
        return worlds;
    }

    public int getBaseTicks() {
        return baseTicks;
    }

    public int getMinPingMs() {
        return minPingMs;
    }

    public int getAssumePingMs() {
        return assumePingMs;
    }

    public int getPingSampleInterval() {
        return pingSampleInterval;
    }

    public int getSpikeThresholdMs() {
        return spikeThresholdMs;
    }

    public int getMaxTicks() {
        return maxTicks;
    }

    public boolean isRequireAxeFollowup() {
        return requireAxeFollowup;
    }

    public boolean isClearInvulnerability() {
        return clearInvulnerability;
    }

    public double getMaxDistance() {
        return maxDistance;
    }

    public String getFeedbackSound() {
        return feedbackSound;
    }
}
