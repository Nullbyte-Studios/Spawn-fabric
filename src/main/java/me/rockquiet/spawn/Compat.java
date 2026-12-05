package me.rockquiet.spawn;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.Optional;

/**
 * Centralizes all Minecraft, Fabric API, Permissions API, and Adventure API differences
 * across Stonecutter target versions (1.21.1, 1.21.11, 26.3).
 */
public final class Compat {

    public record RespawnTarget(ServerLevel level, BlockPos pos) {
    }

    @FunctionalInterface
    public interface WorldChangeCallback {
        void onChange(ServerPlayer player, ServerLevel origin, ServerLevel destination);
    }

    private Compat() {
    }

    public static void send(CommandSourceStack source, Component component) {
        //? if >=1.21.11 {
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(source.getServer())
                .audience(source)
                .sendMessage(component);
        //?} else
        /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(source.getServer())
                .audience(source)
                .sendMessage(component);*/
    }

    public static void send(ServerPlayer player, Component component) {
        send(player.createCommandSourceStack(), component);
    }

    public static MinecraftServer serverOf(ServerPlayer player) {
        return level(player).getServer();
    }

    public static ServerLevel level(ServerPlayer player) {
        //? if >=1.21.2 {
        return player.level();
        //?} else
        /*return player.serverLevel();*/
    }

    public static String dimensionId(ServerLevel level) {
        //? if >=1.21.11 {
        return level.dimension().identifier().toString();
        //?} else
        /*return level.dimension().location().toString();*/
    }

    public static ServerLevel resolveLevel(MinecraftServer server, String dimensionId) {
        if (server == null || dimensionId == null || dimensionId.isBlank()) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (SpawnPolicy.sameDimension(dimensionId(level), dimensionId)) {
                return level;
            }
        }
        return null;
    }

    public static void teleport(ServerPlayer player, ServerLevel targetLevel,
                                double x, double y, double z, float yaw, float pitch) {
        //? if >=1.21.2 {
        player.teleportTo(targetLevel, x, y, z, java.util.Set.of(), yaw, pitch, true);
        //?} else
        /*player.teleportTo(targetLevel, x, y, z, yaw, pitch);*/
    }

    public static boolean checkOp(CommandSourceStack source, String node) {
        //? if >=1.21.11 {
        return Permissions.check(source, node, net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
        //?} else
        /*return Permissions.check(source, node, 2);*/
    }

    public static boolean checkOp(ServerPlayer player, String node) {
        //? if >=1.21.11 {
        return Permissions.check(player, node, net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
        //?} else
        /*return Permissions.check(player, node, 2);*/
    }

    public static boolean check(CommandSourceStack source, String node, boolean defaultValue) {
        return Permissions.check(source, node, defaultValue);
    }

    public static boolean check(ServerPlayer player, String node, boolean defaultValue) {
        return Permissions.check(player, node, defaultValue);
    }

    public static boolean hasPlayedBefore(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) > 0;
    }

    public static void applyBlindness(ServerPlayer player, int durationTicks) {
        if (!player.hasEffect(MobEffects.BLINDNESS)) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, durationTicks, 0, false, false));
        }
    }

    public static void clearBlindnessIfFromDelay(ServerPlayer player, int delaySeconds) {
        MobEffectInstance active = player.getEffect(MobEffects.BLINDNESS);
        if (active != null && active.getDuration() <= (delaySeconds + 1) * 20) {
            player.removeEffect(MobEffects.BLINDNESS);
        }
    }

    public static void registerWorldChangeListener(WorldChangeCallback callback) {
        //? if >=26.1 {
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL
                .register(callback::onChange);
        //?} else {
        /*net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD
                .register(callback::onChange);
        *///?}
    }

    public static Optional<RespawnTarget> getRespawnTarget(ServerPlayer player) {
        MinecraftServer server = serverOf(player);
        //? if >=1.21.11 {
        ServerPlayer.RespawnConfig respawnConfig = player.getRespawnConfig();
        if (respawnConfig == null) {
            return Optional.empty();
        }
        ServerLevel level = server.getLevel(respawnConfig.respawnData().dimension());
        BlockPos pos = respawnConfig.respawnData().pos();
        //?} else {
        /*BlockPos pos = player.getRespawnPosition();
        ServerLevel level = server.getLevel(player.getRespawnDimension());
        *///?}
        if (level == null || pos == null) {
            return Optional.empty();
        }
        return Optional.of(new RespawnTarget(level, pos));
    }

    public static boolean playSound(ServerPlayer player, String configuredName,
                                    double x, double y, double z, float volume, float pitch) {
        for (var id : BuiltInRegistries.SOUND_EVENT.keySet()) {
            if (ResourceNames.matches(configuredName, id.getNamespace(), id.getPath())) {
                //? if >=1.21.11 {
                SoundEvent event = BuiltInRegistries.SOUND_EVENT.getValue(id);
                //?} else
                /*SoundEvent event = BuiltInRegistries.SOUND_EVENT.get(id);*/
                if (event == null) {
                    continue;
                }
                Sound sound = Sound.sound(Key.key(id.getNamespace(), id.getPath()), Sound.Source.MASTER, volume, pitch);
                //? if >=1.21.11 {
                net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(serverOf(player))
                        .audience(player)
                        .playSound(sound, x, y, z);
                //?} else
                /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(serverOf(player))
                        .audience(player.createCommandSourceStack())
                        .playSound(sound, x, y, z);*/
                return true;
            }
        }
        return false;
    }

    public static boolean sendParticles(ServerLevel spawnLevel, ServerPlayer player,
                                        double x, double y, double z, String configuredName, int amount) {
        if (amount <= 0) {
            return true;
        }
        for (var id : BuiltInRegistries.PARTICLE_TYPE.keySet()) {
            if (!ResourceNames.matches(configuredName, id.getNamespace(), id.getPath())) {
                continue;
            }
            //? if >=1.21.11 {
            ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.getValue(id);
            //?} else
            /*ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.get(id);*/
            if (!(type instanceof ParticleOptions options)) {
                return false;
            }
            sendParticleToPlayer(spawnLevel, player, options, x, y, z, amount);
            for (ServerPlayer viewer : spawnLevel.players()) {
                if (viewer == player) {
                    continue;
                }
                if (Math.abs(viewer.getX() - player.getX()) <= 16.0
                        && Math.abs(viewer.getY() - player.getY()) <= 16.0
                        && Math.abs(viewer.getZ() - player.getZ()) <= 16.0) {
                    sendParticleToPlayer(spawnLevel, viewer, options, x, y, z, amount);
                }
            }
            return true;
        }
        return false;
    }

    private static void sendParticleToPlayer(ServerLevel level, ServerPlayer viewer, ParticleOptions options,
                                             double x, double y, double z, int amount) {
        //? if >=1.21.11 {
        level.sendParticles(viewer, options, false, false, x, y, z, amount, 0.0, 0.0, 0.0, 0.0);
        //?} else
        /*level.sendParticles(viewer, options, false, x, y, z, amount, 0.0, 0.0, 0.0, 0.0);*/
    }
}
