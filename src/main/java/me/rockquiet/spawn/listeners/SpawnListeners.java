package me.rockquiet.spawn.listeners;

import me.rockquiet.spawn.Compat;
import me.rockquiet.spawn.SpawnHandler;
import me.rockquiet.spawn.SpawnPolicy;
import me.rockquiet.spawn.commands.CooldownTracker;
import me.rockquiet.spawn.commands.DelayManager;
import me.rockquiet.spawn.configuration.SpawnConfig;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers Fabric server lifecycle, connection, world-change, respawn, and tick listeners.
 */
public final class SpawnListeners {

    public enum RespawnAction {
        VANILLA,
        OVERRIDE_WITH_SPAWN,
        VANILLA_WITH_NO_SPAWN_NOTICE
    }

    private record PosSnapshot(double x, double y, double z) {
    }

    private final SpawnHandler spawnHandler;
    private final CooldownTracker cooldownTracker;
    private final DelayManager delayManager;
    private final Map<UUID, PosSnapshot> lastVoidPositions = new HashMap<>();
    private final Set<UUID> pendingRespawnEffects = ConcurrentHashMap.newKeySet();
    private final Set<UUID> pendingNoSpawnNotice = ConcurrentHashMap.newKeySet();
    private final Set<UUID> pendingWorldChangeTeleports = ConcurrentHashMap.newKeySet();

    public SpawnListeners(SpawnHandler spawnHandler, CooldownTracker cooldownTracker, DelayManager delayManager) {
        this.spawnHandler = spawnHandler;
        this.cooldownTracker = cooldownTracker;
        this.delayManager = delayManager;
    }

