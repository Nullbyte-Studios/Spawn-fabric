package me.rockquiet.spawn.configuration;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MessageFormatterTest {

    @Test
    void convertsLegacyCodesAndExpandsPrefix() {
        SpawnMessages messages = SpawnMessages.defaults();
        Optional<Component> result = MessageFormatter.format(messages, "teleport", null, null);

        assertTrue(result.isPresent());
        String serialized = MiniMessage.miniMessage().serialize(result.get());
        assertTrue(serialized.contains("Spawn"), serialized);
        assertTrue(serialized.contains("Teleported to Spawn."), serialized);
        assertFalse(serialized.contains("&"), serialized);
    }

    @Test
    void supportsMiniMessageAndPlaceholders() {
        Map<String, String> map = new LinkedHashMap<>(SpawnMessages.defaultMap());
        map.put("prefix", "<gold>[Spawn]</gold>");
        map.put("teleport-other", "%prefix% <green>Moved %player%</green>");
        SpawnMessages messages = new SpawnMessages(map);

        Optional<Component> result = MessageFormatter.format(messages, "teleport-other", "%player%", "Steve");
        assertTrue(result.isPresent());
        String serialized = MiniMessage.miniMessage().serialize(result.get());
        assertTrue(serialized.contains("[Spawn]"), serialized);
        assertTrue(serialized.contains("Moved Steve"), serialized);
        assertEquals(NamedTextColor.GOLD, result.get().children().get(0).color());
    }

    @Test
    void suppressesEmptyOrMissingMessages() {
        Map<String, String> map = new LinkedHashMap<>(SpawnMessages.defaultMap());
        map.put("teleport", "");
        SpawnMessages messages = new SpawnMessages(map);

        assertTrue(MessageFormatter.format(messages, "teleport", null, null).isEmpty());
        assertTrue(MessageFormatter.format(messages, "nonexistent", null, null).isEmpty());
    }
}
