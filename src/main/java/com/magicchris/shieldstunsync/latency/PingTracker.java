package com.magicchris.shieldstunsync.latency;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** 延迟采样与尖峰过滤。 */
public final class PingTracker {

    private final Map<UUID, Sample> samples = new ConcurrentHashMap<>();

    public void sample(Player player) {
        Sample sample = samples.computeIfAbsent(player.getUniqueId(), key -> new Sample());
        sample.previous = sample.current;
        sample.current = player.getPing();
    }

    /** 尖峰时沿用上一次采样。 */
    public int effectivePing(Player player, int spikeThresholdMs) {
        Sample sample = samples.get(player.getUniqueId());
        if (sample == null || sample.current < 0) {
            return player.getPing();
        }
        if (sample.previous >= 0 && sample.current - sample.previous > spikeThresholdMs) {
            return sample.previous;
        }
        return sample.current;
    }

    public void remove(UUID playerId) {
        samples.remove(playerId);
    }

    public void clear() {
        samples.clear();
    }

    private static final class Sample {
        private volatile int current = -1;
        private volatile int previous = -1;
    }
}
