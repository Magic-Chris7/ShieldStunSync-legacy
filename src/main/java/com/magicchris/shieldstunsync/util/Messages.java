package com.magicchris.shieldstunsync.util;

import java.io.File;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

public final class Messages {

    private final Plugin plugin;
    private FileConfiguration config;
    private String prefix = "";

    public Messages(Plugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(file);
        prefix = config.getString("prefix", "");
    }

    /** 带前缀渲染。 */
    public Component get(String path, String... placeholders) {
        return Text.parse(prefix + raw(path, placeholders));
    }

    /** 不带前缀的原始文本。 */
    public String raw(String path, String... placeholders) {
        String value = config.getString(path, path);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            value = value.replace(placeholders[i], placeholders[i + 1]);
        }
        return value;
    }
}
