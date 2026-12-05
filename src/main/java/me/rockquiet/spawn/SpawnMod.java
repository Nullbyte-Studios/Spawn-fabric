package me.rockquiet.spawn;

import me.rockquiet.spawn.commands.CooldownTracker;
import me.rockquiet.spawn.commands.DelayManager;
import me.rockquiet.spawn.commands.SpawnCommand;
import me.rockquiet.spawn.configuration.SpawnFiles;
import me.rockquiet.spawn.listeners.SpawnListeners;
import me.rockquiet.spawn.updater.UpdateChecker;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Fabric mod entrypoint for Spawn.
 */
public final class SpawnMod implements ModInitializer {

    public static final String MOD_ID = "spawn";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile SpawnMod instance;

    private SpawnFiles files;
    private SpawnHandler spawnHandler;
    private CooldownTracker cooldownTracker;
    private DelayManager delayManager;
    private SpawnListeners spawnListeners;

    public static SpawnMod getInstance() {
        return instance;
    }

    @Override
    public void onInitialize() {
        instance = this;
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
        this.files = new SpawnFiles(configDir);
        try {
            this.files.loadAll();
        } catch (IOException e) {
            LOGGER.error("Failed to load Spawn configuration files", e);
        }

        this.spawnHandler = new SpawnHandler(files);
        this.cooldownTracker = new CooldownTracker();
        this.delayManager = new DelayManager();
        this.spawnListeners = new SpawnListeners(spawnHandler, cooldownTracker, delayManager);

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                new SpawnCommand(spawnHandler, cooldownTracker, delayManager).register(dispatcher));

        spawnListeners.register();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            spawnHandler.attachServer(server);
            if (files.getConfig().plugin().updateChecks()) {
                UpdateChecker.checkAsync();
            }
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            cooldownTracker.clearAll();
            delayManager.clearAll();
            spawnHandler.attachServer(null);
        });
    }

    public SpawnHandler handler() {
        return spawnHandler;
    }

    public SpawnListeners listeners() {
        return spawnListeners;
    }
}
