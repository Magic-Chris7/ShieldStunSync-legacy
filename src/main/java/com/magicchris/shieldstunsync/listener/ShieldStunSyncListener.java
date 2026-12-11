package com.magicchris.shieldstunsync.listener;

import com.magicchris.shieldstunsync.ShieldStunSyncPlugin;
import com.magicchris.shieldstunsync.SyncSettings;
import com.magicchris.shieldstunsync.logic.StunWindow;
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
    private final Map<UUID, BreakState> breaks = new ConcurrentHashMap<>();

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
            BreakState state = new BreakState(new StunWindow(victim.getUniqueId(), tick, window));
            breaks.put(attackerId, state);
            scheduleExpiry(attackerId, state);

            if (plugin.isDebug()) {
                plugin.getLogger().info("[debug] shield break: attacker=" + attacker.getName()
                        + ", victim=" + victim.getName()
                        + ", ping=" + effectivePing + "ms"
                        + ", window=" + window + " tick");
            }
            return;
        }

        BreakState state = breaks.get(attackerId);
        if (state == null || !state.window.matches(victim.getUniqueId(), tick)) {
            if (state != null) {
                breaks.remove(attackerId);
            }
            return;
        }

        breaks.remove(attackerId);
        if (plugin.isDebug()) {
            plugin.getLogger().info("[debug] shield-stun follow-up accepted: attacker=" + attacker.getName()
                    + ", victim=" + victim.getName()
                    + ", elapsed=" + state.window.elapsed(tick) + " tick"
                    + ", window=" + state.window.getWindowTicks() + " tick");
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
        BreakState state = breaks.get(attackerId);
        if (state == null || state.window.isCleared()) {
            return;
        }
        int tick = Bukkit.getCurrentTick();
        if (!state.window.matches(state.window.getVictimId(), tick)) {
            breaks.remove(attackerId);
            return;
        }

        // 记录攻击者位置，供目标所在 region 线程使用
        state.attackerLocation = attacker.getLocation().clone();

        Player victim = Bukkit.getPlayer(state.window.getVictimId());
        if (victim == null) {
            return;
        }
        // Folia：目标可能属于另一个 region，切换后再清无敌刻
        if (!Bukkit.isOwnedByCurrentRegion(victim)) {
            victim.getScheduler().run(plugin,
                    task -> tryClearInvulnerability(attackerId, state, victim), null);
            return;
        }
        tryClearInvulnerability(attackerId, state, victim);
    }

    private void tryClearInvulnerability(UUID attackerId, BreakState state, Player victim) {
        SyncSettings settings = plugin.getSettings();
        if (settings == null || !settings.isEnabled()) {
            return;
        }
        if (!victim.isOnline() || victim.isDead()) {
            return;
        }
        Location attackerLocation = state.attackerLocation;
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
        state.window.markCleared();

        if (plugin.isDebug()) {
            plugin.getLogger().info("[debug] cleared invulnerability: victim=" + victim.getName()
                    + ", elapsed=" + state.window.elapsed(Bukkit.getCurrentTick()) + " tick");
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

    private void scheduleExpiry(UUID attackerId, BreakState state) {
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, task -> {
            if (breaks.get(attackerId) == state) {
                breaks.remove(attackerId);
            }
        }, state.window.getWindowTicks() + 2L);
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

    private static final class BreakState {
        private final StunWindow window;
        private volatile Location attackerLocation;

        private BreakState(StunWindow window) {
            this.window = window;
        }
    }
}
