package me.rockquiet.spawn.mixin;

import me.rockquiet.spawn.SpawnMod;
import me.rockquiet.spawn.configuration.SpawnLocationData;
import me.rockquiet.spawn.listeners.SpawnListeners;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(PlayerList.class)
public abstract class PlayerListRespawnMixin {

    //? if >=1.21.11 {
    @WrapOperation(
            method = "respawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)Lnet/minecraft/world/level/portal/TeleportTransition;"
            )
    )
    private net.minecraft.world.level.portal.TeleportTransition spawn$overrideRespawn(
            ServerPlayer player,
            boolean useSpawnBlock,
            net.minecraft.world.level.portal.TeleportTransition.PostTeleportTransition postTransition,
            Operation<net.minecraft.world.level.portal.TeleportTransition> original
    ) {
        SpawnMod mod = SpawnMod.getInstance();
        if (mod == null) {
            return original.call(player, useSpawnBlock, postTransition);
        }
        SpawnListeners listeners = mod.listeners();
        if (listeners.shouldCheckVanillaBlockFirst(player, useSpawnBlock)) {
            var vanilla = original.call(player, useSpawnBlock, postTransition);
            if (!vanilla.missingRespawnBlock()) {
                return vanilla;
            }
        }
        SpawnListeners.RespawnAction action = listeners.evaluateRespawn(player, useSpawnBlock, true);
        if (action == SpawnListeners.RespawnAction.OVERRIDE_WITH_SPAWN) {
            ServerLevel spawnLevel = mod.handler().resolveSpawnLevel();
            if (spawnLevel != null) {
                SpawnLocationData loc = mod.handler().getSpawn();
                return new net.minecraft.world.level.portal.TeleportTransition(
                        spawnLevel,
                        new Vec3(loc.x(), loc.y(), loc.z()),
                        Vec3.ZERO,
                        loc.yaw(),
                        loc.pitch(),
                        postTransition
                );
            }
        }
        return original.call(player, useSpawnBlock, postTransition);
    }
    //?} else {
    /*@WrapOperation(
            method = "respawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/DimensionTransition$PostDimensionTransition;)Lnet/minecraft/world/level/portal/DimensionTransition;"
            )
    )
    private net.minecraft.world.level.portal.DimensionTransition spawn$overrideRespawn(
            ServerPlayer player,
            boolean useSpawnBlock,
            net.minecraft.world.level.portal.DimensionTransition.PostDimensionTransition postTransition,
            Operation<net.minecraft.world.level.portal.DimensionTransition> original
    ) {
        SpawnMod mod = SpawnMod.getInstance();
        if (mod == null) {
            return original.call(player, useSpawnBlock, postTransition);
        }
        SpawnListeners listeners = mod.listeners();
        if (listeners.shouldCheckVanillaBlockFirst(player, useSpawnBlock)) {
            var vanilla = original.call(player, useSpawnBlock, postTransition);
            if (!vanilla.missingRespawnBlock()) {
                return vanilla;
            }
        }
        SpawnListeners.RespawnAction action = listeners.evaluateRespawn(player, useSpawnBlock, true);
        if (action == SpawnListeners.RespawnAction.OVERRIDE_WITH_SPAWN) {
            ServerLevel spawnLevel = mod.handler().resolveSpawnLevel();
            if (spawnLevel != null) {
                SpawnLocationData loc = mod.handler().getSpawn();
                return new net.minecraft.world.level.portal.DimensionTransition(
                        spawnLevel,
                        new Vec3(loc.x(), loc.y(), loc.z()),
                        Vec3.ZERO,
                        loc.yaw(),
                        loc.pitch(),
                        postTransition
                );
            }
        }
        return original.call(player, useSpawnBlock, postTransition);
    }
    *///?}
}
