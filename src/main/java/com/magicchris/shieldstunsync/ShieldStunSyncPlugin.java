package com.magicchris.shieldstunsync;

import com.magicchris.shieldstunsync.command.ShieldStunSyncCommand;
import com.magicchris.shieldstunsync.latency.PingTracker;
import com.magicchris.shieldstunsync.listener.ShieldStunSyncListener;
import com.magicchris.shieldstunsync.util.Messages;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class ShieldStunSyncPlugin extends JavaPlugin {

    private static final String BANNER = String.join("\n",
            "  ____  ____  ____",
            " / ___|| ___|| ___|",
            " \\___ \\|___ \\|___ \\",
            "  ___) |___) |___) |",
            " |____/|____/|____/");

    private SyncSettings settings;
    private Messages messages;
    private PingTracker pingTracker;
    private ShieldStunSyncListener listener;
    private ScheduledTask pingTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.messages = new Messages(this);
        this.settings = SyncSettings.from(getConfig());
        this.pingTracker = new PingTracker();

        this.listener = new ShieldStunSyncListener(this);
        getServer().getPluginManager().registerEvents(listener, this);

        ShieldStunSyncCommand command = new ShieldStunSyncCommand(this);
        PluginCommand pluginCommand = getCommand("shieldstunsync");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        startPingTask();
        startMetrics();

        getLogger().info("\n" + BANNER + "\nShieldStunSync " + getPluginMeta().getVersion()
                + " | base " + settings.getBaseTicks() + "t, min " + settings.getMinPingMs()
                + "ms, max " + settings.getMaxTicks() + "t");
    }

    @Override
    public void onDisable() {
        if (pingTask != null) {
            pingTask.cancel();
            pingTask = null;
        }
        Bukkit.getGlobalRegionScheduler().cancelTasks(this);
        if (listener != null) {
            listener.shutdown();
            listener = null;
        }
        settings = null;
    }

    public void reload() {
        reloadConfig();
        messages.reload();
        settings = SyncSettings.from(getConfig());
        startPingTask();
    }

    private void startPingTask() {
        if (pingTask != null) {
            pingTask.cancel();
        }
        int interval = settings.getPingSampleInterval();
        pingTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, task -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                pingTracker.sample(player);
            }
        }, interval, interval);
    }

    private static final int BSTATS_ID = 35974;

    private void startMetrics() {
        if (!getConfig().getBoolean("bstats", true)) {
            return;
        }
        if (isFolia()) {
            getLogger().info("Folia 环境，跳过 bStats。");
            return;
        }
        try {
            new Metrics(this, BSTATS_ID);
        } catch (Throwable throwable) {
            getLogger().warning("bStats 初始化失败：" + throwable.getMessage());
        }
    }

    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public SyncSettings getSettings() {
        return settings;
    }

    public Messages getMessages() {
        return messages;
    }

    public PingTracker getPingTracker() {
        return pingTracker;
    }

    public boolean isDebug() {
        return getConfig().getBoolean("debug", false);
    }
}
