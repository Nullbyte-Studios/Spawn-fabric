package me.rockquiet.spawn.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import me.rockquiet.spawn.Compat;
import me.rockquiet.spawn.SpawnHandler;
import me.rockquiet.spawn.SpawnMod;
import me.rockquiet.spawn.configuration.SpawnConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Registers {@code /spawn} with subcommands {@code set}, {@code reload}, and {@code <player>}
 * while preserving upstream permissions, tab-completion, cooldowns, and teleport delays.
 */
public final class SpawnCommand {

    private final SpawnHandler spawnHandler;
    private final CooldownTracker cooldownTracker;
    private final DelayManager delayManager;

    public SpawnCommand(SpawnHandler spawnHandler, CooldownTracker cooldownTracker, DelayManager delayManager) {
        this.spawnHandler = spawnHandler;
        this.cooldownTracker = cooldownTracker;
        this.delayManager = delayManager;
    }

    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("spawn")
                .executes(ctx -> executeSpawn(ctx.getSource()))
                .then(Commands.argument("arg", StringArgumentType.word())
                        .suggests((ctx, builder) -> suggestArgs(ctx.getSource(), builder))
                        .executes(ctx -> executeWithArg(ctx.getSource(), StringArgumentType.getString(ctx, "arg")))));
    }

    private int executeWithArg(CommandSourceStack source, String arg) {
        return switch (arg.toLowerCase(Locale.ROOT)) {
            case "set" -> executeSet(source);
            case "reload" -> executeReload(source);
            default -> executeSpawnOther(source, arg);
        };
    }

    private int executeSpawn(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            spawnHandler.sendMessage(source, "no-player");
            return 0;
        }
        if (!Compat.check(source, "spawn.use", true)) {
            spawnHandler.sendMessage(player, "no-permission");
            return 0;
        }
        if (isWorldDisabled(player) || isProhibitedGameMode(player)) {
            return 0;
        }
        if (!spawnHandler.spawnExists()) {
            spawnHandler.sendMessage(player, "no-spawn");
            return 0;
        }

        SpawnConfig cfg = spawnHandler.config();
        UUID uuid = player.getUUID();
        int cooldownSeconds = cfg.teleportCooldown().enabled() ? cfg.teleportCooldown().seconds() : 0;
        if (!Compat.checkOp(player, "spawn.bypass.cooldown") && cooldownSeconds > 0) {
            if (cooldownTracker.isCooldownDone(uuid, cooldownSeconds)) {
                cooldownTracker.setCooldown(uuid);
            } else {
                long remaining = cooldownTracker.getRemainingCooldown(uuid, cooldownSeconds);
                spawnHandler.sendMessage(player, "cooldown-left", "%cooldown%", String.valueOf(remaining));
                return 0;
            }
        }

        int delaySeconds = cfg.teleportDelay().enabled() ? cfg.teleportDelay().seconds() : 0;
        if (!Compat.checkOp(player, "spawn.bypass.delay") && delaySeconds > 0) {
            if (!spawnHandler.spawnExists()) {
                spawnHandler.sendMessage(player, "no-spawn");
                return 0;
            }
            if (delayManager.start(uuid, delaySeconds, player.getX(), player.getY(), player.getZ())
                    && cfg.teleportDelay().blindness()) {
                Compat.applyBlindness(player, (delaySeconds + 1) * 20);
            }
        } else {
            spawnHandler.teleportPlayer(player);
        }
        return 1;
    }

    private int executeSpawnOther(CommandSourceStack source, String targetName) {
        if (!hasPermission(source, "spawn.others")) {
            return 0;
        }
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            spawnHandler.sendMessage(source, "player-not-found", "%player%", targetName);
            return 0;
        }

        ServerPlayer senderPlayer = source.getPlayer();
        if (senderPlayer != null && senderPlayer.equals(target) && isProhibitedGameMode(senderPlayer)) {
            return 0;
        }

        spawnHandler.teleportPlayer(target);
        spawnHandler.sendMessage(source, "teleport-other", "%player%", target.getScoreboardName());
        return 1;
    }

    private int executeSet(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            spawnHandler.sendMessage(source, "no-player");
            return 0;
        }
        if (!hasPermission(source, "spawn.set")) {
            return 0;
        }
        if (isWorldDisabled(player)) {
            return 0;
        }
        try {
            spawnHandler.setSpawn(player);
            spawnHandler.sendMessage(player, "spawn-set");
            return 1;
        } catch (IOException e) {
            SpawnMod.LOGGER.error("Failed to save spawn location", e);
            return 0;
        }
    }

    private int executeReload(CommandSourceStack source) {
        if (!hasPermission(source, "spawn.reload")) {
            return 0;
        }
        try {
            spawnHandler.reload();
            spawnHandler.sendMessage(source, "reload");
            return 1;
        } catch (IOException e) {
            SpawnMod.LOGGER.error("Failed to reload Spawn configuration", e);
            source.sendFailure(Component.literal("Spawn reload failed, previous settings kept: " + e.getMessage()));
            return 0;
        }
    }

    private boolean hasPermission(CommandSourceStack source, String node) {
        if (source.getPlayer() != null && !Compat.checkOp(source, node)) {
            spawnHandler.sendMessage(source, "no-permission");
            return false;
        }
        return true;
    }

    private boolean isWorldDisabled(ServerPlayer player) {
        if (!Compat.checkOp(player, "spawn.bypass.world-list")
                && !spawnHandler.isEnabledInWorld(Compat.level(player))) {
            spawnHandler.sendMessage(player, "world-disabled");
            return true;
        }
        return false;
    }

    private boolean isProhibitedGameMode(ServerPlayer player) {
        if (!spawnHandler.isAllowedGameMode(player)) {
            spawnHandler.sendMessage(player, "gamemode-restricted",
                    "%gamemode%", player.gameMode.getGameModeForPlayer().name());
            return true;
        }
        return false;
    }

    private CompletableFuture<Suggestions> suggestArgs(CommandSourceStack source, SuggestionsBuilder builder) {
        List<String> candidates = new ArrayList<>();
        if (Compat.checkOp(source, "spawn.others")) {
            ServerPlayer self = source.getPlayer();
            String selfName = self != null ? self.getScoreboardName() : null;
            for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
                String name = online.getScoreboardName();
                if (!name.equals(selfName)) {
                    candidates.add(name);
                }
            }
        }
        if (Compat.checkOp(source, "spawn.set")) {
            candidates.add("set");
        }
        if (Compat.checkOp(source, "spawn.reload")) {
            candidates.add("reload");
        }

        Collections.sort(candidates);
        String prefix = builder.getRemainingLowerCase();
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                builder.suggest(candidate);
            }
        }
        return builder.buildFuture();
    }
}
