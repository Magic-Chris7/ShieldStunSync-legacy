package com.magicchris.shieldstunsync.command;

import com.magicchris.shieldstunsync.ShieldStunSyncPlugin;
import com.magicchris.shieldstunsync.SyncSettings;
import com.magicchris.shieldstunsync.util.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class ShieldStunSyncCommand implements CommandExecutor, TabCompleter {

    private final ShieldStunSyncPlugin plugin;

    public ShieldStunSyncCommand(ShieldStunSyncPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages messages = plugin.getMessages();

        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("shieldstunsync.admin")) {
                sender.sendMessage(messages.get("no-permission"));
                return true;
            }
            plugin.reload();
            sender.sendMessage(messages.get("reload-success"));
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sendStatus(sender);
            return true;
        }

        sender.sendMessage(messages.get("usage", "{label}", label));
        return true;
    }

    private void sendStatus(CommandSender sender) {
        Messages messages = plugin.getMessages();
        SyncSettings settings = plugin.getSettings();
        if (settings == null) {
            sender.sendMessage(messages.get("status-disabled"));
            return;
        }

        sender.sendMessage(messages.get("status-line",
                "{state}", settings.isEnabled() ? messages.raw("status-enabled") : messages.raw("status-disabled"),
                "{base}", String.valueOf(settings.getBaseTicks()),
                "{min}", String.valueOf(settings.getMinPingMs()),
                "{max}", String.valueOf(settings.getMaxTicks())));
        sender.sendMessage(messages.get("status-ping",
                "{interval}", String.valueOf(settings.getPingSampleInterval()),
                "{spike}", String.valueOf(settings.getSpikeThresholdMs())));
        sender.sendMessage(messages.get("status-worlds", "{worlds}",
                settings.getWorlds().isEmpty() ? messages.raw("status-worlds-all") : settings.getWorlds().toString()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !sender.hasPermission("shieldstunsync.admin")) {
            return List.of();
        }
        String typed = args[0].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        if ("status".startsWith(typed)) {
            options.add("status");
        }
        if ("reload".startsWith(typed)) {
            options.add("reload");
        }
        return options;
    }
}
