package me.rockquiet.spawn.configuration;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Map;
import java.util.Optional;

/**
 * Converts legacy {@code &} formatting codes and MiniMessage templates into Adventure components.
 */
public final class MessageFormatter {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private static final Map<String, String> LEGACY_TAGS = Map.ofEntries(
            Map.entry("&0", "<black>"),
            Map.entry("&1", "<dark_blue>"),
            Map.entry("&2", "<dark_green>"),
            Map.entry("&3", "<dark_aqua>"),
            Map.entry("&4", "<dark_red>"),
            Map.entry("&5", "<dark_purple>"),
            Map.entry("&6", "<gold>"),
            Map.entry("&7", "<gray>"),
            Map.entry("&8", "<dark_gray>"),
            Map.entry("&9", "<blue>"),
            Map.entry("&a", "<green>"),
            Map.entry("&b", "<aqua>"),
            Map.entry("&c", "<red>"),
            Map.entry("&d", "<light_purple>"),
            Map.entry("&e", "<yellow>"),
            Map.entry("&f", "<white>"),
            Map.entry("&k", "<obf>"),
            Map.entry("&l", "<b>"),
            Map.entry("&m", "<st>"),
            Map.entry("&n", "<u>"),
            Map.entry("&o", "<i>"),
            Map.entry("&r", "<reset>")
    );

    private MessageFormatter() {
    }

    public static Optional<Component> format(SpawnMessages messages, String key, String placeholder, String replacement) {
        String raw = messages.get(key);
        if (raw == null || raw.isEmpty()) {
            return Optional.empty();
        }
        String withPrefix = raw.replace("%prefix%", messages.prefix());
        String miniMessageText = convertLegacyToMiniMessage(withPrefix);
        if (placeholder != null && replacement != null) {
            miniMessageText = miniMessageText.replace(placeholder, MINI_MESSAGE.escapeTags(replacement));
        }
        return Optional.of(MINI_MESSAGE.deserialize(miniMessageText));
    }

    public static String convertLegacyToMiniMessage(String input) {
        String result = input;
        for (Map.Entry<String, String> entry : LEGACY_TAGS.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }
}
