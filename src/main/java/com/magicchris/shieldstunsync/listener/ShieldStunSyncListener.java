package com.magicchris.shieldstunsync.listener;

import com.magicchris.shieldstunsync.ShieldStunSyncPlugin;
import com.magicchris.shieldstunsync.SyncSettings;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** 原版 shield-stun 的延迟补偿：只修判定，不改伤害与击退。 */
public final class ShieldStunSyncListener implements Listener {

    private final ShieldStunSyncPlugin plugin;
    private final Map<UUID, BreakRecord> breaks = new ConcurrentHashMap<>();

    public ShieldStunSyncListener(ShieldStunSyncPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        SyncSettings settings = plugin.getSettings();
        if (settings == null || !settings.isEnabled()) {
            return;
        }
        if (!(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (!settings.isWorldEnabled(victim.getWorld().getName())) {
            return;
        }

        UUID attackerId = attacker.getUniqueId();
        int tick = Bukkit.getCurrentTick();

        // 破盾需要读取攻击者手部与位置，跨 region 时不安全
        if (Bukkit.isOwnedByCurrentRegion(attacker)
                && victim.isBlocking()
                && victim.getCooldown(Material.SHIELD) <= 0
                && isAxe(attacker.getInventory().getItemInMainHand())
                && isFacingAttacker(victim, attacker)) {
            int effectivePing = plugin.getPingTracker()
                    .effectivePing(attacker, settings.getSpikeThresholdMs());
            if (effectivePing <= 0) {
                effectivePing = settings.getAssumePingMs();
            }
            int window = settings.windowTicksFor(effectivePing);
            BreakRecord record = new BreakRecord(victim.getUniqueId(), tick, window);
            breaks.put(attackerId, record);
            scheduleExpiry(attackerId, record);

            if (plugin.isDebug()) {
                plugin.getLogger().info("[debug] shield break: attacker=" + attacker.getName()
                        + ", victim=" + victim.getName()
                        + ", ping=" + effectivePing + "ms"
                        + ", window=" + window + " tick");
            }
            return;
        }

        BreakRecord record = breaks.get(attackerId);
        if (record == null || !record.victimId.equals(victim.getUniqueId())) {
            return;
        }
        if (!isWithinWindow(record, tick)) {
            breaks.remove(attackerId);
            return;
        }
        if (settings.isRequireAxeFollowup() && !record.followUpAxe) {
            return;
        }

        breaks.remove(attackerId);
        if (plugin.isDebug()) {
            plugin.getLogger().info("[debug] shield-stun follow-up accepted: attacker=" + attacker.getName()
                    + ", victim=" + victim.getName()
                    + ", elapsed=" + (tick - record.breakTick) + " tick"
                    + ", window=" + record.windowTicks + " tick");
        }
        playFeedback(attacker, settings);
    }

    /** 必须在伤害计算前清除无敌刻，否则第二击会被原版直接拒绝。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        SyncSettings settings = plugin.getSettings();
        if (settings == null || !settings.isEnabled() || !settings.isClearInvulnerability()) {
            return;
        }

        Player attacker = event.getPlayer();
        UUID attackerId = attacker.getUniqueId();
        BreakRecord record = breaks.get(attackerId);
        if (record == null || record.invulnerabilityCleared) {
            return;
        }
        int tick = Bukkit.getCurrentTick();
        if (!isWithinWindow(record, tick)) {
            breaks.remove(attackerId);
            return;
        }

        boolean swingAxe = isAxe(attacker.getInventory().getItemInMainHand());
        record.followUpAxe = swingAxe;
        if (settings.isRequireAxeFollowup() && !swingAxe) {
            return;
        }
        // 记录攻击者位置，供目标所在 region 线程使用
        record.attackerLocation = attacker.getLocation().clone();

        Player victim = Bukkit.getPlayer(record.victimId);
        if (victim == null) {
            return;
        }
        // Folia：目标可能属于另一个 region，切换后再清无敌刻
        if (!Bukkit.isOwnedByCurrentRegion(victim)) {
            victim.getScheduler().run(plugin,
                    task -> tryClearInvulnerability(attackerId, record, victim), null);
            return;
        }
        tryClearInvulnerability(attackerId, record, victim);
    }

    private void tryClearInvulnerability(UUID attackerId, BreakRecord record, Player victim) {
        SyncSettings settings = plugin.getSettings();
        if (settings == null || !settings.isEnabled()) {
            return;
        }
        if (!victim.isOnline() || victim.isDead()) {
            return;
        }
        Location attackerLocation = record.attackerLocation;
        if (attackerLocation == null || !victim.getWorld().equals(attackerLocation.getWorld())) {
            return;
        }
        double maxDistance = settings.getMaxDistance();
        if (victim.getLocation().distanceSquared(attackerLocation) > maxDistance * maxDistance) {
            return;
        }
        // 盾已恢复，说明这次挥砍不再属于该破盾
        if (victim.getCooldown(Material.SHIELD) <= 0) {
            breaks.remove(attackerId);
            return;
        }
        if (victim.getNoDamageTicks() <= 0) {
            return;
        }

        victim.setNoDamageTicks(0);
        record.invulnerabilityCleared = true;

        if (plugin.isDebug()) {
            plugin.getLogger().info("[debug] cleared invulnerability: victim=" + victim.getName()
                    + ", elapsed=" + (Bukkit.getCurrentTick() - record.breakTick) + " tick");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        breaks.remove(event.getPlayer().getUniqueId());
        plugin.getPingTracker().remove(event.getPlayer().getUniqueId());
    }

    public void shutdown() {
        breaks.clear();
        plugin.getPingTracker().clear();
    }

    private boolean isWithinWindow(BreakRecord record, int tick) {
        int elapsed = tick - record.breakTick;
        return elapsed >= 0 && elapsed <= record.windowTicks;
    }

    private void scheduleExpiry(UUID attackerId, BreakRecord record) {
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, task -> {
            if (breaks.get(attackerId) == record) {
                breaks.remove(attackerId);
            }
        }, record.windowTicks + 2L);
    }

    private void playFeedback(Player attacker, SyncSettings settings) {
        if (!plugin.getConfig().getBoolean("feedback.enabled", false)) {
            return;
        }
        Sound sound;
        try {
            sound = Sound.valueOf(settings.getFeedbackSound());
        } catch (IllegalArgumentException e) {
            return;
        }
        // Folia：声音必须在攻击者所在 region 线程播放
        if (!Bukkit.isOwnedByCurrentRegion(attacker)) {
            attacker.getScheduler().run(plugin,
                    task -> attacker.playSound(attacker.getLocation(), sound, 1.0f, 1.0f), null);
            return;
        }
        attacker.playSound(attacker.getLocation(), sound, 1.0f, 1.0f);
    }

    private static boolean isAxe(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        return item.getType().name().endsWith("_AXE");
    }

    private static boolean isFacingAttacker(Player victim, Player attacker) {
        Vector toAttacker = attacker.getLocation().toVector().subtract(victim.getLocation().toVector());
        toAttacker.setY(0.0);
        Vector facing = victim.getLocation().getDirection();
        facing.setY(0.0);
        if (toAttacker.lengthSquared() < 1.0E-6 || facing.lengthSquared() < 1.0E-6) {
            return true;
        }
        return facing.normalize().dot(toAttacker.normalize()) > 0.0;
    }

    private static final class BreakRecord {
        private final UUID victimId;
        private final int breakTick;
        private final int windowTicks;
        private volatile boolean invulnerabilityCleared;
        private volatile boolean followUpAxe;
        private volatile Location attackerLocation;

        private BreakRecord(UUID victimId, int breakTick, int windowTicks) {
            this.victimId = victimId;
            this.breakTick = breakTick;
            this.windowTicks = windowTicks;
        }
    }
}
