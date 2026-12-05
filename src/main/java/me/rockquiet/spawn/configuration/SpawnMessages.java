package me.rockquiet.spawn.configuration;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Holds localized message templates matching upstream {@code messages.yml} keys.
 */
public final class SpawnMessages {

    private final Map<String, String> entries;

    public SpawnMessages(Map<String, String> entries) {
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    public static Map<String, String> defaultMap() {
        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("prefix", "&7[&2Spawn&7]&r");
        defaults.put("teleport", "%prefix% &aTeleported to Spawn.");
        defaults.put("teleport-other", "%prefix% &aSuccessfully teleported &2%player% &ato Spawn.");
        defaults.put("player-not-found", "%prefix% &cPlayer &4%player% &cnot found!");
        defaults.put("cooldown-left", "%prefix% &cPlease wait &4%cooldown% &csecond(s) before teleporting again.");
        defaults.put("delay-left", "%prefix% &6You will be teleported in &e%delay% &6second(s).");
        defaults.put("teleport-canceled", "%prefix% &cTeleport canceled because you moved!");
        defaults.put("spawn-set", "%prefix% &aSpawn set successfully.");
        defaults.put("reload", "%prefix% &aAll files reloaded successfully.");
        defaults.put("no-spawn", "%prefix% &cNo Spawn is set!");
        defaults.put("world-disabled", "%prefix% &cYou are not allowed to use this here!");
        defaults.put("gamemode-restricted", "%prefix% &cYou are not allowed to use this while in &4%gamemode%&c!");
        defaults.put("no-permission", "%prefix% &cNo permissions!");
        defaults.put("no-player", "%prefix% &cCommand can only be used by players!");
        return defaults;
    }

    public static SpawnMessages defaults() {
        return new SpawnMessages(defaultMap());
    }

    public String get(String key) {
        return entries.get(key);
    }

    public String prefix() {
        String p = entries.get("prefix");
        return p != null ? p : "";
    }

    public Map<String, String> asMap() {
        return entries;
    }
}
