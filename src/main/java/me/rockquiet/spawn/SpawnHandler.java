package me.rockquiet.spawn;

import me.rockquiet.spawn.configuration.MessageFormatter;
import me.rockquiet.spawn.configuration.SpawnConfig;
import me.rockquiet.spawn.configuration.SpawnFiles;
import me.rockquiet.spawn.configuration.SpawnLocationData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;

/**
 * Coordinates spawn persistence, world/gamemode checks, teleportation, particles, sounds, and messages.
 */
public final class SpawnHandler {

    private final SpawnFiles files;
    private volatile MinecraftServer server;

    public SpawnHandler(SpawnFiles files) {
        this.files = files;
    }

    public void attachServer(MinecraftServer server) {
        this.server = server;
    }

    public SpawnConfig config() {
        return files.getConfig();
    }

    public SpawnFiles files() {
        return files;
    }

    public SpawnLocationData getSpawn() {
        return files.getLocation();
    }

    public ServerLevel resolveSpawnLevel() {
        SpawnLocationData loc = getSpawn();
        if (!loc.isValid()) {
            return null;
        }
        return Compat.resolveLevel(server, loc.world());
    }

    public boolean spawnExists() {
        return resolveSpawnLevel() != null;
    }

    public void setSpawn(ServerPlayer player) throws IOException {
        ServerLevel level = Compat.level(player);
        SpawnLocationData data = new SpawnLocationData(
                Compat.dimensionId(level),
                player.getX(),
                player.getY(),
                player.getZ(),
                player.getYRot(),
                player.getXRot()
        );
        files.saveLocation(data);
    }

    public void reload() throws IOException {
        files.loadAll();
    }

    public boolean isEnabledInWorld(ServerLevel level) {
        return SpawnPolicy.isWorldEnabled(config(), Compat.dimensionId(level));
    }

    public boolean isAllowedGameMode(ServerPlayer player) {
        boolean bypass = Compat.checkOp(player, "spawn.bypass.gamemode-restriction");
        return SpawnPolicy.isAllowedGameMode(config(), player.gameMode.getGameModeForPlayer().name(), bypass);
    }

    public void teleportPlayer(ServerPlayer player) {
        if (!player.isAlive() || player.isRemoved()) {
            return; // dead players respawn through PlayerList.respawn (see PlayerListRespawnMixin)
        }
        ServerLevel spawnLevel = resolveSpawnLevel();
        if (spawnLevel == null) {
            sendMessage(player, "no-spawn");
            return;
        }

        SpawnConfig cfg = config();
        if (!cfg.fallDamage().enabled()) {
            player.resetFallDistance();
        }

        SpawnLocationData loc = getSpawn();
        float yaw = cfg.usePlayerHeadRotation().enabled() ? player.getYRot() : loc.yaw();
        float pitch = cfg.usePlayerHeadRotation().enabled() ? player.getXRot() : loc.pitch();
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer(); // like Bukkit's teleport: don't keep a far-away container open
        }
        Compat.teleport(player, spawnLevel, loc.x(), loc.y(), loc.z(), yaw, pitch);

        spawnParticles(player, spawnLevel, loc);
        playSound(player, loc);
        sendMessage(player, "teleport");
    }

    public void spawnParticles(ServerPlayer player) {
        ServerLevel spawnLevel = resolveSpawnLevel();
        if (spawnLevel != null) {
            spawnParticles(player, spawnLevel, getSpawn());
        }
    }

    private void spawnParticles(ServerPlayer player, ServerLevel spawnLevel, SpawnLocationData loc) {
        SpawnConfig.ParticlesSection particles = config().particles();
        if (!particles.enabled()) {
            return;
        }
        if (!Compat.sendParticles(spawnLevel, player, loc.x(), loc.y(), loc.z(), particles.particle(), particles.amount())) {
            SpawnMod.LOGGER.warn("The particle {} does not exist in this Minecraft version!", particles.particle());
        }
    }

    public void playSound(ServerPlayer player) {
        SpawnLocationData loc = getSpawn();
        if (loc.isValid()) {
            playSound(player, loc);
        }
    }

    private void playSound(ServerPlayer player, SpawnLocationData loc) {
        SpawnConfig.SoundsSection sounds = config().sounds();
        if (!sounds.enabled()) {
            return;
        }
        if (!Compat.playSound(player, sounds.sound(), loc.x(), loc.y(), loc.z(), sounds.volume(), sounds.pitch())) {
            SpawnMod.LOGGER.warn("The sound {} does not exist in this Minecraft version!", sounds.sound());
        }
    }

    public void sendMessage(ServerPlayer player, String key) {
        sendMessage(player, key, null, null);
    }

    public void sendMessage(ServerPlayer player, String key, String placeholder, String replacement) {
        MessageFormatter.format(files.getMessages(), key, placeholder, replacement)
                .ifPresent(component -> Compat.send(player, component));
    }

    public void sendMessage(CommandSourceStack source, String key) {
        sendMessage(source, key, null, null);
    }

    public void sendMessage(CommandSourceStack source, String key, String placeholder, String replacement) {
        MessageFormatter.format(files.getMessages(), key, placeholder, replacement)
                .ifPresent(component -> Compat.send(source, component));
    }
}
