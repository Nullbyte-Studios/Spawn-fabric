package me.rockquiet.spawn.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelData;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public class SpawnGameTest {

    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("spawn");
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("config.json");
    private static final Path LOCATION_FILE = CONFIG_DIR.resolve("location.json");

    private static void runCmd(GameTestHelper helper, ServerPlayer player, String command, boolean op) {
        var source = player.createCommandSourceStack();
        if (op) {
            source = source.withPermission(LevelBasedPermissionSet.GAMEMASTER);
        }
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
    }

    private static void writeConfig(Consumer<JsonObject> mutator) {
        try {
            Files.createDirectories(CONFIG_DIR);
            JsonObject json = Files.exists(CONFIG_FILE)
                    ? JsonParser.parseString(Files.readString(CONFIG_FILE)).getAsJsonObject()
                    : new JsonObject();
            mutator.accept(json);
            Files.writeString(CONFIG_FILE, json.toString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void setBool(JsonObject root, String section, String key, boolean value) {
        JsonObject sec = root.has(section) ? root.getAsJsonObject(section) : new JsonObject();
        sec.addProperty(key, value);
        root.add(section, sec);
    }

    private static void setInt(JsonObject root, String section, String key, int value) {
        JsonObject sec = root.has(section) ? root.getAsJsonObject(section) : new JsonObject();
        sec.addProperty(key, value);
        root.add(section, sec);
    }

    private static void setStr(JsonObject root, String section, String key, String value) {
        JsonObject sec = root.has(section) ? root.getAsJsonObject(section) : new JsonObject();
        sec.addProperty(key, value);
        root.add(section, sec);
    }

    private static void assertNear(GameTestHelper helper, ServerPlayer player, double x, double y, double z, String context) {
        double dx = Math.abs(player.getX() - x);
        double dy = Math.abs(player.getY() - y);
        double dz = Math.abs(player.getZ() - z);
        helper.assertTrue(dx < 0.05 && dy < 0.05 && dz < 0.05,
                context + ": expected near (" + x + ", " + y + ", " + z + "), got ("
                        + player.getX() + ", " + player.getY() + ", " + player.getZ() + ")");
    }

    @GameTest(maxTicks = 400)
    public void spawnEndToEndScenario(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();

        // Reset state cleanly
        try {
            Files.deleteIfExists(CONFIG_FILE);
            Files.deleteIfExists(LOCATION_FILE);
        } catch (Exception ignored) {
        }
        runCmd(helper, player, "spawn reload", true);

        // 1. No spawn set yet
        TestCapture.clear();
        runCmd(helper, player, "spawn", false);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("No Spawn is set!")),
                "expected no-spawn message, got: " + TestCapture.textsFor(player));

        // 2. Non-op permission denials for set & reload
        TestCapture.clear();
        runCmd(helper, player, "spawn set", false);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("No permissions!")),
                "expected no-permission on /spawn set, got: " + TestCapture.textsFor(player));

        TestCapture.clear();
        runCmd(helper, player, "spawn reload", false);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("No permissions!")),
                "expected no-permission on /spawn reload, got: " + TestCapture.textsFor(player));

        // 3. Op /spawn set saves coordinates and yaw/pitch
        player.teleportTo(overworld, 12.5, 70.0, 22.5, Set.of(), 90.0f, 15.0f, true);
        TestCapture.clear();
        runCmd(helper, player, "spawn set", true);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("Spawn set successfully.")),
                "expected spawn-set message, got: " + TestCapture.textsFor(player));

        // 4. Instant /spawn (cooldown/delay disabled), particles, sound, fall-damage reset, head rotation
        writeConfig(j -> {
            setBool(j, "teleport-cooldown", "enabled", false);
            setBool(j, "teleport-delay", "enabled", false);
            setBool(j, "fall-damage", "enabled", false);
            setBool(j, "use-player-head-rotation", "enabled", false);
        });
        runCmd(helper, player, "spawn reload", true);

        player.teleportTo(overworld, 40.5, 90.0, 40.5, Set.of(), 10.0f, -5.0f, true);
        player.fallDistance = 12.0;
        TestCapture.clear();
        runCmd(helper, player, "spawn", false);
        assertNear(helper, player, 12.5, 70.0, 22.5, "instant /spawn");
        helper.assertTrue(Math.abs(player.getYRot() - 90.0f) < 1.0f, "expected spawn yaw 90, got " + player.getYRot());
        helper.assertTrue(player.fallDistance == 0.0, "expected fallDistance reset, got " + player.fallDistance);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("Teleported to Spawn.")),
                "expected teleport message, got: " + TestCapture.textsFor(player));
        helper.assertTrue(TestCapture.soundsFor(player).stream().anyMatch(s -> s.contains("entity.enderman.teleport")),
                "expected enderman teleport sound, got: " + TestCapture.soundsFor(player));
        helper.assertTrue(TestCapture.particlesFor(player).stream().anyMatch(p -> p.particleId().contains("portal") && p.count() == 40),
                "expected 40 portal particles, got: " + TestCapture.particlesFor(player));

        // 5. use-player-head-rotation preserves player's yaw/pitch
        writeConfig(j -> setBool(j, "use-player-head-rotation", "enabled", true));
        runCmd(helper, player, "spawn reload", true);
        player.teleportTo(overworld, 30.5, 75.0, 30.5, Set.of(), 42.0f, 11.0f, true);
        runCmd(helper, player, "spawn", false);
        helper.assertTrue(Math.abs(player.getYRot() - 42.0f) < 1.0f, "expected preserved yaw 42, got " + player.getYRot());

        // 6. World blacklist & gamemode restriction
        writeConfig(j -> {
            setStr(j, "plugin", "list-type", "blacklist");
            JsonArray worlds = new JsonArray();
            worlds.add("minecraft:overworld");
            j.getAsJsonObject("plugin").add("world-list", worlds);
        });
        runCmd(helper, player, "spawn reload", true);
        player.teleportTo(overworld, 30.5, 75.0, 30.5, Set.of(), 0f, 0f, true);
        TestCapture.clear();
        runCmd(helper, player, "spawn", false);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("not allowed to use this here")),
                "expected world-disabled message, got: " + TestCapture.textsFor(player));
        assertNear(helper, player, 30.5, 75.0, 30.5, "blocked in blacklisted world");

        writeConfig(j -> {
            setStr(j, "plugin", "list-type", "disabled");
            setBool(j, "plugin", "gamemode-restricted", true);
            JsonArray gms = new JsonArray();
            gms.add("Adventure");
            j.getAsJsonObject("plugin").add("gamemode-list", gms);
        });
        runCmd(helper, player, "spawn reload", true);
        player.setGameMode(GameType.SURVIVAL);
        TestCapture.clear();
        runCmd(helper, player, "spawn", false);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("SURVIVAL")),
                "expected gamemode-restricted message, got: " + TestCapture.textsFor(player));

        player.setGameMode(GameType.ADVENTURE);
        runCmd(helper, player, "spawn", false);
        assertNear(helper, player, 12.5, 70.0, 22.5, "allowed in Adventure mode");
        player.setGameMode(GameType.SURVIVAL);
        writeConfig(j -> setBool(j, "plugin", "gamemode-restricted", false));
        runCmd(helper, player, "spawn reload", true);

        // 7. /spawn <player> and missing player
        player.teleportTo(overworld, 30.5, 75.0, 30.5, Set.of(), 0f, 0f, true);
        TestCapture.clear();
        runCmd(helper, player, "spawn MissingNo", true);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("Player MissingNo not found!")),
                "expected player-not-found, got: " + TestCapture.textsFor(player));
        TestCapture.clear();
        runCmd(helper, player, "spawn " + player.getScoreboardName(), true);
        assertNear(helper, player, 12.5, 70.0, 22.5, "/spawn <player>");
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("Successfully teleported")),
                "expected teleport-other, got: " + TestCapture.textsFor(player));

        // 8. Cooldown blocks immediate second teleport
        writeConfig(j -> {
            setBool(j, "teleport-cooldown", "enabled", true);
            setInt(j, "teleport-cooldown", "seconds", 60);
        });
        runCmd(helper, player, "spawn reload", true);
        player.teleportTo(overworld, 30.5, 75.0, 30.5, Set.of(), 0f, 0f, true);
        runCmd(helper, player, "spawn", false);
        assertNear(helper, player, 12.5, 70.0, 22.5, "first spawn under cooldown");
        player.teleportTo(overworld, 30.5, 75.0, 30.5, Set.of(), 0f, 0f, true);
        TestCapture.clear();
        runCmd(helper, player, "spawn", false);
        helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("before teleporting again")),
                "expected cooldown-left message, got: " + TestCapture.textsFor(player));
        assertNear(helper, player, 30.5, 75.0, 30.5, "blocked by cooldown");

        // 9. Void teleport triggers when falling below check-height
        writeConfig(j -> {
            setBool(j, "teleport-cooldown", "enabled", false);
            setBool(j, "teleport-out-of-void", "enabled", true);
            setInt(j, "teleport-out-of-void", "check-height", 60);
        });
        runCmd(helper, player, "spawn reload", true);
        player.teleportTo(overworld, 30.5, 61.5, 30.5, Set.of(), 0f, 0f, true);

        // 10. Delay + cancel-on-move + blindness, then full delay completion via GameTestSequence
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> player.setPos(30.5, 58.0, 30.5))
                .thenIdle(1)
                .thenExecute(() -> {
                    assertNear(helper, player, 12.5, 70.0, 22.5, "void teleport");

                    writeConfig(j -> {
                        setBool(j, "teleport-out-of-void", "enabled", false);
                        setBool(j, "teleport-delay", "enabled", true);
                        setInt(j, "teleport-delay", "seconds", 1);
                        setBool(j, "teleport-delay", "cancel-on-move", true);
                        setBool(j, "teleport-delay", "blindness", true);
                    });
                    runCmd(helper, player, "spawn reload", true);

                    player.teleportTo(overworld, 35.5, 75.0, 35.5, Set.of(), 0f, 0f, true);
                    TestCapture.clear();
                    runCmd(helper, player, "spawn", false);
                    helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "expected blindness during delay");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("1 second(s)")),
                            "expected delay-left message, got: " + TestCapture.textsFor(player));

                    // Move > 0.1 block to cancel
                    player.setPos(37.0, 75.0, 35.5);
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    assertNear(helper, player, 37.0, 75.0, 35.5, "cancelled delay must not teleport");
                    helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "blindness should clear on cancel");
                    helper.assertTrue(TestCapture.textsFor(player).stream().anyMatch(s -> s.contains("Teleport canceled")),
                            "expected teleport-canceled message, got: " + TestCapture.textsFor(player));

                    // Start delay again and hold still
                    TestCapture.clear();
                    runCmd(helper, player, "spawn", false);
                    assertNear(helper, player, 37.0, 75.0, 35.5, "must not teleport before delay finishes");
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    assertNear(helper, player, 12.5, 70.0, 22.5, "completed delay teleport");

                    // 11. Respawn teleport: bed respected when ignore-bed-spawn=false, ignored when true
                    BlockPos bedHead = helper.absolutePos(new BlockPos(2, 2, 2));
                    BlockPos bedFoot = bedHead.south();
                    Block redBed = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_bed"));
                    overworld.setBlockAndUpdate(bedHead.below(), Blocks.STONE.defaultBlockState());
                    overworld.setBlockAndUpdate(bedFoot.below(), Blocks.STONE.defaultBlockState());
                    overworld.setBlockAndUpdate(bedHead, redBed.defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD));
                    overworld.setBlockAndUpdate(bedFoot, redBed.defaultBlockState().setValue(BedBlock.PART, BedPart.FOOT));
                    player.setRespawnPosition(new ServerPlayer.RespawnConfig(
                            LevelData.RespawnData.of(overworld.dimension(), bedHead, 0f, 0f), false), false);

                    writeConfig(j -> {
                        setBool(j, "teleport-delay", "enabled", false);
                        setBool(j, "teleport-on-respawn", "enabled", true);
                        setBool(j, "teleport-on-respawn", "ignore-bed-spawn", false);
                        setBool(j, "teleport-on-respawn", "ignore-anchor-spawn", false);
                    });
                    runCmd(helper, player, "spawn reload", true);

                    ServerPlayer respawnedBed = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                    helper.assertTrue(Math.abs(respawnedBed.getX() - bedHead.getX()) < 2.0,
                            "expected respawn near bed, got " + respawnedBed.position());

                    writeConfig(j -> setBool(j, "teleport-on-respawn", "ignore-bed-spawn", true));
                    runCmd(helper, respawnedBed, "spawn reload", true);
                    TestCapture.clear();
                    ServerPlayer respawnedSpawn = server.getPlayerList().respawn(respawnedBed, false, Entity.RemovalReason.KILLED);
                    assertNear(helper, respawnedSpawn, 12.5, 70.0, 22.5, "respawn ignoring bed");
                    helper.assertTrue(TestCapture.textsFor(respawnedSpawn).stream().anyMatch(s -> s.contains("Teleported to Spawn.")),
                            "expected respawn teleport message, got: " + TestCapture.textsFor(respawnedSpawn));

                    // Respawn anchor charge preserved when ignore-anchor-spawn=true
                    ServerPlayer current = respawnedSpawn;
                    ServerLevel nether = server.getLevel(Level.NETHER);
                    if (nether != null) {
                        BlockPos anchorPos = new BlockPos(0, 70, 0);
                        nether.setBlockAndUpdate(anchorPos.below(), Blocks.OBSIDIAN.defaultBlockState());
                        nether.setBlockAndUpdate(anchorPos, Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 3));
                        current.setRespawnPosition(new ServerPlayer.RespawnConfig(
                                LevelData.RespawnData.of(Level.NETHER, anchorPos, 0f, 0f), false), false);
                        writeConfig(j -> setBool(j, "teleport-on-respawn", "ignore-anchor-spawn", true));
                        runCmd(helper, current, "spawn reload", true);
                        current = server.getPlayerList().respawn(current, false, Entity.RemovalReason.KILLED);
                        assertNear(helper, current, 12.5, 70.0, 22.5, "respawn ignoring anchor");
                        helper.assertTrue(nether.getBlockState(anchorPos).getValue(RespawnAnchorBlock.CHARGE) == 3,
                                "expected anchor charge preserved when ignore-anchor-spawn=true");

                        // 12. World change teleport
                        writeConfig(j -> {
                            setBool(j, "teleport-on-respawn", "enabled", false);
                            setBool(j, "teleport-on-world-change", "enabled", true);
                        });
                        runCmd(helper, current, "spawn reload", true);
                        current.teleportTo(nether, 0.5, 72.0, 0.5, Set.of(), 0f, 0f, true);
                    }
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    ServerPlayer active = server.getPlayerList().getPlayers().get(0);
                    if (server.getLevel(Level.NETHER) != null) {
                        helper.assertTrue(active.level().dimension() == Level.OVERWORLD,
                                "expected world-change teleport back to overworld spawn");
                        assertNear(helper, active, 12.5, 70.0, 22.5, "world-change teleport");
                    }

                    // 13. Join teleport
                    writeConfig(j -> {
                        setBool(j, "teleport-on-world-change", "enabled", false);
                        setBool(j, "teleport-on-join", "enabled", true);
                        setBool(j, "teleport-on-join", "only-first-join", true);
                    });
                    runCmd(helper, active, "spawn reload", true);
                    ServerPlayer joiner = helper.makeMockServerPlayerInLevel();
                    assertNear(helper, joiner, 12.5, 70.0, 22.5, "teleport-on-join");

                    // Cleanup
                    try {
                        Files.deleteIfExists(CONFIG_FILE);
                        Files.deleteIfExists(LOCATION_FILE);
                    } catch (Exception ignored) {
                    }
                    runCmd(helper, joiner, "spawn reload", true);
                })
                .thenSucceed();
    }
}
