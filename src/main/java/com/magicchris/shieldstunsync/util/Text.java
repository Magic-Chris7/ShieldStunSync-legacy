package com.magicchris.shieldstunsync.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/** 配置文本转 Component：含 '<' 走 MiniMessage，否则按 '&' 颜色码解析。 */
public final class Text {

    private Text() {
    }

    public static Component parse(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        if (raw.indexOf('<') >= 0) {
            return MiniMessage.miniMessage().deserialize(raw);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
    }
}
