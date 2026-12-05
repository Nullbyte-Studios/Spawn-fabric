package me.rockquiet.spawn.configuration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SpawnFilesTest {

    @Test
    void createsDefaultFilesOnFirstLoad(@TempDir Path tempDir) throws Exception {
        SpawnFiles files = new SpawnFiles(tempDir);
        files.loadAll();

        assertTrue(Files.exists(tempDir.resolve("config.json")));
        assertTrue(Files.exists(tempDir.resolve("messages.json")));
        assertTrue(Files.exists(tempDir.resolve("location.json")));

        SpawnConfig config = files.getConfig();
        assertTrue(config.plugin().updateChecks());
        assertEquals("disabled", config.plugin().listType());
        assertFalse(config.plugin().gamemodeRestricted());
        assertTrue(config.teleportCooldown().enabled());
        assertEquals(10, config.teleportCooldown().seconds());
        assertTrue(config.teleportDelay().enabled());
        assertEquals(3, config.teleportDelay().seconds());
        assertTrue(config.teleportDelay().cancelOnMove());
        assertFalse(config.teleportDelay().blindness());
        assertEquals(-64, config.teleportOutOfVoid().checkHeight());
        assertEquals("PORTAL", config.particles().particle());
        assertEquals(40, config.particles().amount());
        assertEquals("ENTITY_ENDERMAN_TELEPORT", config.sounds().sound());

        SpawnMessages messages = files.getMessages();
        assertEquals("&7[&2Spawn&7]&r", messages.get("prefix"));
        assertEquals("%prefix% &aTeleported to Spawn.", messages.get("teleport"));
        assertFalse(files.getLocation().isValid());
    }

    @Test
    void fillsMissingDefaultsWhenConfigPartiallyProvided(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("config.json"), """
                {
                  "teleport-cooldown": {
                    "seconds": 42
                  }
                }
                """);

        SpawnFiles files = new SpawnFiles(tempDir);
        files.loadAll();

        SpawnConfig config = files.getConfig();
        assertEquals(42, config.teleportCooldown().seconds());
        assertTrue(config.teleportCooldown().enabled());
        assertEquals(3, config.teleportDelay().seconds());
        assertEquals("PORTAL", config.particles().particle());
    }

    @Test
    void savesAndReloadsSpawnLocation(@TempDir Path tempDir) throws Exception {
        SpawnFiles files = new SpawnFiles(tempDir);
        files.loadAll();

        SpawnLocationData expected = new SpawnLocationData("minecraft:overworld", 12.5, 64.0, -8.25, 90.0f, -15.5f);
        files.saveLocation(expected);

        SpawnFiles reloaded = new SpawnFiles(tempDir);
        reloaded.loadAll();

        SpawnLocationData actual = reloaded.getLocation();
        assertTrue(actual.isValid());
        assertEquals("minecraft:overworld", actual.world());
        assertEquals(12.5, actual.x());
        assertEquals(64.0, actual.y());
        assertEquals(-8.25, actual.z());
        assertEquals(90.0f, actual.yaw());
        assertEquals(-15.5f, actual.pitch());
    }

    @Test
    void brokenFileOnReloadKeepsEveryPreviousSetting(@TempDir Path tempDir) throws Exception {
        SpawnFiles files = new SpawnFiles(tempDir);
        files.loadAll();
        files.saveLocation(new SpawnLocationData("minecraft:overworld", 1, 70, 2, 0f, 0f));
        Files.writeString(tempDir.resolve("config.json"), "{\"teleport-cooldown\": {\"seconds\": 42}}");
        Files.writeString(tempDir.resolve("location.json"), "[1, 2");

        assertThrows(java.io.IOException.class, files::loadAll);
        assertEquals(10, files.getConfig().teleportCooldown().seconds(), "config must not be half-reloaded");
        assertEquals(70.0, files.getLocation().y());
        assertTrue(Files.notExists(tempDir.resolve("location.json.tmp")));
    }
}
