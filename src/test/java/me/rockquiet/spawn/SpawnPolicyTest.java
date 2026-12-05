package me.rockquiet.spawn;

import me.rockquiet.spawn.configuration.SpawnConfig;
import me.rockquiet.spawn.updater.Versions;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpawnPolicyTest {

    private static SpawnConfig configWithWorlds(String listType, List<String> worlds) {
        SpawnConfig def = SpawnConfig.defaults();
        return new SpawnConfig(
                new SpawnConfig.PluginSection(true, listType, worlds, def.plugin().gamemodeRestricted(), def.plugin().gamemodeList()),
                def.usePlayerHeadRotation(),
                def.fallDamage(),
                def.teleportOnJoin(),
                def.teleportCooldown(),
                def.teleportDelay(),
                def.teleportOutOfVoid(),
                def.teleportOnRespawn(),
                def.teleportOnWorldChange(),
                def.particles(),
                def.sounds());
    }

    @Test
    void evaluatesWorldWhitelistBlacklistAndShortNames() {
        assertTrue(SpawnPolicy.isWorldEnabled(configWithWorlds("disabled", List.of()), "minecraft:the_nether"));

        SpawnConfig whitelist = configWithWorlds("whitelist", List.of("overworld", "minecraft:the_end"));
        assertTrue(SpawnPolicy.isWorldEnabled(whitelist, "minecraft:overworld"));
        assertTrue(SpawnPolicy.isWorldEnabled(whitelist, "minecraft:the_end"));
        assertFalse(SpawnPolicy.isWorldEnabled(whitelist, "minecraft:the_nether"));

        SpawnConfig blacklist = configWithWorlds("blacklist", List.of("the_nether"));
        assertFalse(SpawnPolicy.isWorldEnabled(blacklist, "minecraft:the_nether"));
        assertTrue(SpawnPolicy.isWorldEnabled(blacklist, "minecraft:overworld"));
    }

    @Test
    void evaluatesGameModeRestrictionCaseInsensitively() {
        SpawnConfig def = SpawnConfig.defaults();
        SpawnConfig restricted = new SpawnConfig(
                new SpawnConfig.PluginSection(true, "disabled", List.of(), true, List.of("Survival", "Adventure")),
                def.usePlayerHeadRotation(), def.fallDamage(), def.teleportOnJoin(),
                def.teleportCooldown(), def.teleportDelay(), def.teleportOutOfVoid(),
                def.teleportOnRespawn(), def.teleportOnWorldChange(), def.particles(), def.sounds());

        assertTrue(SpawnPolicy.isAllowedGameMode(restricted, "SURVIVAL", false));
        assertTrue(SpawnPolicy.isAllowedGameMode(restricted, "ADVENTURE", false));
        assertFalse(SpawnPolicy.isAllowedGameMode(restricted, "CREATIVE", false));
        assertTrue(SpawnPolicy.isAllowedGameMode(restricted, "CREATIVE", true));
    }

    @Test
    void evaluatesJoinWorldChangeAndVoidTriggers() {
        assertTrue(SpawnPolicy.shouldTeleportOnJoin(true, false, false, true, false, false));
        assertFalse(SpawnPolicy.shouldTeleportOnJoin(true, true, false, true, false, true));
        assertFalse(SpawnPolicy.shouldTeleportOnJoin(true, false, true, true, false, false));

        assertTrue(SpawnPolicy.shouldTeleportOnWorldChange(true, true, "minecraft:the_nether", "minecraft:overworld", true, false, false, false));
        assertFalse(SpawnPolicy.shouldTeleportOnWorldChange(true, false, "minecraft:the_nether", "minecraft:overworld", true, false, false, true));
        assertFalse(SpawnPolicy.shouldTeleportOnWorldChange(true, true, "minecraft:overworld", "minecraft:overworld", true, false, false, false));

        assertTrue(SpawnPolicy.shouldTeleportOutOfVoid(true, -64, true, false, false, -60.0, -64.5, 0.25, -65));
        assertFalse(SpawnPolicy.shouldTeleportOutOfVoid(true, -64, true, false, false, -65.0, -65.0, 0.25, -65));
        assertFalse(SpawnPolicy.shouldTeleportOutOfVoid(true, -64, true, false, false, -60.0, -61.0, 1.0, -61));
    }

    @Test
    void matchesBukkitEnumAndResourceNames() {
        assertTrue(ResourceNames.matches("PORTAL", "minecraft", "portal"));
        assertTrue(ResourceNames.matches("minecraft:portal", "minecraft", "portal"));
        assertTrue(ResourceNames.matches("ENTITY_ENDERMAN_TELEPORT", "minecraft", "entity.enderman.teleport"));
        assertTrue(ResourceNames.matches("ENTITY_ARROW_HIT_PLAYER", "minecraft", "entity.arrow.hit_player"));
        assertTrue(ResourceNames.matches("entity.enderman.teleport", "minecraft", "entity.enderman.teleport"));
        assertFalse(ResourceNames.matches("PORTAL", "minecraft", "flame"));
    }

    @Test
    void comparesFabricVersionsWithoutBuildMetadata() {
        assertTrue(Versions.isNewer("2.4.4-fabric.2+26.3", "2.4.4-fabric.1+26.3"));
        assertTrue(Versions.isNewer("2.5.0-fabric.1+26.3", "2.4.4-fabric.1+26.3"));
        assertFalse(Versions.isNewer("2.4.4-fabric.1+26.3", "2.4.4-fabric.1+1.21.1"));
    }
}
