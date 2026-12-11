package com.magicchris.shieldstunsync.command;

import com.magicchris.shieldstunsync.ShieldStunSyncPlugin;
import com.magicchris.shieldstunsync.SyncSettings;
import com.magicchris.shieldstunsync.util.Messages;
import com.magicchris.shieldstunsync.util.Text;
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

        sender.sendMessage(Text.parse(messages.raw("status-header")));
        sender.sendMessage(Text.parse(messages.raw("status-state", "{state}",
                settings.isEnabled() ? messages.raw("status-enabled") : messages.raw("status-disabled"))));
        sender.sendMessage(Text.parse(messages.raw("status-worlds", "{worlds}",
                settings.getWorlds().isEmpty()
                        ? messages.raw("status-worlds-all")
                        : String.join(", ", settings.getWorlds()))));
        sender.sendMessage(Text.parse(messages.raw("status-base", "{base}", String.valueOf(settings.getBaseTicks()))));
        sender.sendMessage(Text.parse(messages.raw("status-compensation",
                "{min}", String.valueOf(settings.getMinPingMs()),
                "{max}", String.valueOf(settings.getMaxTicks()))));
        sender.sendMessage(Text.parse(messages.raw("status-mapping", "{mapping}", buildMapping(settings))));
        sender.sendMessage(Text.parse(messages.raw("status-sample", "{interval}", String.valueOf(settings.getPingSampleInterval()))));
        sender.sendMessage(Text.parse(messages.raw("status-spike", "{spike}", String.valueOf(settings.getSpikeThresholdMs()))));
        sender.sendMessage(Text.parse(messages.raw("status-clear", "{clear}",
                settings.isClearInvulnerability() ? messages.raw("value-on") : messages.raw("value-off"))));
        sender.sendMessage(Text.parse(messages.raw("status-distance", "{distance}",
                String.format(Locale.ROOT, "%.1f", settings.getMaxDistance()))));
        sender.sendMessage(Text.parse(messages.raw("status-debug", "{debug}",
                plugin.getConfig().getBoolean("debug", false)
                        ? messages.raw("value-on") : messages.raw("value-off"))));
        sender.sendMessage(Text.parse(messages.raw("status-bstats", "{bstats}",
                plugin.getConfig().getBoolean("bstats", true)
                        ? messages.raw("value-on") : messages.raw("value-off"))));
        sender.sendMessage(Text.parse(messages.raw("status-feedback", "{feedback}",
                plugin.getConfig().getBoolean("feedback.enabled", false)
                        ? messages.raw("value-on") + " &7(" + settings.getFeedbackSound() + ")"
                        : messages.raw("value-off"))));
        sender.sendMessage(Text.parse(messages.raw("status-footer")));
    }

    /** 按 10ms 步长采样，合并成 "≤40ms=3t, 50~90ms=4t, 100ms+=5t" 形式。 */
    private String buildMapping(SyncSettings settings) {
        int[] samples = {0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120, 130, 140, 150, 175, 200, 250};
        StringBuilder result = new StringBuilder();
        int start = -1;
        int last = -1;
        int current = -1;
        for (int ping : samples) {
            int window = settings.windowTicksFor(ping <= 0 ? settings.getAssumePingMs() : ping);
            if (window != current) {
                if (current != -1) {
                    appendRange(result, start, last, current);
                }
                start = ping;
                current = window;
            }
            last = ping;
        }
        appendRange(result, start, last, current);
        return result.toString();
    }

    private void appendRange(StringBuilder out, int start, int end, int window) {
        if (out.length() > 0) {
            out.append("&7, &f");
        }
        if (start <= 0) {
            out.append("≤").append(end).append("ms");
        } else if (end >= 250) {
            out.append(start).append("ms+");
        } else if (start == end) {
            out.append(start).append("ms");
        } else {
            out.append(start).append('~').append(end).append("ms");
        }
        out.append('=').append(window).append('t');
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