    public void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            handleJoinTeleport(player);
            handleWorldChange(player, Compat.level(player), true);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            UUID uuid = player.getUUID();
            cooldownTracker.clear(uuid);
            if (delayManager.clear(uuid)) {
                int delaySec = spawnHandler.config().teleportDelay().seconds();
                if (spawnHandler.config().teleportDelay().blindness()) {
                    Compat.clearBlindnessIfFromDelay(player, delaySec);
                }
            }
            lastVoidPositions.remove(uuid);
            pendingRespawnEffects.remove(uuid);
            pendingNoSpawnNotice.remove(uuid);
            pendingWorldChangeTeleports.remove(uuid);
        });

        Compat.registerWorldChangeListener((player, origin, destination) -> handleWorldChange(player, destination, false));

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            UUID uuid = newPlayer.getUUID();
            if (pendingRespawnEffects.remove(uuid)) {
                spawnHandler.spawnParticles(newPlayer);
                spawnHandler.playSound(newPlayer);
                spawnHandler.sendMessage(newPlayer, "teleport");
            } else if (pendingNoSpawnNotice.remove(uuid)) {
                spawnHandler.sendMessage(newPlayer, "no-spawn");
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(this::onEndServerTick);
    }

    private void handleJoinTeleport(ServerPlayer player) {
        SpawnConfig cfg = spawnHandler.config();
        boolean worldAllowed = spawnHandler.isEnabledInWorld(Compat.level(player));
        boolean shouldTeleport = SpawnPolicy.shouldTeleportOnJoin(
                cfg.teleportOnJoin().enabled(),
                cfg.teleportOnJoin().onlyFirstJoin(),
                Compat.checkOp(player, "spawn.bypass.join-teleport"),
                worldAllowed,
                Compat.checkOp(player, "spawn.bypass.world-list"),
                Compat.hasPlayedBefore(player)
        );
        if (shouldTeleport) {
            spawnHandler.teleportPlayer(player);
        }
    }

    private void handleWorldChange(ServerPlayer player, ServerLevel destination, boolean isJoining) {
        SpawnConfig cfg = spawnHandler.config();
        if (!spawnHandler.spawnExists()) {
            return;
        }
        String playerDim = Compat.dimensionId(destination);
        String spawnDim = spawnHandler.getSpawn().world();
        boolean worldAllowed = spawnHandler.isEnabledInWorld(destination);
        boolean shouldTeleport = SpawnPolicy.shouldTeleportOnWorldChange(
                cfg.teleportOnWorldChange().enabled(),
                cfg.teleportOnWorldChange().checkOnJoin(),
                playerDim,
                spawnDim,
                worldAllowed,
                Compat.checkOp(player, "spawn.bypass.world-change"),
                Compat.checkOp(player, "spawn.bypass.world-list"),
                isJoining
        );
        if (shouldTeleport) {
            if (isJoining) {
                spawnHandler.teleportPlayer(player);
            } else {
                // AFTER_PLAYER_CHANGE_LEVEL runs mid-ServerPlayer.teleport(); queue for END_SERVER_TICK
                // because server.execute() runs inline on the server thread.
                pendingWorldChangeTeleports.add(player.getUUID());
            }
        }
    }

    private void onEndServerTick(MinecraftServer server) {
        if (!pendingWorldChangeTeleports.isEmpty()) {
            for (UUID uuid : Set.copyOf(pendingWorldChangeTeleports)) {
                pendingWorldChangeTeleports.remove(uuid);
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null && !player.isRemoved()) {
                    spawnHandler.teleportPlayer(player);
                }
            }
        }
        tickDelays(server);
        tickVoidAndMoveChecks(server);
    }

    private void tickDelays(MinecraftServer server) {
        if (!delayManager.hasPending()) {
            return;
        }
        delayManager.tick(new DelayManager.TickCallbacks() {
            @Override
            public void onCountdown(UUID playerId, int secondsRemaining) {
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player != null) {
                    spawnHandler.sendMessage(player, "delay-left", "%delay%", String.valueOf(secondsRemaining));
                }
            }

            @Override
            public void onComplete(UUID playerId) {
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player != null) {
                    spawnHandler.teleportPlayer(player);
                }
            }
        });
    }

    private void tickVoidAndMoveChecks(MinecraftServer server) {
        SpawnConfig cfg = spawnHandler.config();
        boolean checkDelayMove = delayManager.hasPending() && cfg.teleportDelay().cancelOnMove();
        boolean checkVoid = cfg.teleportOutOfVoid().enabled();
        if (!checkDelayMove && !checkVoid) {
            if (!lastVoidPositions.isEmpty()) {
                lastVoidPositions.clear();
            }
            return;
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID uuid = player.getUUID();
            if (checkDelayMove && delayManager.isPending(uuid)) {
                boolean cancelled = delayManager.handleMove(
                        uuid,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        true,
                        Compat.checkOp(player, "spawn.bypass.cancel-on-move")
                );
                if (cancelled) {
                    if (cfg.teleportDelay().blindness()) {
                        Compat.clearBlindnessIfFromDelay(player, cfg.teleportDelay().seconds());
                    }
                    spawnHandler.sendMessage(player, "teleport-canceled");
                }
            }

            if (checkVoid) {
                PosSnapshot prev = lastVoidPositions.put(uuid, new PosSnapshot(player.getX(), player.getY(), player.getZ()));
                // Height check first: permission lookups (LuckPerms) per player per tick are not free.
                if (prev != null && player.getBlockY() <= cfg.teleportOutOfVoid().checkHeight()) {
                    double dx = player.getX() - prev.x();
                    double dy = player.getY() - prev.y();
                    double dz = player.getZ() - prev.z();
                    double distSq = dx * dx + dy * dy + dz * dz;
                    boolean shouldTeleport = SpawnPolicy.shouldTeleportOutOfVoid(
                            true,
                            cfg.teleportOutOfVoid().checkHeight(),
                            spawnHandler.isEnabledInWorld(Compat.level(player)),
                            Compat.checkOp(player, "spawn.bypass.void-teleport"),
                            Compat.checkOp(player, "spawn.bypass.world-list"),
                            prev.y(),
                            player.getY(),
                            distSq,
                            player.getBlockY()
                    );
                    if (shouldTeleport) {
                        spawnHandler.teleportPlayer(player);
                        lastVoidPositions.put(uuid, new PosSnapshot(player.getX(), player.getY(), player.getZ()));
                    }
                }
            }
        }
    }

    /**
     * Evaluates respawn override rules before vanilla consumes a bed or respawn anchor.
     */
    public RespawnAction evaluateRespawn(ServerPlayer player, boolean useSpawnBlock, boolean vanillaMissingBlock) {
        if (!useSpawnBlock) {
            return RespawnAction.VANILLA;
        }
        SpawnConfig cfg = spawnHandler.config();
        if (!cfg.teleportOnRespawn().enabled() || Compat.checkOp(player, "spawn.bypass.respawn-teleport")) {
            return RespawnAction.VANILLA;
        }
        if (!Compat.checkOp(player, "spawn.bypass.world-list")
                && !spawnHandler.isEnabledInWorld(Compat.level(player))) {
            return RespawnAction.VANILLA;
        }

        Optional<Compat.RespawnTarget> targetOpt = Compat.getRespawnTarget(player);
        if (targetOpt.isPresent()) {
            Compat.RespawnTarget target = targetOpt.get();
            BlockState state = target.level().getBlockState(target.pos());
            boolean isBed = state.getBlock() instanceof BedBlock;
            boolean isAnchor = state.getBlock() == Blocks.RESPAWN_ANCHOR;
            if (isBed && !cfg.teleportOnRespawn().ignoreBedSpawn() && !vanillaMissingBlock) {
                return RespawnAction.VANILLA;
            }
            if (isAnchor && !cfg.teleportOnRespawn().ignoreAnchorSpawn() && !vanillaMissingBlock) {
                return RespawnAction.VANILLA;
            }
        }

        if (!spawnHandler.spawnExists()) {
            pendingNoSpawnNotice.add(player.getUUID());
            return RespawnAction.VANILLA_WITH_NO_SPAWN_NOTICE;
        }
        pendingRespawnEffects.add(player.getUUID());
        return RespawnAction.OVERRIDE_WITH_SPAWN;
    }

    public boolean shouldCheckVanillaBlockFirst(ServerPlayer player, boolean useSpawnBlock) {
        if (!useSpawnBlock) {
            return false;
        }
        SpawnConfig cfg = spawnHandler.config();
        if (!cfg.teleportOnRespawn().enabled() || Compat.checkOp(player, "spawn.bypass.respawn-teleport")) {
            return false;
        }
        if (!Compat.checkOp(player, "spawn.bypass.world-list")
                && !spawnHandler.isEnabledInWorld(Compat.level(player))) {
            return false;
        }
        Optional<Compat.RespawnTarget> targetOpt = Compat.getRespawnTarget(player);
        if (targetOpt.isEmpty()) {
            return false;
        }
        BlockState state = targetOpt.get().level().getBlockState(targetOpt.get().pos());
        if (state.getBlock() instanceof BedBlock) {
            return !cfg.teleportOnRespawn().ignoreBedSpawn();
        }
        if (state.getBlock() == Blocks.RESPAWN_ANCHOR) {
            return !cfg.teleportOnRespawn().ignoreAnchorSpawn();
        }
        return false;
    }
}
