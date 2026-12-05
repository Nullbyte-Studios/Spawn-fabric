package me.rockquiet.spawn.configuration;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Gson-serialized configuration matching upstream {@code config.yml} keys and defaults.
 */
public record SpawnConfig(
        @SerializedName("plugin") PluginSection plugin,
        @SerializedName("use-player-head-rotation") EnabledSection usePlayerHeadRotation,
        @SerializedName("fall-damage") EnabledSection fallDamage,
        @SerializedName("teleport-on-join") TeleportOnJoinSection teleportOnJoin,
        @SerializedName("teleport-cooldown") TimedSection teleportCooldown,
        @SerializedName("teleport-delay") TeleportDelaySection teleportDelay,
        @SerializedName("teleport-out-of-void") TeleportOutOfVoidSection teleportOutOfVoid,
        @SerializedName("teleport-on-respawn") TeleportOnRespawnSection teleportOnRespawn,
        @SerializedName("teleport-on-world-change") TeleportOnWorldChangeSection teleportOnWorldChange,
        @SerializedName("particles") ParticlesSection particles,
        @SerializedName("sounds") SoundsSection sounds
) {

    public static SpawnConfig defaults() {
        return new SpawnConfig(
                new PluginSection(
                        true,
                        "disabled",
                        List.of("ExampleEntryForWorldList", "AnotherExampleWorld"),
                        false,
                        List.of("Survival", "Adventure")),
                new EnabledSection(false),
                new EnabledSection(false),
                new TeleportOnJoinSection(false, false),
                new TimedSection(true, 10),
                new TeleportDelaySection(true, 3, true, false),
                new TeleportOutOfVoidSection(false, -64),
                new TeleportOnRespawnSection(false, false, false),
                new TeleportOnWorldChangeSection(false, false),
                new ParticlesSection(true, "PORTAL", 40),
                new SoundsSection(true, "ENTITY_ENDERMAN_TELEPORT", 1.0f, 1.0f));
    }

    /** Returns a copy with any missing nested sections or null lists replaced by defaults. */
    public SpawnConfig withDefaults() {
        SpawnConfig def = defaults();
        return new SpawnConfig(
                plugin == null ? def.plugin : plugin.withDefaults(def.plugin),
                usePlayerHeadRotation == null ? def.usePlayerHeadRotation : usePlayerHeadRotation,
                fallDamage == null ? def.fallDamage : fallDamage,
                teleportOnJoin == null ? def.teleportOnJoin : teleportOnJoin,
                teleportCooldown == null ? def.teleportCooldown : teleportCooldown,
                teleportDelay == null ? def.teleportDelay : teleportDelay,
                teleportOutOfVoid == null ? def.teleportOutOfVoid : teleportOutOfVoid,
                teleportOnRespawn == null ? def.teleportOnRespawn : teleportOnRespawn,
                teleportOnWorldChange == null ? def.teleportOnWorldChange : teleportOnWorldChange,
                particles == null ? def.particles : particles.withDefaults(def.particles),
                sounds == null ? def.sounds : sounds.withDefaults(def.sounds));
    }

    public record PluginSection(
            @SerializedName("update-checks") boolean updateChecks,
            @SerializedName("list-type") String listType,
            @SerializedName("world-list") List<String> worldList,
            @SerializedName("gamemode-restricted") boolean gamemodeRestricted,
            @SerializedName("gamemode-list") List<String> gamemodeList
    ) {
        PluginSection withDefaults(PluginSection def) {
            return new PluginSection(
                    updateChecks,
                    listType == null ? def.listType : listType,
                    worldList == null ? def.worldList : List.copyOf(worldList),
                    gamemodeRestricted,
                    gamemodeList == null ? def.gamemodeList : List.copyOf(gamemodeList));
        }
    }

    public record EnabledSection(@SerializedName("enabled") boolean enabled) {
    }

    public record TeleportOnJoinSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("only-first-join") boolean onlyFirstJoin
    ) {
    }

    public record TimedSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("seconds") int seconds
    ) {
    }

    public record TeleportDelaySection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("seconds") int seconds,
            @SerializedName("cancel-on-move") boolean cancelOnMove,
            @SerializedName("blindness") boolean blindness
    ) {
    }

    public record TeleportOutOfVoidSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("check-height") int checkHeight
    ) {
    }

    public record TeleportOnRespawnSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("ignore-bed-spawn") boolean ignoreBedSpawn,
            @SerializedName("ignore-anchor-spawn") boolean ignoreAnchorSpawn
    ) {
    }

    public record TeleportOnWorldChangeSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("check-on-join") boolean checkOnJoin
    ) {
    }

    public record ParticlesSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("particle") String particle,
            @SerializedName("amount") int amount
    ) {
        ParticlesSection withDefaults(ParticlesSection def) {
            return new ParticlesSection(enabled, particle == null ? def.particle : particle, amount);
        }
    }

    public record SoundsSection(
            @SerializedName("enabled") boolean enabled,
            @SerializedName("sound") String sound,
            @SerializedName("volume") float volume,
            @SerializedName("pitch") float pitch
    ) {
        SoundsSection withDefaults(SoundsSection def) {
            return new SoundsSection(enabled, sound == null ? def.sound : sound, volume, pitch);
        }
    }
}
