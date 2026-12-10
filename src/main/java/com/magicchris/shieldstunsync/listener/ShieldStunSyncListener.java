package com.magicchris.shieldstunsync.listener;

import com.magicchris.shieldstunsync.ShieldStunSyncPlugin;
import com.magicchris.shieldstunsync.SyncSettings;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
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
    private final Map<UUID, BreakRecord> breaks = new HashMap<>();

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

        // 目标仍在举盾（未被禁用）、正面、手持斧头
        if (victim.isBlocking()
                && victim.getCooldown(Material.SHIELD) <= 0
                && isAxe(attacker.getInventory().getItemInMainHand())
                && isFacingAttacker(victim, attacker)) {
            int effectivePing = plugin.getPingTracker()
                    .effectivePing(attacker, settings.getSpikeThresholdMs());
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
        if (settings.isRequireAxeFollowup()
                && !isAxe(attacker.getInventory().getItemInMainHand())) {
            return;
        }

        // 追击已由原版受理，这里只做记录与反馈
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
        if (settings == null || !settings.isEnabled()) {
            return;
        }
        if (!settings.isClearInvulnerability()) {
            return;
        }

        Player attacker = event.getPlayer();
        BreakRecord record = breaks.get(attacker.getUniqueId());
        if (record == null || record.invulnerabilityCleared) {
            return;
        }
        int tick = Bukkit.getCurrentTick();
        if (!isWithinWindow(record, tick)) {
            breaks.remove(attacker.getUniqueId());
            return;
        }
        if (settings.isRequireAxeFollowup()
                && !isAxe(attacker.getInventory().getItemInMainHand())) {
            return;
        }

        Player victim = Bukkit.getPlayer(record.victimId);
        if (victim == null || !victim.isOnline() || victim.isDead()) {
            return;
        }
        if (!victim.getWorld().equals(attacker.getWorld())) {
            return;
        }
        double maxDistance = settings.getMaxDistance();
        if (victim.getLocation().distanceSquared(attacker.getLocation()) > maxDistance * maxDistance) {
            return;
        }
        // 盾已恢复，说明这次挥砍不再属于该破盾
        if (victim.getCooldown(Material.SHIELD) <= 0) {
            breaks.remove(attacker.getUniqueId());
            return;
        }
        if (victim.getNoDamageTicks() <= 0) {
            return;
        }

        victim.setNoDamageTicks(0);
        record.invulnerabilityCleared = true;

        if (plugin.isDebug()) {
            plugin.getLogger().info("[debug] cleared invulnerability: attacker=" + attacker.getName()
                    + ", victim=" + victim.getName()
                    + ", elapsed=" + (tick - record.breakTick) + " tick");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        breaks.remove(event.getPlayer().getUniqueId());
        plugin.getPingTracker().remove(event.getPlayer().getUniqueId());
    }

    /** 插件卸载时清理状态。 */
    public void shutdown() {        breaks.clear();
        plugin.getPingTracker().clear();
    }

    private boolean isWithinWindow(BreakRecord record, int tick) {
        int elapsed = tick - record.breakTick;
        return elapsed >= 0 && elapsed <= record.windowTicks;
    }

    private void scheduleExpiry(UUID attackerId, BreakRecord record) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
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
        private boolean invulnerabilityCleared;

        private BreakRecord(UUID victimId, int breakTick, int windowTicks) {
            this.victimId = victimId;
            this.breakTick = breakTick;
            this.windowTicks = windowTicks;
        }
    }
}
